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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

/**
 * Resolved configuration for the {@code @Persistence} annotation's
 * runtime-tuning knobs.
 *
 * <p>
 * {@code @Persistence} is the tier-1 entity-shape annotation that
 * groups backend-specific tuning (immutable, dynamic SQL, lifecycle
 * listeners, secondary tables, restorable). This record surfaces
 * every attribute exposed by {@code @Persistence} —
 * {@code immutable}, {@code dynamicInsert},
 * {@code dynamicUpdate}, {@code listeners},
 * {@code secondaryTables}, and {@code restorable}. Each knob is a
 * vendor-neutral capability request; the actual annotation emitted
 * (for example Hibernate's {@code @Immutable} or
 * {@code @DynamicInsert}) is produced by whichever
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension}
 * implements it.
 * </p>
 *
 * <p>
 * {@code restorable} is carried through for use by future CRUD
 * generation; at the entity-emission layer it has no direct
 * effect.
 * </p>
 *
 * <p>
 * Lives in {@code processor-java-common} so both the
 * {@code @GenerateEntity} path and the {@code @GenerateStack} path
 * share the same resolver and the same config shape carried
 * through {@link EntityMetadata}.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceConfig config = SourcePersistenceConfigReader.read(new JavacSourceType(typeElement));
 *
 * if (config.immutable()) {
 *
 *     // backend extension emits the read-only marker and filters
 *     // write operations
 * }
 * }
 *
 * @param  immutable       whether the entity is read-only; the
 *                         registered backend extension emits the
 *                         corresponding marker (for example
 *                         Hibernate's {@code @Immutable})
 * @param  dynamicInsert   whether the backend should emit dynamic
 *                         {@code INSERT} statements (only non-null
 *                         columns)
 * @param  dynamicUpdate   whether the backend should emit dynamic
 *                         {@code UPDATE} statements (only modified
 *                         columns)
 * @param  listeners       entity-listener fully qualified class
 *                         names in source order (preserved because
 *                         the JPA specification invokes listeners
 *                         in declaration order); defensively
 *                         copied to an unmodifiable list
 * @param  secondaryTables secondary-table definitions in source
 *                         order; each entry maps one secondary
 *                         table to the entity; defensively copied
 * @param  restorable      whether the entity's soft-deleted rows
 *                         can be restored through a dedicated
 *                         CRUD operation; requires
 *                         {@code softDelete = true}
 * @param  tableShape      what the table declares beyond its columns — its unique
 *                         constraints and its secondary indexes
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record PersistenceConfig(
    boolean immutable, boolean dynamicInsert, boolean dynamicUpdate, List<String> listeners,
    List<SecondaryTableDefinition> secondaryTables, boolean restorable, TableShape tableShape) {

    /** Empty configuration — no persistence knobs enabled. */
    public static final PersistenceConfig EMPTY
        = new PersistenceConfig(false, false, false, List.of(), List.of(), false, TableShape.EMPTY);

    /**
     * Canonical constructor that defensively copies the listener
     * and secondary-table lists.
     *
     * @param immutable       the immutable flag
     * @param dynamicInsert   the dynamic-insert flag
     * @param dynamicUpdate   the dynamic-update flag
     * @param listeners       the listener class names
     * @param secondaryTables the secondary table definitions
     * @param restorable      the restorable flag
     */
    public PersistenceConfig {

        listeners = List.copyOf(listeners);
        secondaryTables = List.copyOf(secondaryTables);
    }

    /**
     * Creates a configuration with no unique constraints.
     *
     * @param immutable       the immutable flag
     * @param dynamicInsert   the dynamic-insert flag
     * @param dynamicUpdate   the dynamic-update flag
     * @param listeners       the listener class names
     * @param secondaryTables the secondary table definitions
     * @param restorable      the restorable flag
     */
    public PersistenceConfig(
        final boolean immutable, final boolean dynamicInsert, final boolean dynamicUpdate, final List<String> listeners,
        final List<SecondaryTableDefinition> secondaryTables, final boolean restorable) {

        this(immutable, dynamicInsert, dynamicUpdate, listeners, secondaryTables, restorable, TableShape.EMPTY);
    }

    /**
     * The table's unique constraints.
     *
     * @return the constraints, empty when none is declared.
     */
    public List<UniqueConstraintDefinition> uniqueConstraints() {

        return tableShape.uniqueConstraints();
    }

    /**
     * The table's secondary indexes.
     *
     * @return the indexes, empty when none is declared.
     */
    public List<IndexDefinition> indexes() {

        return tableShape.indexes();
    }

    /**
     * The table's {@code CHECK} constraints.
     *
     * @return the constraints, empty when none is declared.
     */
    public List<CheckDefinition> checks() {

        return tableShape.checks();
    }

    /**
     * Returns this configuration with the given unique constraints.
     *
     * @param  constraints the table's unique constraints.
     * @return             a copy carrying the constraints.
     */
    public PersistenceConfig withUniqueConstraints(final List<UniqueConstraintDefinition> constraints) {

        return new PersistenceConfig(immutable, dynamicInsert, dynamicUpdate, listeners, secondaryTables, restorable,
            new TableShape(constraints, indexes(), checks()));
    }

    /**
     * Returns this configuration with the given table shape.
     *
     * @param  shape what the table declares beyond its columns.
     * @return       a copy carrying the shape.
     */
    public PersistenceConfig withTableShape(final TableShape shape) {

        return new PersistenceConfig(immutable, dynamicInsert, dynamicUpdate, listeners, secondaryTables, restorable,
            shape);
    }

    /**
     * Returns this configuration with the given secondary indexes.
     *
     * @param  declared the indexes the entity declares.
     * @return          a copy carrying the indexes.
     */
    public PersistenceConfig withIndexes(final List<IndexDefinition> declared) {

        return new PersistenceConfig(immutable, dynamicInsert, dynamicUpdate, listeners, secondaryTables, restorable,
            new TableShape(uniqueConstraints(), declared, checks()));
    }

    /**
     * Returns whether no persistence knob is enabled.
     *
     * @return {@code true} if nothing is set
     */
    public boolean isEmpty() {

        return !immutable
            && !dynamicInsert
            && !dynamicUpdate
            && !restorable
            && listeners.isEmpty()
            && secondaryTables.isEmpty()
            && uniqueConstraints().isEmpty()
            && indexes().isEmpty();
    }

    /**
     * One unique constraint over one or more columns of the entity's table.
     *
     * <p>
     * Held here, in the backend-neutral metadata, because uniqueness is a
     * property of the table rather than of one vendor's mapping: the migration
     * renderer and every persistence backend read the same declaration.
     * </p>
     *
     * @param  name    the constraint name, empty to let the database derive one.
     * @param  columns the constrained field names, in significant order.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record UniqueConstraintDefinition(String name, List<String> columns) {

        /**
         * Creates a definition with a defensive, order-preserving copy of its
         * column list.
         *
         * @param name    the constraint name.
         * @param columns the constrained field names.
         */
        public UniqueConstraintDefinition {

            columns = List.copyOf(columns);
        }
    }

    /**
     * A single secondary-table definition — one entry per
     * {@code @SecondaryTable}-equivalent annotation to be emitted
     * on the generated entity class by the registered persistence
     * backend.
     *
     * @param  name         the secondary table name (non-empty)
     * @param  pkJoinColumn the name of the primary-key join column
     *                      in the secondary table linking to the
     *                      primary table's PK; empty means "let
     *                      the backend default it to the primary
     *                      entity's PK column name"
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record SecondaryTableDefinition(String name, String pkJoinColumn) {}

    /**
     * One secondary index the entity declares.
     *
     * <p>
     * Held here rather than only on the JPA path, because {@code @Indexed} reached
     * the generated {@code @Table(indexes = ...)} and nothing else: an application
     * that migrates with Flyway got the declaration without the index, and a
     * reactive one — which emits no JPA entity at all — got nothing. Every lookup by
     * that column was then a sequential scan, silently.
     * </p>
     *
     * @param  name    the index name.
     * @param  columns the indexed column names, in significant order.
     * @param  unique  whether the index also constrains those columns to be
     *                 distinct.
     * @param  where   the row predicate for a partial index, empty when it covers
     *                 every row.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record IndexDefinition(String name, List<String> columns, boolean unique, String where) {

        /**
         * Canonical constructor taking an order-preserving copy of the columns.
         *
         * @param name    the index name.
         * @param columns the indexed columns.
         * @param unique  the uniqueness flag.
         * @param where   the row predicate, or empty.
         */
        public IndexDefinition {

            columns = List.copyOf(columns);

            if (where == null) {

                where = "";
            }
        }

        /**
         * Creates an ordinary index covering every row.
         *
         * @param  name    the index name.
         * @param  columns the indexed columns.
         * @return         the definition.
         */
        public static IndexDefinition of(final String name, final List<String> columns) {

            return new IndexDefinition(name, columns, false, "");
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
     * A {@code CHECK} constraint the table declares, from {@code @Check} on the
     * type or on a field.
     *
     * <p>
     * A field-level check is carried like a table-level one: its expression
     * already names the column, and a table constraint enforces exactly what
     * the column constraint would.
     * </p>
     *
     * {@snippet :
     *
     * PersistenceConfig.CheckDefinition check = new PersistenceConfig.CheckDefinition("", "weight_kg <= 1000");
     * }
     *
     * @param  name       the constraint name, empty to let the database name it.
     * @param  expression the SQL boolean expression every row must satisfy.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record CheckDefinition(String name, String expression) {}

    /**
     * What a table declares beyond the columns themselves.
     *
     * <p>
     * Grouped because they are one question asked twice — what shape does this
     * table have besides its columns — and because carrying them separately put
     * the configuration one component past the ceiling, which is the lint naming
     * the missing abstraction rather than complaining about arithmetic.
     * </p>
     *
     * @param  uniqueConstraints the table's unique constraints, single-column and
     *                           composite alike; read by every backend and by the
     *                           migration renderer.
     * @param  indexes           the secondary indexes the entity declares; read by
     *                           the migration renderer, which is the only place an
     *                           index exists on a backend that emits no JPA entity.
     * @param  checks            the {@code CHECK} constraints the entity declares;
     *                           read by the migration renderer, since the generated
     *                           migrations are the only schema the application runs.
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record TableShape(
        List<UniqueConstraintDefinition> uniqueConstraints, List<IndexDefinition> indexes,
        List<CheckDefinition> checks) {

        /** A table declaring none of them. */
        public static final TableShape EMPTY = new TableShape(List.of(), List.of(), List.of());

        /**
         * Canonical constructor taking defensive copies.
         *
         * @param uniqueConstraints the unique constraints.
         * @param indexes           the secondary indexes.
         * @param checks            the check constraints.
         */
        public TableShape {

            uniqueConstraints = List.copyOf(uniqueConstraints);
            indexes = List.copyOf(indexes);
            checks = List.copyOf(checks);
        }
    }
}
