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

import java.util.List;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Renders a single entity's table into a Flyway versioned-SQL migration
 * — a filename of the form {@code V{version}__create_{table}.sql} and
 * the raw {@code CREATE TABLE} body, preceded by the sequences the
 * entity's identifiers are drawn from.
 *
 * <p>
 * Flyway's contract is "one versioned script", so each entity becomes
 * its own script; the body is the shared {@link DdlRenderer} output
 * with no provider-specific wrapping. The emitter is backend-neutral
 * and produces only plain strings.
 * </p>
 *
 * {@snippet :
 *
 * FlywaySqlEmitter emitter = new FlywaySqlEmitter();
 *
 * String fileName = emitter.fileName("001", model);
 *
 * String body = emitter.body(model, MigrationDirective.defaults(), List.of(), List.of());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FlywaySqlEmitter {

    /** The Flyway versioned-migration filename prefix. */
    private static final String VERSION_PREFIX = "V";

    /** The Flyway version-to-description separator. */
    private static final String DESCRIPTION_SEP = "__";

    /** The create-table description verb. */
    private static final String CREATE_DESCRIPTION = "create_";

    /** The SQL-script file extension. */
    private static final String SQL_EXTENSION = ".sql";

    /** Renders the table body shared with the Liquibase emitter. */
    private final DdlRenderer ddlRenderer = new DdlRenderer();

    /**
     * Returns the Flyway script filename for the given version and
     * entity, e.g. {@code V001__create_company.sql}.
     *
     * @param  version the resolved version prefix (already padded)
     * @param  model   the entity's relational shape
     * @return         the versioned-script filename
     */
    public String fileName(final String version, final SchemaModel model) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + CREATE_DESCRIPTION + model.tableName() + SQL_EXTENSION;
    }

    /**
     * Returns the script body for the given entity and directive.
     *
     * @param  model          the entity's relational shape
     * @param  directive      the per-entity migration directive
     * @param  specialColumns the framework-injected columns to append
     * @param  sequences      the sequences to create before the table
     * @return                the {@code CREATE SEQUENCE} statements
     *                        followed by the raw {@code CREATE TABLE} body
     */
    public String body(
        final SchemaModel model, final MigrationDirective directive, final List<SpecialColumn> specialColumns,
        final List<RelationalMapping.Sequence> sequences) {

        return ddlRenderer.renderSequences(sequences, directive) + ddlRenderer.render(model, directive, specialColumns);
    }

    /**
     * Returns the filename of a script adding to an existing table, e.g.
     * {@code V007__alter_company.sql}.
     *
     * {@snippet :
     *
     * String name = emitter.alterationFileName("007", "company");
     * }
     *
     * @param  version the resolved version prefix (already padded)
     * @param  table   the table the script adds to
     * @return         the versioned-script filename
     */
    public String alterationFileName(final String version, final String table) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + MigrationLock.ALTER_PREFIX + table + SQL_EXTENSION;
    }

    /**
     * Returns the body of a script adding columns, constraints and indexes to
     * an existing table.
     *
     * {@snippet :
     *
     * String body = emitter.alterationBody(additions, additionSequences, MigrationDirective.defaults());
     * }
     *
     * @param  additions the table holding only what the script adds
     * @param  sequences the sequences the script creates first
     * @param  directive the per-entity migration directive
     * @return           the statements
     */
    public String alterationBody(
        final SchemaModel additions, final List<RelationalMapping.Sequence> sequences,
        final MigrationDirective directive) {

        return ddlRenderer.renderAlteration(additions, directive, sequences);
    }

    /**
     * Returns the filename of the script dropping a retired table, e.g.
     * {@code V012__drop_track_embedding.sql}.
     *
     * {@snippet :
     *
     * String name = emitter.dropFileName("012", "track_embedding");
     * }
     *
     * @param  version the version the lock gave the drop (already padded)
     * @param  table   the retired table
     * @return         the versioned-script filename
     */
    public String dropFileName(final String version, final String table) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + MigrationLock.DROP_PREFIX + table + SQL_EXTENSION;
    }

    /**
     * Returns the body of the script dropping a retired table.
     *
     * {@snippet :
     *
     * String body = emitter.dropBody("DROP TABLE IF EXISTS track_embedding CASCADE");
     * }
     *
     * @param  statement the statement the lock records, without its terminator
     * @return           the statement, terminated
     */
    public String dropBody(final String statement) {

        return statement + ";\n";
    }

    /**
     * Returns the filename of the script dropping the columns an entity retired, e.g.
     * {@code V027__retire_playlist.sql}.
     *
     * {@snippet :
     *
     * String name = emitter.retirementFileName("027", "playlist");
     * }
     *
     * @param  version the version the lock gave the retirement (already padded)
     * @param  table   the table the columns are dropped from
     * @return         the versioned-script filename
     */
    public String retirementFileName(final String version, final String table) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + MigrationLock.RETIRE_PREFIX + table + SQL_EXTENSION;
    }

    /**
     * Returns the body of the script dropping the columns an entity retired, each guarded by its condition.
     *
     * {@snippet :
     *
     * String body = emitter.retirementBody("playlist", directive, columns);
     * }
     *
     * @param  table     the table the columns are dropped from
     * @param  directive the per-entity migration directive
     * @param  columns   the columns, each with the condition proving its data was migrated
     * @return           the statements
     */
    public String retirementBody(
        final String table, final MigrationDirective directive, final List<ColumnRetirementSpec> columns) {

        return ddlRenderer.renderRetirement(table, directive, columns);
    }

    /**
     * Returns the filename of a script the framework owns, e.g. {@code V012__create_background_job.sql}.
     *
     * {@snippet :
     *
     * String name = emitter.frameworkFileName("012", script);
     * }
     *
     * @param  version the version the script was given (already padded)
     * @param  script  the framework script
     * @return         the versioned-script filename
     */
    String frameworkFileName(final String version, final FrameworkScript script) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + script.name() + SQL_EXTENSION;
    }

    /**
     * Returns the filename of the script adding every referential constraint.
     *
     * @param  version the resolved version prefix (already padded)
     * @return         the versioned-script filename
     */
    public String constraintsFileName(final String version) {

        return VERSION_PREFIX + version + DESCRIPTION_SEP + "add_foreign_keys" + SQL_EXTENSION;
    }

    /**
     * Returns the body of the script adding every referential constraint, or an
     * empty string when nothing references anything.
     *
     * <p>
     * One script, applied after every table, because a constraint names a table the
     * per-entity scripts may not have created yet.
     * </p>
     *
     * @param  models     every table the migration creates.
     * @param  directives resolves an entity name to its migration directive.
     * @return            the {@code ALTER TABLE} statements, or an empty string.
     */
    public
        String constraintsBody(final List<SchemaModel> models, final Function<String, MigrationDirective> directives) {

        return DdlConstraints.foreignKeysFor(models, directives);
    }
}
