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

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads and validates the {@code @Expires} declaration on an entity.
 *
 * <p>
 * A purge is refused at build time, with the fix in the message, when it could never run or would hurt the table
 * it is meant to keep small: no relational store to delete from, a composite key the keyed batch delete cannot
 * address, a field that is missing or not temporal, a field without an index, a spent component that is neither a
 * boolean nor temporal or has no index, a spent retention a boolean cannot honour, a malformed retention, cadence or
 * limit, or a name an operator could not retune it by.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ExpiryConfig> config = ExpiryConfigReader.read(source, "LoginAttempt", "login_attempt", plan, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryConfig
 * @since  0.9.0
 */
public final class ExpiryConfigReader {

    /** The fully-qualified name of the {@code @Expires} annotation. */
    public static final String EXPIRES_FQN = "dev.daymor.ultimanexus.jvm.annotation.Expires";

    /** The suffix of a derived schedule name. */
    private static final String NAME_SUFFIX = "-expiry";

    /** The opening of every diagnostic. */
    private static final String PREFIX = "The @Expires on \"";

    /** The attribute naming the spent component. */
    private static final String SPENT_ATTR = "spent";

    /** The attribute holding the retention of spent rows. */
    private static final String SPENT_AFTER_ATTR = "spentAfter";

    /** The attribute naming the expiry component, which is also its role in the diagnostics. */
    private static final String FIELD_ROLE = "field";

    /** The role of the spent component, in the diagnostics. */
    private static final String SPENT_ROLE = "spent field";

    /** The types a boolean spent component may have. */
    private static final List<String> BOOLEAN_TYPES = List.of("boolean", "java.lang.Boolean");

    private ExpiryConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @Expires} declaration of an entity, reporting every problem as a build error.
     *
     * @param  source      the annotated entity.
     * @param  entityName  the entity's simple name, from which an unnamed purge takes its name.
     * @param  tableName   the table the entity persists to.
     * @param  adapterPlan the entity's adapters, which must include a relational store.
     * @param  environment the diagnostic sink.
     * @return             the validated declaration; empty when the entity declares none or declares it wrongly.
     */
    public static Optional<ExpiryConfig> read(
        final SourceType source, final String entityName, final String tableName, final AdapterPlan adapterPlan,
        final SourceEnvironment environment) {

        final Optional<SourceAnnotation> declared = source.annotation(EXPIRES_FQN);

        if (declared.isEmpty()) {

            return Optional.empty();
        }
        final List<String> problems = new ArrayList<>();
        final ExpiryConfig config = build(source, declared.get(), entityName, tableName, problems);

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

    private static ExpiryConfig build(
        final SourceType source, final SourceAnnotation annotation, final String entityName, final String tableName,
        final List<String> problems) {

        final String name = PurgeSettings.nameOf(annotation, entityName, NAME_SUFFIX, problems);
        final String field = annotation.stringValue(FIELD_ROLE).orElse("");
        final String columnType = PurgeSettings.temporalColumnType(source, FIELD_ROLE, field, problems);

        if (PurgeSettings.hasCompositeKey(source)) {

            problems.add("cannot purge an entity with a composite key: the batch delete addresses rows by a"
                + " single-column key.");
        }
        final Optional<ExpiryConfig.Spent> spent = spentOf(source, annotation, problems);
        final ExpiryConfig.Target target
            = new ExpiryConfig.Target(PurgeSettings.qualified(source, tableName, problems), PurgeSettings.ID_COLUMN,
                SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(field)), columnType, spent.orElse(null));
        final ExpiryConfig.Limits limits = new ExpiryConfig.Limits(
            PurgeSettings.durationOf(annotation, "after", PurgeSettings.NO_WAIT, "retention", problems),
            PurgeSettings.limitOf(annotation, "batchSize", PurgeSettings.DEFAULT_BATCH_SIZE, problems),
            PurgeSettings.limitOf(annotation, "maxBatches", PurgeSettings.DEFAULT_MAX_BATCHES, problems),
            spentRetentionOf(annotation, spent.orElse(null), problems));

        return new ExpiryConfig(name, target, limits, new ExpiryConfig.Cadence(
            PurgeSettings.cronOf(annotation, problems), PurgeSettings.zoneOf(annotation, problems)));
    }

    private static Optional<ExpiryConfig.Spent> spentOf(
        final SourceType source, final SourceAnnotation annotation, final List<String> problems) {

        final String component = annotation.stringValue(SPENT_ATTR).orElse("");

        if (component.isEmpty()) {

            if (!PurgeSettings.NO_WAIT.equals(annotation.stringValue(SPENT_AFTER_ATTR).orElse(PurgeSettings.NO_WAIT))) {

                problems.add("gives a spentAfter without naming the spent component it counts from.");
            }
            return Optional.empty();
        }

        for (final SourceProperty property: source.properties()) {

            if (property.simpleName().equals(component)) {

                return spentColumn(property, problems);
            }
        }
        problems.add(PurgeSettings.names(SPENT_ROLE, component) + ", which the record does not declare.");
        return Optional.empty();
    }

    private static
        Optional<ExpiryConfig.Spent> spentColumn(final SourceProperty property, final List<String> problems) {

        final String column = SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(property.simpleName()));

        if (BOOLEAN_TYPES.contains(property.type().qualifiedName())) {

            PurgeSettings.requireIndex(property, SPENT_ROLE, problems);
            return Optional.of(new ExpiryConfig.Spent(column, ""));
        }
        final String type = PurgeSettings.temporalTypeOf(property);

        if (type.isEmpty()) {

            problems.add(PurgeSettings.names(SPENT_ROLE, property.simpleName())
                + " of type "
                + property.type().qualifiedName()
                + ", which cannot mark a row spent: use a boolean, or an Instant, OffsetDateTime, LocalDateTime or"
                + " LocalDate that is set once the row is spent.");
            return Optional.empty();
        }
        PurgeSettings.requireIndex(property, SPENT_ROLE, problems);
        return Optional.of(new ExpiryConfig.Spent(column, type));
    }

    private static Duration spentRetentionOf(
        final SourceAnnotation annotation, final ExpiryConfig.Spent spent, final List<String> problems) {

        final Duration retention = PurgeSettings.durationOf(annotation, SPENT_AFTER_ATTR, PurgeSettings.NO_WAIT,
            "spent retention", problems);

        if (spent != null && spent.isFlag() && !retention.isZero()) {

            problems.add("gives the boolean spent field a spentAfter, but a flag has no moment to count it from: use a"
                + " temporal spent field, or leave spentAfter out.");
        }
        return retention;
    }
}
