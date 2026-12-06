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

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Renders the registered entities into a single Liquibase
 * formatted-SQL changelog — one {@code --changeset} per table whose
 * body is the shared {@link DdlRenderer} output, preceded by one per
 * sequence the table's identifiers are drawn from.
 *
 * <p>
 * The formatted-SQL changelog keeps the DDL byte-identical to the
 * Flyway scripts (same {@link DdlRenderer}) while adding Liquibase's
 * changeset envelope, so a project can switch providers without the
 * generated schema changing. The emitter is backend-neutral and
 * produces only plain strings — no Liquibase type is referenced.
 * </p>
 *
 * <p>
 * Every referential constraint goes into one last changeset, after every
 * table exists, for the reason the Flyway scripts put them in a script of
 * their own: the tables are created in no particular order, so a
 * constraint inside a table's changeset could name a table not yet
 * created.
 * </p>
 *
 * <p>
 * Under a {@link MigrationLock} the changelog is assembled from changesets
 * the lock orders: each table's creation keeps its identifier and its
 * recorded content, and each later addition and each batch of constraints is
 * a changeset of its own, identified by the version the lock gave it, so an
 * applied changeset never changes its checksum.
 * </p>
 *
 * {@snippet :
 *
 * LiquibaseChangelogEmitter emitter = new LiquibaseChangelogEmitter();
 *
 * String changelog = emitter.changelog(List.of(model), lookup);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class LiquibaseChangelogEmitter {

    /** The changelog filename a Liquibase master changelog uses. */
    public static final String CHANGELOG_FILE_NAME = "db.changelog-master.sql";

    /** The formatted-SQL changelog header line. */
    private static final String HEADER = "--liquibase formatted sql\n\n";

    /** The changeset attribute keeping a procedural block one statement. */
    private static final String SPLIT_OFF = "splitStatements:false";

    /** The changeset directive prefix; author is the framework. */
    private static final String CHANGESET_PREFIX = "--changeset ultima-nexus:";

    /** The identifier prefix of a changeset creating a sequence. */
    private static final String SEQUENCE_CHANGESET_PREFIX = "create_sequence_";

    /** The identifier of the changeset adding every referential constraint. */
    private static final String CONSTRAINTS_CHANGESET = "add_foreign_keys";

    /** Renders the table body shared with the Flyway emitter. */
    private final DdlRenderer ddlRenderer = new DdlRenderer();

    /**
     * Renders the full master changelog for the registered entities.
     *
     * @param  models     the entities' relational shapes, in stable
     *                    order
     * @param  directives resolves an entity simple name to its
     *                    migration directive and special columns
     * @return            the formatted-SQL changelog text
     */
    public String changelog(final List<SchemaModel> models, final EntityLookup directives) {

        return changelog(models, directives, List.of());
    }

    /**
     * Renders the full master changelog for the registered entities, followed by the changesets of the scripts the
     * framework owns.
     *
     * @param  models     the entities' relational shapes, in stable order
     * @param  directives resolves an entity simple name to its migration directive and special columns
     * @param  framework  the scripts the framework owns, in the order they apply
     * @return            the formatted-SQL changelog text
     */
    String changelog(
        final List<SchemaModel> models, final EntityLookup directives, final List<FrameworkScript> framework) {

        final StringBuilder changelog = new StringBuilder(256);
        changelog.append(HEADER);

        for (final SchemaModel model: models) {

            appendChangeset(changelog, model, directives);
        }
        final String constraints = DdlConstraints.foreignKeysFor(models, directives::directiveFor);

        if (!constraints.isEmpty()) {

            changelog.append(CHANGESET_PREFIX).append(CONSTRAINTS_CHANGESET).append('\n').append(constraints);
        }

        for (final FrameworkScript script: framework) {

            final Changeset changeset = frameworkChangeset(script);
            changelog.append(CHANGESET_PREFIX).append(changeset.id());

            if (!changeset.attributes().isEmpty()) {

                changelog.append(' ').append(changeset.attributes());
            }
            changelog.append('\n').append(changeset.body()).append('\n');
        }
        return changelog.toString();
    }

    /**
     * Renders a changelog from changesets already resolved and ordered — the
     * changelog a migration lock drives, where every table's creation keeps
     * its recorded content and each later addition is a changeset of its own.
     *
     * {@snippet :
     *
     * String changelog = emitter.changelog(List.of(new LiquibaseChangelogEmitter.Changeset("track", body)));
     * }
     *
     * @param  changesets the changesets, in the order they apply
     * @return            the formatted-SQL changelog text
     */
    public String changelog(final List<Changeset> changesets) {

        final StringBuilder changelog = new StringBuilder(256);
        changelog.append(HEADER);

        for (final Changeset changeset: changesets) {

            changelog.append(CHANGESET_PREFIX).append(changeset.id());

            if (!changeset.attributes().isEmpty()) {

                changelog.append(' ').append(changeset.attributes());
            }
            changelog.append('\n').append(changeset.body()).append('\n');
        }
        return changelog.toString();
    }

    /**
     * The changeset of a script the framework owns; a procedural block is not split at its semicolons.
     *
     * @param  script the framework script
     * @return        the changeset, identified by the script's name
     */
    Changeset frameworkChangeset(final FrameworkScript script) {

        if (script.block()) {

            return new Changeset(MigrationLock.FRAMEWORK_PREFIX + script.name(), script.sql(), SPLIT_OFF);
        }
        return new Changeset(MigrationLock.FRAMEWORK_PREFIX + script.name(), script.sql());
    }

    /**
     * The changesets creating a table: one per sequence its identifiers are
     * drawn from, then the table's own, identified as in an unlocked changelog.
     *
     * {@snippet :
     *
     * List<LiquibaseChangelogEmitter.Changeset> created
     *     = emitter.creationChangesets(model, MigrationDirective.defaults(), List.of());
     * }
     *
     * @param  model     the table, its columns including the framework-injected ones
     * @param  directive the per-entity migration directive
     * @param  sequences the sequences created before the table
     * @return           the changesets, in the order they apply
     */
    public List<Changeset> creationChangesets(
        final SchemaModel model, final MigrationDirective directive, final List<RelationalMapping.Sequence> sequences) {

        final List<Changeset> changesets = new ArrayList<>(sequences.size() + 1);

        for (final RelationalMapping.Sequence sequence: sequences) {

            changesets.add(new Changeset(SEQUENCE_CHANGESET_PREFIX + sequence.name(),
                ddlRenderer.renderSequences(List.of(sequence), directive)));
        }
        changesets.add(new Changeset(model.tableName(), ddlRenderer.render(model, directive, List.of())));
        return List.copyOf(changesets);
    }

    /**
     * The changeset adding columns, constraints and indexes to an existing
     * table, identified by the table and the version the lock gave it.
     *
     * {@snippet :
     *
     * LiquibaseChangelogEmitter.Changeset added
     *     = emitter.alterationChangeset("007", additions, MigrationDirective.defaults(), List.of());
     * }
     *
     * @param  version   the version the lock gave the addition (already padded)
     * @param  additions the table holding only what is added
     * @param  directive the per-entity migration directive
     * @param  sequences the sequences created first
     * @return           the changeset
     */
    public Changeset alterationChangeset(
        final String version, final SchemaModel additions, final MigrationDirective directive,
        final List<RelationalMapping.Sequence> sequences) {

        return new Changeset(MigrationLock.ALTER_PREFIX + additions.tableName() + '_' + version,
            ddlRenderer.renderAlteration(additions, directive, sequences));
    }

    /**
     * The changeset dropping a retired table.
     *
     * {@snippet :
     *
     * LiquibaseChangelogEmitter.Changeset drop
     *     = emitter.dropChangeset("track_embedding", "DROP TABLE IF EXISTS track_embedding CASCADE");
     * }
     *
     * @param  table     the retired table
     * @param  statement the statement the lock records, without its terminator
     * @return           the changeset
     */
    public Changeset dropChangeset(final String table, final String statement) {

        return new Changeset(MigrationLock.DROP_PREFIX + table, statement + ";\n");
    }

    /**
     * Returns the changeset dropping the columns an entity retired, each guarded by its condition. The guard is a
     * procedural block, so the changeset is not split at its semicolons.
     *
     * {@snippet :
     *
     * LiquibaseChangelogEmitter.Changeset retire = emitter.retirementChangeset("047", "playlist", directive, columns);
     * }
     *
     * @param  version   the version the lock gave the retirement (already padded)
     * @param  table     the table the columns are dropped from
     * @param  directive the per-entity migration directive
     * @param  columns   the columns, each with the condition proving its data was migrated
     * @return           the changeset
     */
    public Changeset retirementChangeset(
        final String version, final String table, final MigrationDirective directive,
        final List<ColumnRetirementSpec> columns) {

        return new Changeset(MigrationLock.RETIRE_PREFIX + table + '_' + version,
            ddlRenderer.renderRetirement(table, directive, columns), SPLIT_OFF);
    }

    /**
     * The changeset adding a batch of referential constraints, identified by
     * the version the lock gave the batch.
     *
     * {@snippet :
     *
     * LiquibaseChangelogEmitter.Changeset keys = emitter.constraintsChangeset("003", constraints);
     * }
     *
     * @param  version     the version the lock gave the batch (already padded)
     * @param  constraints the {@code ALTER TABLE} statements
     * @return             the changeset
     */
    public Changeset constraintsChangeset(final String version, final String constraints) {

        return new Changeset(CONSTRAINTS_CHANGESET + '_' + version, constraints);
    }

    private
        void appendChangeset(final StringBuilder changelog, final SchemaModel model, final EntityLookup directives) {

        final String entityName = model.entityName();
        final MigrationDirective directive = directives.directiveFor(entityName);

        for (final RelationalMapping.Sequence sequence: directives.sequencesFor(entityName)) {

            changelog.append(CHANGESET_PREFIX)
                .append(SEQUENCE_CHANGESET_PREFIX)
                .append(sequence.name())
                .append('\n')
                .append(ddlRenderer.renderSequences(List.of(sequence), directive))
                .append('\n');
        }
        changelog.append(CHANGESET_PREFIX)
            .append(model.tableName())
            .append('\n')
            .append(ddlRenderer.render(model, directive, directives.specialColumnsFor(entityName)))
            .append('\n');
    }

    /**
     * One changeset of a changelog.
     *
     * @param  id         the changeset's identifier, unique within the changelog
     * @param  body       the statements it applies
     * @param  attributes the attributes the changeset header carries after its identifier, or empty
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Changeset(String id, String body, String attributes) {

        /**
         * Creates a changeset split into statements at their semicolons.
         *
         * @param id   the changeset's identifier.
         * @param body the changeset's statements.
         */
        public Changeset(final String id, final String body) {

            this(id, body, "");
        }
    }

    /**
     * Resolves an entity simple name to its migration directive,
     * framework-injected special columns, and the sequences created
     * before its table, decoupling the emitter from the accumulator that
     * owns them.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public interface EntityLookup {

        /**
         * Returns the migration directive for the given entity.
         *
         * @param  entityName the entity simple name
         * @return            the resolved directive, never
         *                    {@code null}
         */
        MigrationDirective directiveFor(String entityName);

        /**
         * Returns the special columns for the given entity.
         *
         * @param  entityName the entity simple name
         * @return            the special columns, never {@code null}
         */
        List<SpecialColumn> specialColumnsFor(String entityName);

        /**
         * Returns the sequences to create before the given entity's table:
         * those its identifiers are drawn from and no entity registered
         * earlier already creates.
         *
         * @param  entityName the entity simple name
         * @return            the sequences, never {@code null}
         */
        List<RelationalMapping.Sequence> sequencesFor(String entityName);
    }
}
