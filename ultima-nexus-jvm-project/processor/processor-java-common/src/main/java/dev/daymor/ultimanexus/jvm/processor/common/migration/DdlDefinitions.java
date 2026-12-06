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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * The definition of each element of a table — a column, the primary key, a unique or check constraint, a
 * sequence — as the generated SQL states it.
 *
 * <p>
 * One definition serves two readers: the {@code CREATE TABLE} and {@code ALTER TABLE} statements the migration
 * renders, and the migration lock, which records each created element by its definition so a later build can tell
 * an element kept from one changed. Defining it once keeps the two from drifting apart.
 * </p>
 *
 * {@snippet :
 *
 * String column = DdlDefinitions.columnDefinition(new SchemaModel.Column("title", "varchar", false, false, false));
 * // title varchar not null
 * }
 *
 * @author Malcolm Rozé
 * @see    DdlRenderer
 * @since  0.9.0
 */
final class DdlDefinitions {

    /** The {@code NOT NULL} clause appended to non-nullable columns. */
    private static final String NOT_NULL = " not null";

    /** The DDL fragment marking a column as computed by the database. */
    private static final String COMPUTED_MARKER = "GENERATED ALWAYS AS";

    /** The named-constraint clause prefix. */
    private static final String CONSTRAINT = "CONSTRAINT ";

    /** Separates the columns inside a constraint clause. */
    private static final String COLUMN_SEP = ", ";

    private DdlDefinitions() {

        // Not instantiable
    }

    /**
     * The definition of a column as the table states it: its name and type,
     * then {@code not null} when it is required, or — for a column the database
     * computes — its name and generating type clause.
     *
     * @param  column the column.
     * @return        the definition, without indentation.
     */
    static String columnDefinition(final SchemaModel.Column column) {

        if (isComputed(column.sqlType())) {

            return SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(column.name())) + ' ' + column.sqlType();
        }
        return tableColumnDefinition(column.name(), column.sqlType(), column.nullable());
    }

    /**
     * The definition of a column as {@code ALTER TABLE ... ADD COLUMN} states it: the table's definition, with the
     * column's default between its type and {@code not null} so the rows the table already holds are filled.
     *
     * @param  column the column.
     * @return        the definition, without indentation.
     */
    static String alterationDefinition(final SchemaModel.Column column) {

        final String definition = columnDefinition(column);

        if (column.nullable() || column.addDefault().isEmpty() || isComputed(column.sqlType())) {

            return definition;
        }
        return definition.substring(0, definition.length() - NOT_NULL.length())
            + " default "
            + column.addDefault()
            + NOT_NULL;
    }

    /**
     * The definition of a table-level unique constraint, named when it carries a name.
     *
     * @param  constraint the constraint, holding at least one column.
     * @return            the definition, without indentation.
     */
    static String uniqueDefinition(final SchemaModel.UniqueConstraint constraint) {

        if (constraint.name().isEmpty()) {

            return "UNIQUE (" + constraintColumns(constraint) + ')';
        }
        return CONSTRAINT
            + SqlIdentifiers.quoteForDdl(constraint.name())
            + " UNIQUE ("
            + constraintColumns(constraint)
            + ')';
    }

    /**
     * The definition of a table-level check constraint, named when it carries a name.
     *
     * @param  check the check.
     * @return       the definition, without indentation.
     */
    static String checkDefinition(final SchemaModel.Check check) {

        if (check.name().isEmpty()) {

            return "CHECK (" + check.expression() + ')';
        }
        return CONSTRAINT + SqlIdentifiers.quoteForDdl(check.name()) + " CHECK (" + check.expression() + ')';
    }

    /**
     * The definition of the primary key over the given columns' key columns.
     *
     * @param  columns the table's columns.
     * @return         the definition, or an empty string when no column is a key column.
     */
    static String primaryKeyDefinition(final List<SchemaModel.Column> columns) {

        final List<String> keyColumns = new ArrayList<>(1);

        for (final SchemaModel.Column column: columns) {

            if (column.primaryKey()) {

                keyColumns.add(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(column.name())));
            }
        }

        if (keyColumns.isEmpty()) {

            return "";
        }
        return "PRIMARY KEY (" + String.join(COLUMN_SEP, keyColumns) + ')';
    }

    /**
     * The definition of a sequence: its name and the increment it advances by.
     *
     * @param  sequence the sequence.
     * @return          the definition.
     */
    static String sequenceDefinition(final RelationalMapping.Sequence sequence) {

        return "SEQUENCE " + SqlIdentifiers.quoteForDdl(sequence.name()) + " INCREMENT BY " + sequence.increment();
    }

    /**
     * The definition of a column given by its parts, as it stands inside {@code CREATE TABLE}: a computed column's
     * plain type, without its generating expression.
     *
     * @param  name     the column's field name.
     * @param  sqlType  the column's type clause.
     * @param  nullable whether the column admits {@code null}.
     * @return          the definition, without indentation.
     */
    static String tableColumnDefinition(final String name, final String sqlType, final boolean nullable) {

        final StringBuilder definition = new StringBuilder(32);
        definition.append(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(name)))
            .append(' ')
            .append(baseType(sqlType));

        if (!nullable && !isComputed(sqlType)) {

            definition.append(NOT_NULL);
        }
        return definition.toString();
    }

    /**
     * Renders a constraint's columns as a quoted, comma-separated list.
     *
     * @param  constraint the constraint whose columns to render.
     * @return            the rendered column list.
     */
    private static String constraintColumns(final SchemaModel.UniqueConstraint constraint) {

        final List<String> quoted = new ArrayList<>(constraint.columns().size());

        for (final String column: constraint.columns()) {

            quoted.add(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(column)));
        }

        return String.join(COLUMN_SEP, quoted);
    }

    /**
     * Returns the column's plain SQL type, dropping any generating
     * expression.
     *
     * @param  sqlType the column's SQL type clause.
     * @return         the bare type.
     */
    private static String baseType(final String sqlType) {

        final int marker = sqlType.indexOf(COMPUTED_MARKER);

        if (marker < 0) {

            return sqlType;
        }
        return sqlType.substring(0, marker).trim();
    }

    /**
     * Returns whether the column is computed by the database rather than
     * written by the application.
     *
     * @param  sqlType the column's SQL type clause.
     * @return         whether the column is a generated column.
     */
    static boolean isComputed(final String sqlType) {

        return sqlType.contains(COMPUTED_MARKER);
    }
}
