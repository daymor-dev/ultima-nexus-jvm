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
 * Renders a {@link SchemaModel} into a portable {@code CREATE TABLE}
 * statement, applying any per-entity {@link MigrationDirective}
 * (target schema and extra table options).
 *
 * <p>
 * The renderer is backend-neutral: it consumes only the
 * vendor-agnostic {@link SchemaModel} (whose column SQL types were
 * already mapped by {@code SqlTypeMapper}) and produces plain SQL text,
 * touching no Flyway, Liquibase, or jOOQ type. The dialect is fixed to
 * the framework's primary target; a future backend can parameterise it
 * without changing callers.
 * </p>
 *
 * {@snippet :
 *
 * DdlRenderer renderer = new DdlRenderer();
 *
 * String ddl = renderer.render(schemaModel, MigrationDirective.defaults());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DdlRenderer {

    /** The two-space column indentation inside the table body. */
    private static final String INDENT = "  ";

    /** A bare line break, separating whole statements. */
    private static final String NEWLINE = "\n";

    /** The line separator between column clauses. */
    private static final String LINE_SEP = ",\n";

    /** The {@code CREATE TABLE} opener, up to the name. */
    private static final String CREATE_TABLE = "CREATE TABLE ";

    /**
     * The marker opening a region the jOOQ code generator's SQL parser
     * skips. A stored generated column is valid PostgreSQL that the
     * parser does not accept, and the generated column is derived data no
     * adapter reads or writes, so hiding it from code generation costs
     * nothing while letting the same script create it.
     */
    private static final String IGNORE_START = "-- [jooq ignore start]";

    /** The marker closing a region the jOOQ SQL parser skips. */
    private static final String IGNORE_STOP = "-- [jooq ignore stop]";

    /** The opening of the column list. */
    private static final String OPEN_BODY = " (\n";

    /** Adds a column to an existing table. */
    private static final String ADD_COLUMN = " ADD COLUMN ";

    /** Adds a constraint to an existing table. */
    private static final String ADD = " ADD ";

    /** Closes the {@code CREATE TABLE} body, the last clause having closed itself. */
    private static final String CLOSE_TABLE = "\n)";

    /** The statement terminator. */
    private static final String TERMINATOR = ";\n";

    /** The {@code ALTER TABLE} opener, up to the name. */
    private static final String ALTER_TABLE = "ALTER TABLE ";

    /** The {@code CREATE SEQUENCE} opener, up to the name. */
    private static final String CREATE_SEQUENCE = "CREATE SEQUENCE ";

    /**
     * The first value a sequence hands out, matching the initial value a
     * sequence-backed identifier generator assumes by default.
     */
    private static final String SEQUENCE_START = " START WITH 1 INCREMENT BY ";

    /**
     * Renders the table for the given model and directive, appending
     * the framework-injected special columns after the declared ones.
     *
     * @param  model          the entity's relational shape
     * @param  directive      the per-entity migration directive (schema
     *                        and extra table options)
     * @param  specialColumns the framework-injected columns (auditing,
     *                        version, soft-delete) to append
     * @return                the {@code CREATE TABLE} statement,
     *                        terminated by a semicolon and newline
     */
    public String render(
        final SchemaModel model, final MigrationDirective directive, final List<SpecialColumn> specialColumns) {

        final StringBuilder sql = new StringBuilder(128);
        sql.append(CREATE_TABLE)
            .append(qualifiedName(model.tableName(), directive.schema()))
            .append(OPEN_BODY)
            .append(String.join(LINE_SEP, columnClauses(model, specialColumns)));
        appendPrimaryKey(sql, model);
        appendUniqueConstraints(sql, model);
        appendChecks(sql, model);
        sql.append(CLOSE_TABLE);
        appendTableOptions(sql, directive.tableOptions());
        sql.append(TERMINATOR).append(DdlConstraints.indexesFor(model, directive));
        appendComputedColumns(sql, model, directive, specialColumns);
        return sql.toString();
    }

    /**
     * Renders the script dropping the columns an entity retired: for each column a guard that fails the migration,
     * naming the column, while any row does not satisfy the condition declared for it, then the drop.
     *
     * {@snippet :
     *
     * ColumnRetirementSpec shared = new ColumnRetirementSpec("shared", "shared = false");
     *
     * String sql = renderer.renderRetirement("playlist", directive, List.of(shared));
     * }
     *
     * @param  tableName the table.
     * @param  directive the per-entity migration directive.
     * @param  columns   the columns to drop, each with its condition.
     * @return           the statements, each terminated by a semicolon and newline.
     */
    public String renderRetirement(
        final String tableName, final MigrationDirective directive, final List<ColumnRetirementSpec> columns) {

        final StringBuilder sql = new StringBuilder(256);
        final String table = qualifiedName(tableName, directive.schema());

        for (final ColumnRetirementSpec spec: columns) {

            final String message = "Column "
                + tableName
                + '.'
                + spec.name()
                + " still holds data its retirement declares migrated away (unused when: "
                + spec.unusedWhen()
                + "). Migrate it before this version.";
            sql.append("DO $retire$\nBEGIN\n    IF EXISTS (SELECT 1 FROM ")
                .append(table)
                .append(" WHERE (")
                .append(spec.unusedWhen())
                .append(") IS NOT TRUE) THEN\n        RAISE EXCEPTION USING MESSAGE = '")
                .append(message.replace("'", "''"))
                .append("';\n    END IF;\nEND\n$retire$;\n")
                .append(ALTER_TABLE)
                .append(table)
                .append(" DROP COLUMN IF EXISTS ")
                .append(SqlIdentifiers.quoteForDdl(spec.name()))
                .append(TERMINATOR);
        }
        return sql.toString();
    }

    /**
     * Renders what a table gains after it was created: the sequences, columns,
     * unique constraints, checks and indexes the given model holds, as
     * statements applied to the existing table.
     *
     * <p>
     * A column is added by {@code ALTER TABLE … ADD COLUMN}, a constraint by
     * {@code ALTER TABLE … ADD}, an index by {@code CREATE INDEX}, and a column
     * the database computes inside the jOOQ parser's skip markers, exactly as
     * the table's creation adds one.
     * </p>
     *
     * {@snippet :
     *
     * String ddl = renderer.renderAlteration(addedColumnsOnly, MigrationDirective.defaults(), List.of());
     * }
     *
     * @param  additions the table holding only what is added.
     * @param  directive the per-entity migration directive.
     * @param  sequences the sequences to create first.
     * @return           the statements, each terminated by a semicolon and
     *                   newline.
     */
    public String renderAlteration(
        final SchemaModel additions, final MigrationDirective directive,
        final List<RelationalMapping.Sequence> sequences) {

        final StringBuilder sql = new StringBuilder(128);
        sql.append(renderSequences(sequences, directive));
        final String table = qualifiedName(additions.tableName(), directive.schema());

        for (final SchemaModel.Column column: additions.columns()) {

            if (!DdlDefinitions.isComputed(column.sqlType())) {

                sql.append(ALTER_TABLE)
                    .append(table)
                    .append(ADD_COLUMN)
                    .append(DdlDefinitions.alterationDefinition(column))
                    .append(TERMINATOR);
            }
        }

        for (final SchemaModel.UniqueConstraint constraint: additions.uniqueConstraints()) {

            sql.append(ALTER_TABLE)
                .append(table)
                .append(ADD)
                .append(DdlDefinitions.uniqueDefinition(constraint))
                .append(TERMINATOR);
        }

        for (final SchemaModel.Check check: additions.checks()) {

            sql.append(ALTER_TABLE)
                .append(table)
                .append(ADD)
                .append(DdlDefinitions.checkDefinition(check))
                .append(TERMINATOR);
        }
        sql.append(DdlConstraints.indexesFor(additions, directive));
        appendComputedColumns(sql, additions, directive, List.of());
        return sql.toString();
    }

    /**
     * Renders the sequences an entity's identifiers are drawn from, in the
     * directive's schema so they live beside the table that uses them.
     *
     * {@snippet :
     *
     * String ddl = renderer.renderSequences(List.of(new RelationalMapping.Sequence("payment_seq", 50)),
     *     MigrationDirective.defaults());
     * }
     *
     * @param  sequences the sequences to create.
     * @param  directive the owning entity's migration directive.
     * @return           one {@code CREATE SEQUENCE} statement per sequence,
     *                   each terminated by a semicolon and newline, or an
     *                   empty string when there is none.
     */
    public
        String renderSequences(final List<RelationalMapping.Sequence> sequences, final MigrationDirective directive) {

        final StringBuilder sql = new StringBuilder(64);

        for (final RelationalMapping.Sequence sequence: sequences) {

            sql.append(CREATE_SEQUENCE)
                .append(qualifiedName(sequence.name(), directive.schema()))
                .append(SEQUENCE_START)
                .append(sequence.increment())
                .append(TERMINATOR);
        }
        return sql.toString();
    }

    /**
     * Appends a table-level {@code UNIQUE} clause per declared constraint.
     *
     * <p>
     * Rendered here rather than as a column modifier so that a composite
     * constraint — which belongs to no single column — uses the same path as a
     * single-column one, and so a caller-supplied name survives into the schema
     * where a failing insert can name it.
     * </p>
     *
     * @param sql   the script under construction.
     * @param model the entity's relational shape.
     */
    private static void appendUniqueConstraints(final StringBuilder sql, final SchemaModel model) {

        for (final SchemaModel.UniqueConstraint constraint: model.uniqueConstraints()) {

            if (!constraint.columns().isEmpty()) {

                sql.append(LINE_SEP).append(INDENT).append(DdlDefinitions.uniqueDefinition(constraint));
            }
        }
    }

    /**
     * Appends a table-level {@code CHECK} clause per declared check.
     *
     * <p>
     * A field-level check renders here too: its expression already names the
     * column, and a table constraint enforces exactly what the column one would.
     * </p>
     *
     * @param sql   the script under construction.
     * @param model the entity's relational shape.
     */
    private static void appendChecks(final StringBuilder sql, final SchemaModel model) {

        for (final SchemaModel.Check check: model.checks()) {

            sql.append(LINE_SEP).append(INDENT).append(DdlDefinitions.checkDefinition(check));
        }
    }

    /**
     * Appends one {@code ALTER TABLE} per computed column, restating it
     * with its generating expression.
     *
     * <p>
     * A stored generated column is valid PostgreSQL that the jOOQ code
     * generator's SQL parser does not accept — neither the generating
     * expression nor, for full-text search, the {@code tsvector} type
     * itself. The column is therefore left out of the {@code CREATE
     * TABLE} and added here instead, inside the parser's own skip
     * markers: PostgreSQL runs both statements and ends up with the
     * complete table, while code generation sees only what it can parse.
     * Nothing is lost, because the column holds derived data no adapter
     * writes and no generated field needs to name.
     * </p>
     *
     * @param sql            the script under construction.
     * @param model          the entity's relational shape.
     * @param directive      the per-entity migration directive.
     * @param specialColumns the framework-injected columns.
     */
    private static void appendComputedColumns(
        final StringBuilder sql, final SchemaModel model, final MigrationDirective directive,
        final List<SpecialColumn> specialColumns) {

        for (final SchemaModel.Column column: model.columns()) {

            appendComputedColumn(sql, model.tableName(), directive, column.name(), column.sqlType());
        }

        for (final SpecialColumn column: specialColumns) {

            appendComputedColumn(sql, model.tableName(), directive, column.name(), column.sqlType());
        }
    }

    private static void appendComputedColumn(
        final StringBuilder sql, final String tableName, final MigrationDirective directive, final String name,
        final String sqlType) {

        if (!DdlDefinitions.isComputed(sqlType)) {

            return;
        }
        sql.append(IGNORE_START)
            .append(NEWLINE)
            .append(ALTER_TABLE)
            .append(qualifiedName(tableName, directive.schema()))
            .append(ADD_COLUMN)
            .append(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(name)))
            .append(' ')
            .append(sqlType)
            .append(TERMINATOR)
            .append(IGNORE_STOP)
            .append(NEWLINE);
    }

    /**
     * The table's or sequence's name, qualified by the directive's schema
     * when it names one.
     *
     * @param  tableName the table or sequence.
     * @param  schema    the schema, or blank for the default one.
     * @return           the qualified, quoted name.
     */
    static String qualifiedName(final String tableName, final String schema) {

        final String quotedTable = SqlIdentifiers.quoteForDdl(tableName);

        if (schema.isBlank()) {

            return quotedTable;
        }
        return schema + '.' + quotedTable;
    }

    private static List<String> columnClauses(final SchemaModel model, final List<SpecialColumn> specialColumns) {

        final List<String> clauses = new ArrayList<>(model.columns().size() + specialColumns.size());

        for (final SchemaModel.Column column: model.columns()) {

            if (!DdlDefinitions.isComputed(column.sqlType())) {

                clauses.add(columnClause(column));
            }
        }

        for (final SpecialColumn column: specialColumns) {

            if (!DdlDefinitions.isComputed(column.sqlType())) {

                clauses.add(specialColumnClause(column));
            }
        }
        return clauses;
    }

    private static String specialColumnClause(final SpecialColumn column) {

        return INDENT + DdlDefinitions.tableColumnDefinition(column.name(), column.sqlType(), column.nullable());
    }

    private static String columnClause(final SchemaModel.Column column) {

        return INDENT + DdlDefinitions.tableColumnDefinition(column.name(), column.sqlType(), column.nullable());
    }

    /**
     * Appends the primary-key clause over every key column.
     *
     * <p>
     * A table with no key column gets no clause: a collection table holding a
     * bag of values may repeat a row, which is exactly what its provider
     * allows, and inventing an {@code id} key would name a column the table
     * does not have.
     * </p>
     *
     * @param sql   the script under construction.
     * @param model the table's relational shape.
     */
    private static void appendPrimaryKey(final StringBuilder sql, final SchemaModel model) {

        final String primaryKey = DdlDefinitions.primaryKeyDefinition(model.columns());

        if (!primaryKey.isEmpty()) {

            sql.append(LINE_SEP).append(INDENT).append(primaryKey);
        }
    }

    private static void appendTableOptions(final StringBuilder sql, final List<String> tableOptions) {

        for (final String option: tableOptions) {

            if (!option.isBlank()) {

                sql.append(' ').append(option.trim());
            }
        }
    }
}
