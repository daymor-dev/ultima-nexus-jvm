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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

/**
 * Compares the schema a generated JPA mapping expects with the schema a
 * generated migration creates, and reports every difference the persistence
 * provider's startup validation would refuse.
 *
 * <p>
 * The comparison mirrors what schema validation checks, and nothing more:
 * every mapped table exists, every mapped column exists in it with a
 * compatible type (see {@link SqlTypeFamily}), and every sequence an
 * identifier is drawn from exists and advances by the allocation size the
 * mapping reserves. It adds the two checks validation leaves to the first
 * insert: a key the mapping expects the database to generate must be created
 * as an identity column, and a column the migration creates {@code NOT NULL}
 * without a default must be one the mapping writes. Any other table or column
 * only the migration declares is not a difference — the provider never reads
 * it.
 * </p>
 *
 * <p>
 * Validation at startup stops at the first difference, so a schema with
 * several needs several failed boots to reveal them. This comparison lists
 * all of them at once.
 * </p>
 *
 * {@snippet :
 *
 * List<SchemaMismatch> mismatches = SchemaConsistency.compare(mapped, migrated);
 *
 * if (!mismatches.isEmpty()) {
 *
 *     environment.error(SchemaConsistency.describe(mismatches), source);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SchemaConsistency {

    /** The subject prefix of a table. */
    private static final String TABLE = "table ";

    /** The subject prefix of a column. */
    private static final String COLUMN = "column ";

    /** The subject prefix of a sequence. */
    private static final String SEQUENCE = "sequence ";

    /** The opening of a problem naming the mapped type. */
    private static final String MAPPED_AS = "is mapped as ";

    /** The opening of a problem naming the mapped allocation size. */
    private static final String MAPPED_ALLOCATION = "is mapped with allocationSize ";

    /** The close of a problem where the migration lacks the object. */
    private static final String NOT_CREATED = " but the migration does not create it";

    /** The count a report names in the singular. */
    private static final int SINGLE = 1;

    /** The line prefix of one mismatch in a report. */
    private static final String BULLET = "\n  - ";

    private SchemaConsistency() {

        // Not instantiable
    }

    /**
     * Returns every difference between what the mapping expects and what the
     * migration creates.
     *
     * {@snippet :
     *
     * List<SchemaMismatch> mismatches = SchemaConsistency.compare(mapped, migrated);
     * }
     *
     * @param  mapped   the schema the generated mapping expects.
     * @param  migrated the schema the generated migration creates.
     * @return          every mismatch, in the mapping's declaration order;
     *                  empty when the two agree.
     */
    public static List<SchemaMismatch> compare(final SchemaSnapshot mapped, final SchemaSnapshot migrated) {

        final List<SchemaMismatch> mismatches = new ArrayList<>();

        for (final String description: mapped.unresolved()) {

            mismatches.add(new SchemaMismatch("mapping", description));
        }

        for (final Map.Entry<String, Map<String, SchemaSnapshot.Column>> table: mapped.tables().entrySet()) {

            compareTable(mismatches, table.getKey(), table.getValue(), migrated.columnsOf(table.getKey()));
        }

        for (final Map.Entry<String, Long> sequence: mapped.sequences().entrySet()) {

            compareSequence(mismatches, sequence.getKey(), sequence.getValue(), migrated.sequences());
        }
        return List.copyOf(mismatches);
    }

    /**
     * Renders mismatches as one diagnostic, one line per mismatch.
     *
     * {@snippet :
     *
     * String report = SchemaConsistency.describe(mismatches);
     * }
     *
     * @param  mismatches the mismatches to report.
     * @return            the report.
     */
    public static String describe(final List<SchemaMismatch> mismatches) {

        return "The generated migration does not create the schema the generated JPA mapping expects ("
            + mismatches.size()
            + " mismatch"
            + plural(mismatches.size())
            + "); a database migrated with these scripts fails schema validation at startup:"
            + mismatches.stream().map(mismatch -> BULLET + mismatch.message()).collect(Collectors.joining());
    }

    private static String plural(final int count) {

        if (count == SINGLE) {

            return "";
        }
        return "es";
    }

    private static void compareTable(
        final List<SchemaMismatch> mismatches, final String table, final Map<String, SchemaSnapshot.Column> expected,
        final @Nullable Map<String, SchemaSnapshot.Column> created) {

        if (created == null) {

            mismatches.add(new SchemaMismatch(TABLE + table, "is mapped" + NOT_CREATED));
            return;
        }

        for (final Map.Entry<String, SchemaSnapshot.Column> column: expected.entrySet()) {

            compareColumn(mismatches, table + '.' + column.getKey(), column.getValue(), created.get(column.getKey()));
        }

        for (final Map.Entry<String, SchemaSnapshot.Column> column: created.entrySet()) {

            if (column.getValue().required() && !expected.containsKey(column.getKey())) {

                mismatches.add(new SchemaMismatch(COLUMN + table + '.' + column.getKey(),
                    "is created NOT NULL without a default by the migration, but the mapping never writes it, "
                        + "so every insert fails"));
            }
        }
    }

    private static void compareColumn(
        final List<SchemaMismatch> mismatches, final String subject, final SchemaSnapshot.Column expected,
        final SchemaSnapshot.@Nullable Column created) {

        if (created == null) {

            mismatches.add(new SchemaMismatch(COLUMN + subject, MAPPED_AS + expected.declaredType() + NOT_CREATED));
            return;
        }

        if (!expected.family().matches(expected.declaredType(), created.family(), created.declaredType())) {

            mismatches.add(new SchemaMismatch(COLUMN + subject,
                MAPPED_AS + expected.declaredType() + " but the migration creates it as " + created.declaredType()));
        }

        if (expected.generatedKey() && !created.generatedKey()) {

            mismatches.add(new SchemaMismatch(COLUMN + subject,
                "is a key the mapping expects the database to generate, but the migration creates it without "
                    + "an identity default, so every insert fails"));
        }
    }

    private static void compareSequence(
        final List<SchemaMismatch> mismatches, final String sequence, final long increment,
        final Map<String, Long> created) {

        final Long createdIncrement = created.get(sequence);

        if (createdIncrement == null) {

            mismatches.add(new SchemaMismatch(SEQUENCE + sequence, MAPPED_ALLOCATION + increment + NOT_CREATED));
        } else if (createdIncrement != increment) {

            mismatches.add(new SchemaMismatch(SEQUENCE + sequence,
                MAPPED_ALLOCATION + increment + " but the migration creates it with INCREMENT BY " + createdIncrement));
        }
    }
}
