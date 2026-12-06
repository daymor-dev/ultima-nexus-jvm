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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Renders the statements that come after the tables: referential constraints and
 * indexes.
 *
 * <p>
 * Separate from {@link DdlRenderer} because they are separate statements with a
 * separate ordering requirement. A {@code CREATE TABLE} is self-contained; a
 * foreign key names another table, which the per-entity scripts may not have
 * created yet, and an index has no clause inside {@code CREATE TABLE} at all.
 * </p>
 *
 * {@snippet :
 *
 * String constraints = DdlConstraints.foreignKeysFor(models, directives::get);
 * }
 *
 * @author Malcolm Rozé
 * @see    DdlRenderer
 * @since  0.9.0
 */
public final class DdlConstraints {

    /** The {@code ALTER TABLE} opener, up to the name. */
    private static final String ALTER_TABLE = "ALTER TABLE ";

    /** Opens the named-constraint clause of an {@code ALTER TABLE}. */
    private static final String ADD_CONSTRAINT = " ADD CONSTRAINT ";

    /** Opens the referencing column list of a foreign key. */
    private static final String FOREIGN_KEY = " FOREIGN KEY (";

    /** Closes the referencing column list and opens the referenced table. */
    private static final String REFERENCES = ") REFERENCES ";

    /** The {@code CREATE INDEX} opener, up to the name. */
    private static final String CREATE_INDEX = "CREATE INDEX ";

    /** The {@code CREATE UNIQUE INDEX} opener — the keyword sits before {@code INDEX}, not after. */
    private static final String CREATE_UNIQUE_INDEX = "CREATE UNIQUE INDEX ";

    /** The clause limiting a partial index to some rows. */
    private static final String WHERE_CLAUSE = " WHERE ";

    /** Separates an index's name from the table it is on. */
    private static final String ON_TABLE = " ON ";

    /** Separates the columns inside a clause. */
    private static final String COLUMN_SEP = ", ";

    /** The statement terminator. */
    private static final String TERMINATOR = ";\n";

    private DdlConstraints() {

        // Not instantiable
    }

    /**
     * Renders every referential constraint the models declare, as
     * {@code ALTER TABLE … ADD CONSTRAINT} statements.
     *
     * <p>
     * Separate from the tables, and applied after all of them, because a
     * constraint names a table that may not exist yet. The scripts are numbered
     * per entity in no particular order, so an inline {@code FOREIGN KEY} inside
     * {@code CREATE TABLE} needs a topological ordering the numbering does not
     * provide — {@code V001__create_track} referencing an {@code album} created in
     * {@code V009} fails with "relation does not exist", which is what booting the
     * application caught.
     * </p>
     *
     * <p>
     * The constraint itself is not optional. A bare {@code uuid} column lets a row
     * point at nothing: deleting an album leaves every track holding a dangling
     * {@code album_id}, and deleting a track orphans its entries, its play events
     * and the bytes it stored — permanently, since nothing knows they are
     * unreachable. The database is the only place that invariant holds for every
     * writer, including the ones that are not this application.
     * </p>
     *
     * @param  models     every table the migration creates, in creation order.
     * @param  directives resolves an entity name to its migration directive, for
     *                    the target schema.
     * @return            the statements, or an empty string when nothing references
     *                    anything.
     */
    public static
        String foreignKeysFor(final List<SchemaModel> models, final Function<String, MigrationDirective> directives) {

        final StringBuilder sql = new StringBuilder(128);

        for (final SchemaModel model: models) {

            appendConstraintsOf(sql, model, directives.apply(model.entityName()), name -> true);
        }
        return sql.toString();
    }

    /**
     * Renders the foreign-key constraints of the given tables that a filter keeps, in table order.
     *
     * {@snippet :
     *
     * String added
     *     = DdlConstraints.foreignKeysFor(models, schema::directiveFor, name -> lock.versionOfConstraint(name) == 5);
     * }
     *
     * @param  models     the tables.
     * @param  directives each table's migration directive.
     * @param  kept       whether a constraint, by its name, is rendered.
     * @return            the {@code ALTER TABLE} statements, empty when the filter keeps none.
     */
    public static String foreignKeysFor(
        final List<SchemaModel> models, final Function<String, MigrationDirective> directives,
        final Predicate<String> kept) {

        final StringBuilder sql = new StringBuilder(128);

        for (final SchemaModel model: models) {

            appendConstraintsOf(sql, model, directives.apply(model.entityName()), kept);
        }
        return sql.toString();
    }

