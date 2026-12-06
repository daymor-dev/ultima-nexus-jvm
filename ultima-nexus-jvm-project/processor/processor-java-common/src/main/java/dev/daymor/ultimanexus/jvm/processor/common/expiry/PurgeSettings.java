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

import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.CronSyntax;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The checks every purge declaration shares: its name, cadence, limits, retentions, table and temporal columns.
 *
 * <p>
 * {@code @Expires} and {@code @PurgeChildless} are scheduled, bounded batch deletes that differ only in the rule
 * they apply, so what makes a declaration unusable (a name an operator could not retune it by, a malformed cron, a
 * limit outside its cap, a column that is not temporal or not indexed) is decided here once. Every check appends the
 * problem, worded to continue the sentence the reader opens, and returns a usable fallback.
 * </p>
 *
 * {@snippet :
 *
 * String name = PurgeSettings.nameOf(annotation, "LoginAttempt", "-expiry", problems);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryConfigReader
 * @see    ChildlessConfigReader
 * @since  0.9.0
 */
final class PurgeSettings {

    /** The fully-qualified name of the {@code @Indexed} annotation. */
    static final String INDEXED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Indexed";

    /** The primary-key column of a generated table. */
    static final String ID_COLUMN = "id";

    /** The duration that waits for nothing. */
    static final String NO_WAIT = "PT0S";

    /** The default cadence: the top of every hour. */
    static final String DEFAULT_CRON = "0 0 * * * *";

    /** The default batch size. */
    static final int DEFAULT_BATCH_SIZE = 1_000;

    /** The default batch count. */
    static final int DEFAULT_MAX_BATCHES = 100;

    /** The fully-qualified name of the {@code @CompositeKey} annotation. */
    private static final String COMPOSITE_KEY_FQN = "dev.daymor.ultimanexus.jvm.annotation.CompositeKey";

    /** The most rows one batch, or batches one run, may be configured to. */
    private static final int LIMIT_CEILING = 10_000;

    /** A name an operator can retune the purge by, and a property key can carry. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]*");

    /** A schema name, which the migration splices in unquoted. */
    private static final Pattern SCHEMA = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    /** The temporal types a purge can compare, with the {@code ExpiryColumn} constant each binds as. */
    private static final Map<String, String> COLUMN_TYPES
        = Map.of("java.time.Instant", "INSTANT", "java.time.OffsetDateTime", "OFFSET_DATE_TIME",
            "java.time.LocalDateTime", "LOCAL_DATE_TIME", "java.time.LocalDate", "LOCAL_DATE");

    private PurgeSettings() {

        // Not instantiable
    }

    static String nameOf(
        final SourceAnnotation annotation, final String entityName, final String suffix, final List<String> problems) {

        final String declared = annotation.stringValue("name").orElse("");
        final String name;

        if (declared.isEmpty()) {

            name = NamingConventions.toKebabCase(entityName) + suffix;
        } else {

            name = declared;
        }

        if (!NAME.matcher(name).matches()) {

            problems.add("names its purge \""
                + name
                + "\", which an operator could not retune it by: use letters,"
                + " digits, '-' and '_' only.");
        }
        return name;
    }

    /**
     * Finds the record component named {@code field} and returns the {@code ExpiryColumn} constant for its type.
     *
     * @param  source   the entity
     * @param  role     what the component is for, in the diagnostics ({@code field}, {@code spent field})
     * @param  field    the component's name
     * @param  problems the diagnostics
     * @return          the constant, or empty when the component is missing, not temporal or not indexed.
     */
    static String temporalColumnType(
        final SourceType source, final String role, final String field, final List<String> problems) {

        for (final SourceProperty property: source.properties()) {

            if (property.simpleName().equals(field)) {

                return checkedTemporal(property, role, problems);
            }
        }
        problems.add(names(role, field) + ", which the record does not declare.");
        return "";
    }

    static String names(final String role, final String field) {

        return "names the " + role + " \"" + field + '"';
    }

    /**
     * Returns the {@code ExpiryColumn} constant for a component's type.
     *
     * @param  property the component
     * @return          the constant, or empty when the type is not temporal.
     */
    static String temporalTypeOf(final SourceProperty property) {

        return COLUMN_TYPES.getOrDefault(property.type().qualifiedName(), "");
    }

    private static
        String checkedTemporal(final SourceProperty property, final String role, final List<String> problems) {

        final String type = temporalTypeOf(property);

        if (type.isEmpty()) {

            problems.add(names(role, property.simpleName())
                + " of type "
                + property.type().qualifiedName()
                + ", which cannot say when a row expires: use an Instant, OffsetDateTime, LocalDateTime or"
                + " LocalDate.");
            return "";
        }
        requireIndex(property, role, problems);
        return type;
    }

    static void requireIndex(final SourceProperty property, final String role, final List<String> problems) {

        if (!property.hasAnnotation(INDEXED_FQN)) {

            problems.add(names(role, property.simpleName())
                + " without an index: add @Indexed to it, or"
                + " every purge run would scan the whole table.");
        }
    }

    static boolean hasCompositeKey(final SourceType source) {

        return source.hasAnnotation(COMPOSITE_KEY_FQN)
            || source.properties().stream().anyMatch(property -> property.hasAnnotation(COMPOSITE_KEY_FQN));
    }

    /**
     * Returns the table as the migration spells it, schema qualified when the entity names a schema.
     *
     * @param  source    the entity owning the table
     * @param  tableName the table
     * @param  problems  the diagnostics
     * @return           the quoted, qualified table.
     */
    static String qualified(final SourceType source, final String tableName, final List<String> problems) {

        final String schema = MigrationDirectiveReader.resolve(source).schema();
        final String table = SqlIdentifiers.quoteForDdl(tableName);

        if (schema.isBlank()) {

            return table;
        }

        if (!SCHEMA.matcher(schema).matches()) {

            problems.add("sits in the schema \""
                + schema
                + "\", which a purge cannot address: use letters, digits and"
                + " '_' only.");
        }
        return schema + '.' + table;
    }

    /**
     * Reads an ISO-8601 duration attribute.
     *
     * @param  annotation the declaration
     * @param  attribute  the attribute
     * @param  fallback   the duration used when the attribute is absent
     * @param  label      what the duration is, in the diagnostics ({@code retention}, {@code spent retention})
     * @param  problems   the diagnostics
     * @return            the duration, or zero when it is malformed or negative.
     */
    static Duration durationOf(
        final SourceAnnotation annotation, final String attribute, final String fallback, final String label,
        final List<String> problems) {

        final String declared = annotation.stringValue(attribute).orElse(fallback);

        try {

            final Duration duration = Duration.parse(declared);

            if (!duration.isNegative()) {

                return duration;
            }
            problems.add("keeps rows for a negative time (\"" + declared + "\").");
        } catch (final DateTimeParseException failure) {

            problems.add("gives the "
                + label
                + " \""
                + declared
                + "\", which is not an ISO-8601 duration such as PT12H or P30D.");
        }
        return Duration.ZERO;
    }

    static String cronOf(final SourceAnnotation annotation, final List<String> problems) {

        final String cron = annotation.stringValue("cron").orElse(DEFAULT_CRON);
        final String problem = CronSyntax.validate(cron);

        if (problem != null) {

            problems.add("has a malformed cron expression \"" + cron + "\": " + problem + '.');
        }
        return cron;
    }

    static String zoneOf(final SourceAnnotation annotation, final List<String> problems) {

        final String zone = annotation.stringValue("zone").orElse("");

        if (zone.isEmpty()) {

            return zone;
        }

        try {

            ZoneId.of(zone);
        } catch (final DateTimeException failure) {

            problems.add("names the time zone \"" + zone + "\", which is not a zone id.");
        }
        return zone;
    }

    static int limitOf(
        final SourceAnnotation annotation, final String attribute, final int fallback, final List<String> problems) {

        final int value = annotation.intValue(attribute).orElse(fallback);

        if (value < 1 || value > LIMIT_CEILING) {

            problems.add("sets " + attribute + " to " + value + ", outside 1 to " + LIMIT_CEILING + '.');
        }
        return value;
    }
}
