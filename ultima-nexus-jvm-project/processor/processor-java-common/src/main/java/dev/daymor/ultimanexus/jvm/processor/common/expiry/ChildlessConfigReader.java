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

package dev.daymor.ultimanexus.jvm.processor.common.expiry;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceEntityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads and validates the {@code @PurgeChildless} declaration on an entity.
 *
 * <p>
 * A purge is refused at build time, with the fix in the message, when it could never run or could take a parent that
 * is still needed: no relational store, a composite key, no child named, a child that cannot be read or is not a
 * generated entity, a child property that is missing or does not point at the parent, a creation field that is
 * missing, not temporal or not indexed, a grace that is zero or negative, a malformed cadence or limit, or a name an
 * operator could not retune it by.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ChildlessConfig> config
 *     = ChildlessConfigReader.read(source, "SignInSession", "sign_in_session", plan, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ChildlessConfig
 * @since  0.9.0
 */
public final class ChildlessConfigReader {

    /** The fully-qualified name of the {@code @PurgeChildless} annotation. */
    public static final String PURGE_CHILDLESS_FQN = "dev.daymor.ultimanexus.jvm.annotation.PurgeChildless";

    /** The fully-qualified name of the {@code @GenerateStack} annotation, which configures the child's table. */
    private static final String GENERATE_STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The fully-qualified name of the {@code @Relationship} annotation. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The attribute of {@code @GenerateStack} holding the entity configuration. */
    private static final String ENTITY_CONFIG_ATTR = "entity";

    /** The suffix of a derived schedule name. */
    private static final String NAME_SUFFIX = "-childless";

    /** The opening of every diagnostic. */
    private static final String PREFIX = "The @PurgeChildless on \"";

    /** The role of the creation component, in the diagnostics. */
    private static final String FIELD_ROLE = "field";

    /** The attribute holding the grace. */
    private static final String AFTER_ATTR = "after";

    /** The grace used when the declaration names none. */
    private static final String DEFAULT_GRACE = "PT1H";

    /** The words between a child and the property that points at the parent. */
    private static final String THROUGH = "\" through \"";

    /** The opening of a diagnostic about one child. */
    private static final String NAMES_THE_CHILD = "names the child \"";

    private ChildlessConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @PurgeChildless} declaration of an entity from its metadata, reporting every problem as a
     * build error.
     *
     * @param  source      the annotated parent entity.
     * @param  metadata    the parent's metadata, which names it, its table and its adapters.
     * @param  environment the diagnostic sink, which also finds the child types.
     * @return             the validated declaration; empty when the entity declares none or declares it wrongly.
     */
    public static Optional<ChildlessConfig> read(
        final SourceType source, final EntityMetadata metadata, final SourceEnvironment environment) {

        return read(source, metadata.entitySimpleName(), metadata.tableName(), metadata.adapterPlan(), environment);
    }

    /**
     * Reads the {@code @PurgeChildless} declaration of an entity, reporting every problem as a build error.
     *
     * @param  source      the annotated parent entity.
     * @param  entityName  the entity's simple name, from which an unnamed purge takes its name.
     * @param  tableName   the table the parent persists to.
     * @param  adapterPlan the parent's adapters, which must include a relational store.
     * @param  environment the diagnostic sink, which also finds the child types.
     * @return             the validated declaration; empty when the entity declares none or declares it wrongly.
     */
    public static Optional<ChildlessConfig> read(
        final SourceType source, final String entityName, final String tableName, final AdapterPlan adapterPlan,
        final SourceEnvironment environment) {

        final Optional<SourceAnnotation> declared = source.annotation(PURGE_CHILDLESS_FQN);

        if (declared.isEmpty()) {

            return Optional.empty();
        }
        final List<String> problems = new ArrayList<>();
        final ChildlessConfig config = build(source, declared.get(), entityName, tableName, environment, problems);

        if (!adapterPlan.hasRelationalStore()) {

            problems.add("needs a relational store to delete from: add @PersistJpa, @PersistJdbc, @PersistJooq or"
                + " @PersistR2dbc.");
        }
        problems.forEach(problem -> environment.error(PREFIX + entityName + "\" " + problem, source));

        if (problems.isEmpty()) {

            return Optional.of(config);
        }
        return Optional.empty();
    }

    private static ChildlessConfig build(
        final SourceType source, final SourceAnnotation annotation, final String entityName, final String tableName,
        final SourceEnvironment environment, final List<String> problems) {

        final String name = PurgeSettings.nameOf(annotation, entityName, NAME_SUFFIX, problems);
        final String field = annotation.stringValue(FIELD_ROLE).orElse("");
        final String ageType = PurgeSettings.temporalColumnType(source, FIELD_ROLE, field, problems);

        if (PurgeSettings.hasCompositeKey(source)) {

            problems.add("cannot purge an entity with a composite key: the batch delete addresses rows by a"
                + " single-column key.");
        }
        final ChildlessConfig.Target target
            = new ChildlessConfig.Target(PurgeSettings.qualified(source, tableName, problems), PurgeSettings.ID_COLUMN,
                SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(field)), ageType,
                childrenOf(source, annotation, environment, problems));
        final ExpiryConfig.Limits limits = new ExpiryConfig.Limits(graceOf(annotation, problems),
            PurgeSettings.limitOf(annotation, "batchSize", PurgeSettings.DEFAULT_BATCH_SIZE, problems),
            PurgeSettings.limitOf(annotation, "maxBatches", PurgeSettings.DEFAULT_MAX_BATCHES, problems));

        return new ChildlessConfig(name, target, limits, new ExpiryConfig.Cadence(
            PurgeSettings.cronOf(annotation, problems), PurgeSettings.zoneOf(annotation, problems)));
    }

    private static Duration graceOf(final SourceAnnotation annotation, final List<String> problems) {

        final int before = problems.size();
        final Duration grace = PurgeSettings.durationOf(annotation, AFTER_ATTR, DEFAULT_GRACE, "grace", problems);

        if (problems.size() == before && grace.isZero()) {

            problems.add("gives a zero grace, which would take a parent before its first child can be written: use"
                + " a duration above zero.");
        }
        return grace;
    }

    private static List<ChildlessConfig.Child> childrenOf(
        final SourceType parent, final SourceAnnotation annotation, final SourceEnvironment environment,
        final List<String> problems) {

        final List<SourceAnnotation> declared = annotation.annotationArrayValue("children");
        final List<ChildlessConfig.Child> children = new ArrayList<>();

        if (declared.isEmpty()) {

            problems.add("names no children: a parent with nothing that keeps it alive would be purged at once.");
        }

        for (final SourceAnnotation child: declared) {

            childOf(parent, child, environment, problems).ifPresent(children::add);
        }
        return children;
    }

    private static Optional<ChildlessConfig.Child> childOf(
        final SourceType parent, final SourceAnnotation child, final SourceEnvironment environment,
        final List<String> problems) {

        final String typeName = child.classValue("type").orElse("");
        final String via = child.stringValue("via").orElse("");
        final Optional<SourceType> type = childType(typeName, environment, problems);

        if (type.isEmpty()) {

            return Optional.empty();
        }
        final Optional<SourceProperty> reference = reference(parent, type.get(), via, problems);

        return reference.map(
            property -> new ChildlessConfig.Child(PurgeSettings.qualified(type.get(), tableOf(type.get()), problems),
                SqlIdentifiers.quoteForDdl(keyColumnOf(property))));
    }

    private static Optional<SourceType> childType(
        final String typeName, final SourceEnvironment environment, final List<String> problems) {

        final Optional<SourceType> found = environment.findType(typeName);

        if (found.isEmpty()) {

            problems.add(NAMES_THE_CHILD + typeName + "\", which cannot be read.");
            return Optional.empty();
        }

        if (!found.get().hasAnnotation(GENERATE_STACK_FQN)) {

            problems.add(NAMES_THE_CHILD + typeName + "\", which is not a @GenerateStack entity, so it has no table.");
            return Optional.empty();
        }
        return found;
    }

    private static Optional<SourceProperty> reference(
        final SourceType parent, final SourceType child, final String via, final List<String> problems) {

        final Optional<SourceProperty> reference
            = child.properties().stream().filter(property -> property.simpleName().equals(via)).findFirst();
        final String through = NAMES_THE_CHILD + child.qualifiedName() + THROUGH + via + '"';

        if (reference.isEmpty()) {

            problems.add(through + ", which it does not declare.");
            return Optional.empty();
        }

        if (!reference.get().type().qualifiedName().equals(parent.qualifiedName())) {

            problems.add(through
                + ", which is a "
                + reference.get().type().qualifiedName()
                + ", not a "
                + parent.qualifiedName()
                + ": name the property that points at the parent.");
            return Optional.empty();
        }
        return reference;
    }

    private static String tableOf(final SourceType type) {

        final String declared = SourceEntityConfigReader.read(type, GENERATE_STACK_FQN, ENTITY_CONFIG_ATTR).tableName();

        if (declared.isEmpty()) {

            return NamingConventions.toSnakeCase(type.simpleName());
        }
        return declared;
    }

    private static String keyColumnOf(final SourceProperty reference) {

        final String joinColumn = reference.annotation(RELATIONSHIP_FQN)
            .flatMap(relationship -> relationship.stringValue("joinColumn"))
            .orElse("");

        return ForeignKeyColumns.of(reference.simpleName(), joinColumn);
    }
}
