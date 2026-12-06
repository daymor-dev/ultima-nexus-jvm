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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.List;
import java.util.Map;

/**
 * Resolved schema configuration from the {@code @Schema}
 * annotation and field-level {@code @Indexed}/{@code @Unique}/
 * {@code @Check} annotations — indexes, unique constraints,
 * check constraints, and full-text search configuration to
 * emit on the generated entity's {@code @Table} and column
 * annotations.
 *
 * {@snippet :
 *
 * SchemaConfig config = SchemaConfigResolver.resolve(typeElement, processingEnv);
 *
 * if (!config.isEmpty()) {
 *
 *     // Emit @Table(indexes = ..., uniqueConstraints = ...,
 *     // check = ...)
 * }
 * }
 *
 * @param  indexes           the table-level index definitions
 * @param  uniqueConstraints the table-level unique constraints
 * @param  tableChecks       table-level CHECK constraints
 * @param  columnChecks      per-column CHECK constraints,
 *                           keyed by field name
 * @param  fullTextSearch    the full-text search config, never
 *                           {@code null} (use
 *                           {@link FullTextSearchConfig#EMPTY}
 *                           when disabled)
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
public record SchemaConfig(
    List<IndexDefinition> indexes, List<UniqueConstraintDefinition> uniqueConstraints,
    List<CheckConstraintDefinition> tableChecks, Map<String, List<CheckConstraintDefinition>> columnChecks,
    FullTextSearchConfig fullTextSearch) {

    /** The default empty config. */
    public static final SchemaConfig EMPTY
        = new SchemaConfig(List.of(), List.of(), List.of(), Map.of(), FullTextSearchConfig.EMPTY);

    /**
     * Creates a schema config with defensive copies of all
     * collections.
     *
     * @param indexes           the index definitions
     * @param uniqueConstraints the unique constraint definitions
     * @param tableChecks       the table-level check constraints
     * @param columnChecks      the per-column check constraints
     * @param fullTextSearch    the full-text search config
     */
    public SchemaConfig {

        indexes = List.copyOf(indexes);
        uniqueConstraints = List.copyOf(uniqueConstraints);
        tableChecks = List.copyOf(tableChecks);
        columnChecks = Map.copyOf(columnChecks);
    }

    /**
     * Whether any indexes, unique constraints, check
     * constraints, or full-text search fields are declared.
     *
     * @return {@code true} if all lists, maps, and the FTS
     *         config are empty
     */
    public boolean isEmpty() {

        return indexes.isEmpty()
            && uniqueConstraints.isEmpty()
            && tableChecks.isEmpty()
            && columnChecks.isEmpty()
            && fullTextSearch.isEmpty();
    }

    /**
     * Returns the check constraints for a given column, or an
     * empty list if none are declared.
     *
     * @param  columnFieldName the record-component / field name
     * @return                 the column's check constraints
     */
    public List<CheckConstraintDefinition> checksForColumn(final String columnFieldName) {

        return columnChecks.getOrDefault(columnFieldName, List.of());
    }

    /**
     * A database index definition.
     *
     * @param name    the index name (empty for auto-derived)
     * @param columns the column names in order
     * @param unique  whether the index is unique
     * @param where   the row predicate for a partial index, empty when it covers
     *                every row
     */
    public record IndexDefinition(String name, List<String> columns, boolean unique, String where) {

        /**
         * Creates an index definition with a defensive column
         * list copy.
         *
         * @param name    the index name
         * @param columns the column names
         * @param unique  the unique flag
         * @param where   the row predicate, or empty
         */
        public IndexDefinition {

            columns = List.copyOf(columns);

            if (where == null) {

                where = "";
            }
        }

        /**
         * Creates a definition for an index covering every row.
         *
         * @param  name    the index name.
         * @param  columns the column names.
         * @param  unique  whether the index is unique.
         * @return         the definition.
         */
        public static IndexDefinition of(final String name, final List<String> columns, final boolean unique) {

            return new IndexDefinition(name, columns, unique, "");
        }

        /**
         * Whether the index covers only some of the table's rows.
         *
         * @return {@code true} when a predicate limits it.
         */
        public boolean partial() {

            return !where.isEmpty();
        }
    }

    /**
     * A unique constraint definition.
     *
     * @param name    the constraint name (empty for
     *                auto-derived)
     * @param columns the column names in order
     */
    public record UniqueConstraintDefinition(String name, List<String> columns) {

        /**
         * Creates a unique constraint with a defensive column
         * list copy.
         *
         * @param name    the constraint name
         * @param columns the column names
         */
        public UniqueConstraintDefinition {

            columns = List.copyOf(columns);
        }
    }

    /**
     * A database {@code CHECK} constraint definition.
     *
     * @param name       the constraint name (empty for
     *                   provider default)
     * @param expression the SQL expression
     */
    public record CheckConstraintDefinition(String name, String expression) {}

    /**
     * PostgreSQL full-text search configuration derived from
     * {@code @Schema(searchable = ...)} and field-level
     * {@code @Searchable} markers.
     *
     * <p>
     * When non-empty, the entity generator emits an additional
     * {@code tsvector} column backed by a {@code GENERATED
     * ALWAYS AS ... STORED} expression over the listed fields.
     * The matching {@code GIN} index is created at runtime by
     * {@code FullTextSearchAdditionalMappingContributor} in
     * {@code spring-data-filter}.
     * </p>
     *
     * @param fields the record-component names included in the
     *               tsvector expression, in declaration order
     */
    public record FullTextSearchConfig(List<String> fields) {

        /** Empty config — full-text search disabled. */
        public static final FullTextSearchConfig EMPTY = new FullTextSearchConfig(List.of());

        /**
         * Creates a full-text search config with a defensive
         * copy of the field list.
         *
         * @param fields the record-component names
         */
        public FullTextSearchConfig {

            fields = List.copyOf(fields);
        }

        /**
         * Whether full-text search is disabled.
         *
         * @return {@code true} if no fields are declared
         */
        public boolean isEmpty() {

            return fields.isEmpty();
        }
    }
}
