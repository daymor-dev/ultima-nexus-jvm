/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraph;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectReference;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.UnresolvedReference;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the data-privacy artefacts for the whole entity graph — one
 * contribution per entity holding personal data, and the single privacy
 * controller on the data subject.
 *
 * <p>
 * Unlike the per-entity emitters, this one runs once for the compilation
 * round: an access export and an erasure both span every entity reaching
 * the subject, so what each entity contributes can only be decided once the
 * graph as a whole is known.
 * </p>
 *
 * <p>
 * An entity the scan could not connect to the subject fails the build. That
 * is deliberate: personal data the graph cannot reach is data an export
 * omits and an erasure leaves in place, and a compliance gap that only
 * appears when a regulator asks is far worse than a compile error.
 * </p>
 *
 * {@snippet :
 *
 * PrivacyStackEmitter.emit(sink, graph, "com.example", true, environment, "proc.Name");
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyContributionGenerator
 * @since  0.9.0
 */
final class PrivacyStackEmitter {

    private PrivacyStackEmitter() {

        // Not instantiable
    }

    /**
     * Appends the privacy artefacts for every entity in the graph.
     *
     * @param sink        the destination list of Java files.
     * @param graph       the resolved subject graph.
     * @param target      where and in which form the artefacts are emitted.
     * @param environment the sink unresolved references are reported
     *                    through.
     */
    static void emit(
        final List<JavaFile> sink, final SubjectGraph graph, final PrivacyEmissionTarget target,
        final SourceEnvironment environment) {

        Objects.requireNonNull(sink, "sink");
        Objects.requireNonNull(graph, "graph");
        Objects.requireNonNull(target, "target");

        if (reportUnresolved(graph, environment)
            || !graph.hasSubject()
            || reportKeyTypeMismatches(graph, target, environment)) {

            return;
        }
        final SourceType subject = Objects.requireNonNull(graph.subject(), "subject");
        emitContribution(sink, subject, new PrivacySubjectPath("id", target.subjectIdType(), 0), target, environment);

        for (final Map.Entry<SourceType, PrivacySubjectPath> entry: pathsOf(graph, target).entrySet()) {

            emitContribution(sink, entry.getKey(), entry.getValue(), target, environment);
        }
        final PersonalDataConfig subjectConfig = SourcePersonalDataConfigReader.read(subject, environment);
        sink.add(new PrivacyControllerClassGenerator(target.packageName(), graph.subjectName(), target.reactive(),
            target.processorName(), subjectConfig.accessRoles()).generate());
    }

    /**
     * Returns the path to the subject for every referencing entity, in the
     * order an erasure must clear them.
     *
     * @param  graph  the resolved subject graph.
     * @param  target the emission target.
     * @return        the paths by owning entity, iteration-stable.
     */
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private static
        Map<SourceType, PrivacySubjectPath> pathsOf(final SubjectGraph graph, final PrivacyEmissionTarget target) {

        // Keyed on the declaration instances the graph already holds, and de-duplicated by qualified
        // name: a source backend may hand out a fresh wrapper per lookup with no value equality, so
        // two references from one entity must still collapse to a single entry.
        final Map<String, SourceType> ownersByName = new LinkedHashMap<>();
        final Map<SourceType, PrivacySubjectPath> paths = new LinkedHashMap<>();

        for (final SubjectReference reference: graph.references()) {

            final SourceType owner
                = ownersByName.computeIfAbsent(reference.owner().qualifiedName(), name -> reference.owner());

            paths.computeIfAbsent(owner, key -> new PrivacySubjectPath(referencePath(reference, target.reactive()),
                target.subjectIdType(), reference.depth()));
        }
        return paths;
    }

    private static void emitContribution(
        final List<JavaFile> sink, final SourceType entity, final PrivacySubjectPath subjectPath,
        final PrivacyEmissionTarget target, final SourceEnvironment environment) {

        final PersonalDataConfig config = SourcePersonalDataConfigReader.read(entity, environment);
        final String entityName = entity.simpleName();
        final ClassName entityType = target.persistentTypeOf(entity);

        if (target.reactive()) {

            sink.add(new ReactivePrivacyContributionGenerator(target.packageName(), entityName, entityType, config,
                subjectPath, target.processorName()).generate());
            return;
        }
        sink.add(new PrivacyContributionGenerator(target.packageName(), entityName, entityType, config, subjectPath,
            target.processorName()).generate());
    }

    /**
     * Returns whether any reference was left unresolved, reporting each as
     * a build error.
     *
     * @param  graph       the resolved subject graph.
     * @param  environment the sink errors are reported through.
     * @return             {@code true} when at least one error was reported.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean reportUnresolved(final SubjectGraph graph, final SourceEnvironment environment) {

        for (final UnresolvedReference unresolved: graph.unresolved()) {

            environment.error("This entity "
                + unresolved.reason()
                + ". Add a relationship from this entity towards the data subject, mark the field holding the "
                + "subject's identifier @SubjectId if it references the subject by a plain value, or remove the "
                + "@PersonalData annotations if its fields are not personal data.", unresolved.owner());
        }
        return !graph.unresolved().isEmpty();
    }

    /**
     * Returns the path an entity reaches the subject's identifier through.
     *
     * <p>
     * The blocking form is a JPQL property path walking into the referenced
     * entity; the reactive form is the foreign-key column on the entity's
     * own table, because {@code R2dbcEntityTemplate} matches on columns and
     * has no notion of traversing an association.
     * </p>
     *
     * @param  reference the resolved reference.
     * @param  reactive  whether the reactive form is emitted.
     * @return           the path or column.
     */
    private static String referencePath(final SubjectReference reference, final boolean reactive) {

        if (reference.byKey()) {

            return keyPath(reference, reactive);
        }

        if (reactive) {

            return toColumn(reference.fieldName()) + "_id";
        }
        return reference.fieldName() + ".id";
    }

    // A @SubjectId field: the property itself in JPQL, its own column when reactive — unlike a relationship, the
    // field already is the identifier, so nothing is appended or walked into.
    private static String keyPath(final SubjectReference reference, final boolean reactive) {

        if (reactive) {

            return toColumn(reference.fieldName());
        }
        return reference.fieldName();
    }

    // Reports every @SubjectId field whose type is not the subject's identifier type. A mismatch would compare the
    // wrong kind of value at erasure and match nothing, silently leaving the rows in place, so it fails the build.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean reportKeyTypeMismatches(
        final SubjectGraph graph, final PrivacyEmissionTarget target, final SourceEnvironment environment) {

        boolean mismatched = false;

        for (final SubjectReference reference: graph.references()) {

            if (reference.byKey() && !keyTypeMatches(reference, target.subjectIdType())) {

                environment.error("The @SubjectId field '"
                    + reference.fieldName()
                    + "' is not of the data subject's identifier type "
                    + target.subjectIdType()
                    + ", so an export or erasure could never match the subject's rows. Declare the field with that "
                    + "type.", reference.owner());
                mismatched = true;
            }
        }
        return mismatched;
    }

    private static boolean keyTypeMatches(final SubjectReference reference, final TypeName subjectIdType) {

        return reference.owner()
            .properties()
            .stream()
            .filter(property -> property.simpleName().equals(reference.fieldName()))
            .allMatch(property -> property.type().typeName().box().equals(subjectIdType.box()));
    }

    private static String toColumn(final String fieldName) {

        final StringBuilder column = new StringBuilder(fieldName.length() + 4);

        for (int index = 0; index < fieldName.length(); index++) {

            final char character = fieldName.charAt(index);

            if (Character.isUpperCase(character) && index > 0) {

                column.append('_');
            }
            column.append(Character.toLowerCase(character));
        }
        return column.toString();
    }
}