    /**
     * Renders one {@code CREATE INDEX} statement per index the table declares.
     *
     * <p>
     * Separate statements rather than table clauses, because SQL has no index
     * clause inside {@code CREATE TABLE}. Every foreign-key column gets one:
     * PostgreSQL creates an index on the referenced side of a constraint and not
     * on the referencing side, so without this every lookup by that column — which
     * is what a sub-resource read and a cascade check both are — is a sequential
     * scan of the whole table.
     * </p>
     *
     * @param  model     the entity's relational shape.
     * @param  directive the per-entity migration directive.
     * @return           the statements, or an empty string when none is declared.
     */
    public static String indexesFor(final SchemaModel model, final MigrationDirective directive) {

        final StringBuilder sql = new StringBuilder(64);

        for (final SchemaModel.Index index: model.indexes()) {

            // UNIQUE belongs on the index rather than on the table for one reason: only an index takes a
            // row predicate. "Unique among the shared rows, and unique per owner" is two partial unique
            // indexes and cannot be said as a UNIQUE table constraint at all.
            if (index.unique()) {

                sql.append(CREATE_UNIQUE_INDEX);
            } else {

                sql.append(CREATE_INDEX);
            }
            sql.append(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(index.name())))
                .append(ON_TABLE)
                .append(DdlRenderer.qualifiedName(model.tableName(), directive.schema()))
                .append(" (")
                .append(String.join(COLUMN_SEP, quoted(index.columns())))
                .append(')');

            // The predicate is the consumer's own SQL, emitted verbatim: the framework cannot know which
            // expressions the target database accepts, and rewriting one would be a worse guess than
            // passing it through.
            if (index.partial()) {

                sql.append(WHERE_CLAUSE).append(index.where());
            }
            sql.append(TERMINATOR);
        }
        return sql.toString();
    }

    /**
     * The definition of an index as the migration lock records it: whether it is unique, its name, its columns
     * and, for a partial index, its predicate.
     *
     * @param  index the index.
     * @return       the definition, e.g. {@code INDEX idx_track_album_id (album_id)}.
     */
    static String indexDefinition(final SchemaModel.Index index) {

        final StringBuilder definition = new StringBuilder(64);

        if (index.unique()) {

            definition.append("UNIQUE ");
        }
        definition.append("INDEX ")
            .append(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(index.name())))
            .append(" (")
            .append(String.join(COLUMN_SEP, quoted(index.columns())))
            .append(')');

        if (index.partial()) {

            definition.append(WHERE_CLAUSE).append(index.where());
        }
        return definition.toString();
    }

    /**
     * Each foreign-key constraint the given table carries, as the migration lock records it: the constraint's name
     * followed by what it enforces, keyed by the name, in declaration order.
     *
     * {@snippet :
     *
     * Map<String, String> keys = DdlConstraints.constraintDefinitions(model);
     * // fk_track_album_id -> fk_track_album_id FOREIGN KEY (album_id) REFERENCES album (id) ON DELETE CASCADE
     * }
     *
     * @param  model the table.
     * @return       the definitions by constraint name.
     */
    public static Map<String, String> constraintDefinitions(final SchemaModel model) {

        final Map<String, String> definitions = new LinkedHashMap<>();

        for (final SchemaModel.ForeignKey key: model.foreignKeys()) {

            final String name = SqlIdentifiers.quoteForDdl(constraintName(model, key));
            definitions.put(constraintName(model, key),
                name
                    + FOREIGN_KEY
                    + SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(key.column()))
                    + REFERENCES
                    + SqlIdentifiers.quoteForDdl(key.targetTable())
                    + " ("
                    + SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(key.targetColumn()))
                    + ") "
                    + key.onDelete().clause());
        }
        return Collections.unmodifiableMap(definitions);
    }

    private static String constraintName(final SchemaModel model, final SchemaModel.ForeignKey key) {

        return "fk_" + model.tableName() + '_' + SqlIdentifiers.toSnakeCase(key.column());
    }

    private static void appendConstraintsOf(
        final StringBuilder sql, final SchemaModel model, final MigrationDirective directive,
        final Predicate<String> kept) {

        for (final SchemaModel.ForeignKey key: model.foreignKeys()) {

            if (!kept.test(constraintName(model, key))) {

                continue;
            }

            final String column = SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(key.column()));
            sql.append(ALTER_TABLE)
                .append(DdlRenderer.qualifiedName(model.tableName(), directive.schema()))
                .append(ADD_CONSTRAINT)
                .append(SqlIdentifiers.quoteForDdl(constraintName(model, key)))
                .append(FOREIGN_KEY)
                .append(column)
                .append(REFERENCES)
                .append(DdlRenderer.qualifiedName(key.targetTable(), directive.schema()))
                .append(" (")
                .append(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(key.targetColumn())))
                .append(") ")
                .append(key.onDelete().clause())
                .append(TERMINATOR);
        }
    }

    private static List<String> quoted(final List<String> columns) {

        final List<String> rendered = new ArrayList<>(columns.size());

        for (final String column: columns) {

            rendered.add(SqlIdentifiers.quoteForDdl(SqlIdentifiers.toSnakeCase(column)));
        }
        return rendered;
    }
}
