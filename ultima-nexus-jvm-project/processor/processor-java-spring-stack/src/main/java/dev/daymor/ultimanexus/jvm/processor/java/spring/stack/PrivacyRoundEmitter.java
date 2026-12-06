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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraph;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraphScanner;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.ResolvedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityPackageReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the round's data-subject graph and writes the privacy artefacts
 * it implies.
 *
 * <p>
 * Privacy is the one capability resolved per round rather than per entity:
 * an access export and an erasure both span every entity reaching the data
 * subject, so what each entity contributes can only be decided once the
 * graph as a whole is known. This class holds that round-level step so the
 * stack processor keeps its per-entity shape.
 * </p>
 *
 * {@snippet :
 *
 * new PrivacyRoundEmitter(environment, "proc.Name").emit(roundEntities);
 * }
 *
 * @author Malcolm Rozé
 * @see    PrivacyStackEmitter
 * @since  0.9.0
 */
final class PrivacyRoundEmitter {

    /** The annotation the entity naming configuration is read from. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The annotation member carrying the entity naming configuration. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The suffix the generated persistent entity class carries by default. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The interface an entity declares its identifier type through. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identifier field name an entity is expected to carry. */
    private static final String ID_FIELD = "id";

    /** The processing environment artefacts are written through. */
    private final SourceEnvironment environment;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a round emitter for the current compilation round.
     *
     * @param environment   the host compiler services.
     * @param processorName the canonical processor name.
     */
    PrivacyRoundEmitter(final SourceEnvironment environment, final String processorName) {

        this.environment = Objects.requireNonNull(environment, "environment");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Scans the round's entities and writes the privacy artefacts.
     *
     * @param roundEntities the round's entity types.
     */
    void emit(final List<? extends SourceType> roundEntities) {

        if (PersistPhase.from(environment.options()) == PersistPhase.MIGRATIONS) {

            // The migrations phase only emits schema; the privacy artefacts are application code.
            return;
        }
        final SubjectGraph graph = SubjectGraphScanner.scan(roundEntities, environment);
        final SourceType subject = graph.subject();

        if (subject == null) {

            // The scan itself already reported any orphaned personal data; with no data subject there is nothing
            // for a privacy request to be answered about, so nothing to emit either.
            return;
        }
        final List<JavaFile> files = new ArrayList<>();
        final boolean reactive = isReactive(roundEntities, DefaultPersistence.from(environment.options()));
        PrivacyStackEmitter.emit(files, graph, new PrivacyEmissionTarget(subject.packageName(), reactive, processorName,
            PrivacyRoundEmitter::persistentTypeOf, subjectIdTypeOf(subject)), environment);

        for (final JavaFile file: files) {

            environment.output().write(file, subject);
        }
    }

    /**
     * Returns the package the artefacts are emitted into — the one
     * declaring the data subject, so the generated contributions can read
     * the entities they answer for.
     * /**
     * Returns the persistent entity class the stack generator emits for an
     * annotated source type.
     *
     * <p>
     * Resolved the same way the stack generator resolves it, so the privacy
     * statements name the class JPA actually maps rather than the annotated
     * source record, which is not an entity at all.
     * </p>
     *
     * @param  source the annotated source type.
     * @return        the persistent entity class.
     */
    private static ClassName persistentTypeOf(final SourceType source) {

        final ResolvedConfig config = SourceEntityConfigReader.read(source, STACK_ANNOTATION, ENTITY_CONFIG_ATTR);
        final String resolvedPackage
            = SourceEntityPackageReader.read(source, config.packageName(), source.packageName());
        return ClassName.get(resolvedPackage, source.simpleName() + suffixOf(config));
    }

    /**
     * Returns the data subject's identifier type.
     *
     * <p>
     * A privacy request carries the subject's identifier as text, because
     * it arrives over HTTP, so the generated statements must convert it to
     * whatever the entity's identifier actually is before matching. Falls
     * back to {@code String} when the type cannot be resolved, which is
     * already what the request carries.
     * </p>
     *
     * @param  subject the data-subject entity.
     * @return         the identifier type.
     */
    private static TypeName subjectIdTypeOf(final SourceType subject) {

        final TypeName idType = SourceAnnotations.resolveIdType(subject, IDENTIFIABLE_FQN, ID_FIELD);

        if (idType == null) {

            return ClassName.get(String.class);
        }
        return idType;
    }

    private static String suffixOf(final ResolvedConfig config) {

        if (config.entitySuffix().isEmpty()) {

            return ENTITY_SUFFIX;
        }
        return config.entitySuffix();
    }

    /**
     * Returns whether the application's entities run on the reactive stack.
     *
     * <p>
     * A privacy request spans every entity at once, so the stack is a
     * property of the application rather than of any one entity: if any
     * entity declares a reactive adapter, the reactive contributions are
     * what can reach the data.
     * </p>
     *
     * <p>
     * An entity without an adapter of its own is judged by the stack's default persistence.
     * </p>
     *
     * @param  roundEntities the round's entity types.
     * @param  persistence   the stack's default persistence.
     * @return               {@code true} when the reactive artefacts apply.
     */
    private static
        boolean isReactive(final List<? extends SourceType> roundEntities, final DefaultPersistence persistence) {

        for (final SourceType entity: roundEntities) {

            if (SourceAdapterPlanReader.resolve(entity, persistence).isReactive()) {

                return true;
            }
        }
        return false;
    }
}
