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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A backend-neutral snapshot of a single entity's relational shape,
 * used to render schema documentation (Mermaid ER diagrams and DBML).
 *
 * <p>
 * The model deliberately decouples the renderers from
 * {@code EntityMetadata}: it carries only the table name, the entity
 * simple name, the ordered list of columns, and the outbound
 * relationships. This keeps the renderers testable in isolation and
 * stable against unrelated metadata changes.
 * </p>
 *
 * {@snippet :
 *
 * SchemaModel model = new SchemaModel("Company", "companies",
 *     List.of(new SchemaModel.Column("id", "uuid", false, true, false)), List.of());
 *
 * String table = model.tableName();        // "companies"
 * }
 *
 * @param  entityName    the entity simple name (e.g. {@code "Company"})
 * @param  tableName     the database table name (e.g. {@code "companies"})
 * @param  columns       the ordered list of columns
 * @param  relationships the outbound relationships to other entities
 * @param  foreignKeys   the referential constraints the table's own columns carry
 * @param  shape         what the table declares beyond its columns and keys: its unique
 *                       constraints, secondary indexes and check constraints
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record SchemaModel(
    String entityName, String tableName, List<Column> columns, List<Relationship> relationships,
    List<ForeignKey> foreignKeys, Shape shape) {

    /**
     * Creates a new schema model with defensive, order-preserving
     * copies of its lists.
     *
     * @param entityName    the entity simple name
     * @param tableName     the database table name
     * @param columns       the ordered columns
     * @param relationships the outbound relationships
     * @param foreignKeys   the referential constraints
     * @param shape         the table's unique constraints, indexes and checks
     */
    public SchemaModel {

        columns = Collections.unmodifiableList(new ArrayList<>(columns));
        relationships = Collections.unmodifiableList(new ArrayList<>(relationships));
        foreignKeys = Collections.unmodifiableList(new ArrayList<>(foreignKeys));
    }

    /**
     * Creates a schema model declaring no check constraint.
     *
     * @param entityName        the entity simple name
     * @param tableName         the database table name
     * @param columns           the ordered columns
     * @param relationships     the outbound relationships
     * @param uniqueConstraints the table's unique constraints
     * @param foreignKeys       the referential constraints
     * @param indexes           the secondary indexes
     */
    public SchemaModel(
        final String entityName, final String tableName, final List<Column> columns,
        final List<Relationship> relationships, final List<UniqueConstraint> uniqueConstraints,
        final List<ForeignKey> foreignKeys, final List<Index> indexes) {

        this(entityName, tableName, columns, relationships, foreignKeys,
            new Shape(uniqueConstraints, indexes, List.of()));
    }

    /**
     * Creates a schema model with no unique constraints, keys or indexes.
     *
     * @param entityName    the entity simple name
     * @param tableName     the database table name
     * @param columns       the ordered columns
     * @param relationships the outbound relationships
     */
    public SchemaModel(
        final String entityName, final String tableName, final List<Column> columns,
        final List<Relationship> relationships) {

        this(entityName, tableName, columns, relationships, List.of(), List.of(), List.of());
    }

    /**
     * Creates a schema model with unique constraints but no keys or indexes.
     *
     * @param entityName        the entity simple name
     * @param tableName         the database table name
     * @param columns           the ordered columns
     * @param relationships     the outbound relationships
     * @param uniqueConstraints the table's unique constraints
     */
    public SchemaModel(
        final String entityName, final String tableName, final List<Column> columns,
        final List<Relationship> relationships, final List<UniqueConstraint> uniqueConstraints) {

        this(entityName, tableName, columns, relationships, uniqueConstraints, List.of(), List.of());
    }

    /**
     * The table's unique constraints.
     *
     * @return the constraints, single-column and composite alike.
     */
    public List<UniqueConstraint> uniqueConstraints() {

        return shape.uniqueConstraints();
    }

    /**
     * The table's secondary indexes.
     *
     * @return the indexes.
     */
    public List<Index> indexes() {

        return shape.indexes();
    }

    /**
     * The table's check constraints.
     *
     * @return the checks.
     */
    public List<Check> checks() {

        return shape.checks();
    }

    /**
     * Returns this table with other columns, keeping everything else.
     *
     * @param  replacement the columns, in order.
     * @return             the table.
     */
    public SchemaModel withColumns(final List<Column> replacement) {

        return new SchemaModel(entityName, tableName, replacement, relationships, foreignKeys, shape);
    }

    /**
     * Returns this table with other unique constraints, indexes and checks, keeping everything else.
     *
     * {@snippet :
     *
     * SchemaModel bare = model.withShape(List.of(), List.of(), List.of());
     * }
     *
     * @param  uniqueConstraints the unique constraints.
     * @param  indexes           the secondary indexes.
     * @param  checks            the check constraints.
     * @return                   the table.
     */
    public SchemaModel withShape(
        final List<UniqueConstraint> uniqueConstraints, final List<Index> indexes, final List<Check> checks) {

        return new SchemaModel(entityName, tableName, columns, relationships, foreignKeys,
            new Shape(uniqueConstraints, indexes, checks));
    }

    /**
     * Returns this table with other referential constraints, keeping everything else.
     *
     * @param  replacement the referential constraints.
     * @return             the table.
     */
    public SchemaModel withForeignKeys(final List<ForeignKey> replacement) {

        return new SchemaModel(entityName, tableName, columns, relationships, replacement, shape);
    }

    /**
     * What a table declares beyond its columns and keys.
     *
     * <p>
     * Grouped for the reason {@code PersistenceConfig.TableShape} is: they are
     * one question — what shape does this table have besides its columns — and
     * carrying them separately put the model one component past the ceiling.
     * </p>
     *
     * @param  uniqueConstraints the unique constraints, single-column and composite alike
     * @param  indexes           the secondary indexes
     * @param  checks            the check constraints
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record Shape(List<UniqueConstraint> uniqueConstraints, List<Index> indexes, List<Check> checks) {

        /**
         * Creates a shape with defensive, order-preserving copies of its lists.
         *
         * @param uniqueConstraints the unique constraints
         * @param indexes           the secondary indexes
         * @param checks            the check constraints
         */
        public Shape {

            uniqueConstraints = Collections.unmodifiableList(new ArrayList<>(uniqueConstraints));
            indexes = Collections.unmodifiableList(new ArrayList<>(indexes));
            checks = Collections.unmodifiableList(new ArrayList<>(checks));
        }
    }

    /**
     * A {@code CHECK} constraint every row of the table must satisfy.
     *
     * @param  name       the constraint name, empty to let the database derive one
     * @param  expression the SQL boolean expression
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Check(String name, String expression) {}

    /**
     * A unique constraint over one or more of the table's columns.
     *
     * <p>
     * Held on the table rather than on a column because a composite
     * constraint belongs to no single one of them, and because the DDL
     * renders it as a table-level clause either way.
     * </p>
     *
     * @param  name    the constraint name, empty to let the database derive one
     * @param  columns the constrained column names, in significant order
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record UniqueConstraint(String name, List<String> columns) {

        /**
         * Creates a unique constraint with a defensive, order-preserving copy
         * of its column list.
         *
         * @param name    the constraint name
         * @param columns the constrained columns
         */
        public UniqueConstraint {

            columns = Collections.unmodifiableList(new ArrayList<>(columns));
        }
    }

    /**
     * A single column of an entity's table.
     *
     * @param  name       the column name
     * @param  sqlType    the rendered SQL type (e.g. {@code "uuid"},
     *                    {@code "varchar"}, {@code "bigint"})
     * @param  nullable   whether the column accepts {@code NULL}
     * @param  primaryKey whether the column is the primary key
     * @param  foreignKey whether the column is a foreign key
     * @param  addDefault the SQL literal that fills existing rows when the column is added to a table that
     *                    already exists, or an empty string for none
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Column(
        String name, String sqlType, boolean nullable, boolean primaryKey, boolean foreignKey, String addDefault) {

        /** The opening of the clause declaring that the database generates a column's values. */
        private static final String GENERATION_CLAUSE = " generated ";

        /**
         * Creates a column that adds no default for the rows of an existing table.
         *
         * @param name       the column name
         * @param sqlType    the rendered SQL type
         * @param nullable   whether the column accepts {@code NULL}
         * @param primaryKey whether the column is the primary key
         * @param foreignKey whether the column is a foreign key
         */
        public Column(
            final String name, final String sqlType, final boolean nullable, final boolean primaryKey,
            final boolean foreignKey) {

            this(name, sqlType, nullable, primaryKey, foreignKey, "");
        }

        /**
         * Returns whether adding this column to a table that holds rows can fill them: it admits
         * {@code NULL}, or declares a default.
         *
         * @return whether existing rows can be filled.
         */
        public boolean fillsExistingRows() {

            return nullable || !addDefault.isEmpty();
        }

        /**
         * Returns the type a column referencing this one takes: its type
         * without the clause generating its values, since a reference copies a
         * key's value and never generates one.
         *
         * {@snippet :
         *
         * String identity = "bigint generated by default as identity";
         *
         * SchemaModel.Column id = new SchemaModel.Column("id", identity, false, true, false);
         *
         * String referenceType = id.referenceSqlType(); // "bigint"
         * }
         *
         * @return the referencing column's type.
         */
        public String referenceSqlType() {

            final int generation = sqlType.toLowerCase(Locale.ROOT).indexOf(GENERATION_CLAUSE);

            if (generation < 0) {

                return sqlType;
            }
            return sqlType.substring(0, generation);
        }
    }

    /**
     * An outbound relationship from this entity to another.
     *
     * @param  fieldName    the owning field name
     * @param  targetEntity the related entity's simple name
     * @param  cardinality  the relationship cardinality
     * @param  optional     whether the owning side may be absent
     *                      (nullable to-one or empty collection)
     * @param  column       the foreign-key column a to-one is stored in,
     *                      or empty for a collection, which has none
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Relationship(
        String fieldName, String targetEntity, Cardinality cardinality, boolean optional, String column) {}

    /**
     * The relational cardinality of a {@link Relationship},
     * expressed in backend-neutral terms.
     */
    public enum Cardinality {

        /** Many rows of this entity reference one target row. */
        MANY_TO_ONE,

        /** Exactly one target row corresponds to one source row. */
        ONE_TO_ONE,

        /** One source row owns many target rows. */
        ONE_TO_MANY,

        /** Many source rows relate to many target rows. */
        MANY_TO_MANY
    }

    /**
     * A referential constraint one of the table's columns carries.
     *
     * <p>
     * Declared rather than implied because a bare {@code uuid} column with no
     * constraint lets a row point at nothing: deleting an album leaves every track
     * holding a dangling {@code album_id}, and deleting a track orphans its entries,
     * its play events and the bytes it stored — forever, because nothing knows they
     * are unreachable. The database is the only place that invariant can be enforced
     * for every writer, including the ones that are not this application.
     * </p>
     *
     * @param  column       the referencing column on this table
     * @param  targetTable  the referenced table
     * @param  targetColumn the referenced column, ordinarily its primary key
     * @param  onDelete     what happens to this row when the referenced one is deleted
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record ForeignKey(String column, String targetTable, String targetColumn, OnDelete onDelete) {}

    /**
     * What a referential constraint does when the row it points at is deleted.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum OnDelete {

        /**
         * Refuses the delete while a row still references it.
         *
         * <p>
         * The default, because it is the only option that cannot lose data by
         * surprise: a delete that would orphan rows fails loudly instead of taking
         * them with it or silently blanking a column.
         * </p>
         */
        RESTRICT,

        /** Deletes the referencing rows too, for a collection a parent owns outright. */
        CASCADE,

        /** Clears the referencing column, for an optional reference. */
        SET_NULL;

        /**
         * The SQL clause this action renders as.
         *
         * @return the clause, without a leading space.
         */
        public String clause() {

            return switch (this) {

                case RESTRICT -> "ON DELETE RESTRICT";
                case CASCADE -> "ON DELETE CASCADE";
                case SET_NULL -> "ON DELETE SET NULL";
            };
        }
    }

    /**
     * A secondary index over one or more of the table's columns.
     *
     * <p>
     * Every foreign-key column gets one, because a foreign key does not create an
     * index on the referencing side in PostgreSQL: without it, every lookup by that
     * column — which is what a sub-resource read and a cascade check both are — is a
     * sequential scan of the whole table.
     * </p>
     *
     * @param  name    the index name
     * @param  columns the indexed column names, in significant order
     * @param  unique  whether the index also constrains those columns to be distinct
     * @param  where   the row predicate for a partial index, empty when it covers
     *                 every row
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Index(String name, List<String> columns, boolean unique, String where) {

        /**
         * Creates an index with a defensive, order-preserving copy of its columns.
         *
         * @param name    the index name
         * @param columns the indexed columns
         * @param unique  whether the index constrains the columns to be distinct
         * @param where   the row predicate for a partial index, empty when it covers
         *                every row
         */
        public Index {

            columns = Collections.unmodifiableList(new ArrayList<>(columns));

            if (where == null) {

                where = "";
            }
        }

        /**
         * Creates an ordinary index covering every row.
         *
         * @param  name    the index name
         * @param  columns the indexed columns
         * @return         the index
         */
        public static Index of(final String name, final List<String> columns) {

            return new Index(name, columns, false, "");
        }

        /**
         * Whether the index covers only some of the table's rows.
         *
         * @return {@code true} when a predicate limits it
         */
        public boolean partial() {

            return !where.isEmpty();
        }
    }
}
