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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Renders the migration a lock drives: the Flyway scripts and the Liquibase changelog, each table's creation
 * exactly as the lock records it and each later addition in a script or changeset of its own.
 *
 * <p>
 * Every table and every addition is resolved first, for both providers, and the referential constraints last: a
 * batch of constraints unknown to the lock takes a version after every table and every column it may reference,
 * including the ones this build adds, so a new reference column exists before its constraint names it. A Flyway
 * table whose directive pins its version keeps that version and stays outside the lock.
 * </p>
 *
 * {@snippet :
 *
 * LockedScripts locked = new LockedScripts(schema, lock);
 *
 * Map<String, String> scripts = locked.render(flywayModels, liquibaseModels);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The one place that composes every piece of a locked migration (tables, additions, retirements, framework scripts,
// constraints, drops) in both providers, so it names the type of each.
@SuppressWarnings("PMD.CouplingBetweenObjects")
final class LockedScripts {

    /** The provider rendering the drop of a retired table. */
    private final MigrationProvider dropProvider;

    /** The tables, with their directives, framework-injected columns and sequences. */
    private final MigrationSchema schema;

    /** The committed lock, updated as tables are resolved. */
    private final MigrationLock lock;

    /** Resolves each table against the lock. */
    private final LockedMigration resolver;

    /** Renders Flyway versioned scripts. */
    private final FlywaySqlEmitter flywayEmitter = new FlywaySqlEmitter();

    /** Renders a Liquibase changelog. */
    private final LiquibaseChangelogEmitter liquibaseEmitter = new LiquibaseChangelogEmitter();

    /**
     * Creates the renderer.
     *
     * @param tables       the tables, with their directives, framework-injected columns and sequences.
     * @param committed    the committed lock, updated as tables are resolved.
     * @param dropProvider the provider rendering the drop of a retired table, whose entity is gone.
     */
    LockedScripts(final MigrationSchema tables, final MigrationLock committed, final MigrationProvider dropProvider) {

        this.dropProvider = dropProvider;
        this.schema = tables;
        this.lock = committed;
        this.resolver = new LockedMigration(tables, committed);
    }

    /**
     * Renders the migration, recording in the lock whatever is new.
     *
     * @param  flywayModels    the tables whose provider is Flyway.
     * @param  liquibaseModels the tables whose provider is Liquibase.
     * @param  framework       the scripts the framework owns, in the build's provider.
     * @return                 each script's content by resource path, in writing order.
     */
    Map<String, String> render(
        final List<SchemaModel> flywayModels, final List<SchemaModel> liquibaseModels,
        final LockedFramework framework) {

        final List<SchemaModel> pinned = new ArrayList<>();
        final List<LockedMigration.LockedTable> flywayTables = new ArrayList<>();

        for (final SchemaModel model: flywayModels) {

            if (schema.directiveFor(model.entityName()).version().isBlank()) {

                flywayTables.add(resolver.resolve(model));
            } else {

                pinned.add(model);
            }
        }
        final List<LockedMigration.LockedTable> liquibaseTables
            = liquibaseModels.stream().map(resolver::resolve).toList();
        framework.resolve();
        final Map<String, Integer> flywayConstraints = constraintVersions(flywayModels);
        final Map<String, Integer> liquibaseConstraints = constraintVersions(liquibaseModels);
        final Map<String, String> mapped = new LinkedHashMap<>();
        flywayModels.forEach(model -> mapped.put(model.tableName(), model.entityName()));
        liquibaseModels.forEach(model -> mapped.put(model.tableName(), model.entityName()));
        new TableRetirement(lock, resolver).apply(mapped);
        refuseUnmappedTables(flywayModels, liquibaseModels);
        final Map<String, Integer> drops = LockDrops.retired(lock.scripts);
        final Map<String, String> scripts = new LinkedHashMap<>();
        pinned.forEach(model -> addPinnedFlywayTable(scripts, model));
        flywayTables.forEach(table -> addFlywayTable(scripts, table));
        addFlywayFramework(scripts, framework);

        for (final int version: new TreeSet<>(flywayConstraints.values())) {

            scripts.put(flywayPath(flywayEmitter.constraintsFileName(MigrationWriter.padded(version))),
                constraintsAt(flywayModels, flywayConstraints, version));
        }
        addFlywayDrops(scripts, drops);
        addLiquibaseChangelog(scripts, liquibaseTables, liquibaseModels, liquibaseConstraints, framework, drops);
        return scripts;
    }

    // The framework's scripts are in the build's provider: Flyway files unless the build's default is Liquibase.
    private void addFlywayFramework(final Map<String, String> scripts, final LockedFramework framework) {

        if (dropProvider != MigrationProvider.LIQUIBASE) {

            framework.addFlywayFiles(scripts);
        }
    }

    private void addFlywayDrops(final Map<String, String> scripts, final Map<String, Integer> drops) {

        if (dropProvider != MigrationProvider.LIQUIBASE) {

            drops.forEach((table, version) -> scripts.put(
                flywayPath(flywayEmitter.dropFileName(MigrationWriter.padded(version), table)),
                flywayEmitter.dropBody(lock.scripts.get(version).heldText())));
        }
    }

    private void addLiquibaseChangelog(
        final Map<String, String> scripts, final List<LockedMigration.LockedTable> tables,
        final List<SchemaModel> models, final Map<String, Integer> constraintVersions, final LockedFramework framework,
        final Map<String, Integer> drops) {

        final boolean liquibaseDefault = dropProvider == MigrationProvider.LIQUIBASE;
        final boolean liquibaseDrops = liquibaseDefault && !drops.isEmpty();
        final Map<Integer, LiquibaseChangelogEmitter.Changeset> liquibaseFramework = new LinkedHashMap<>();

        if (liquibaseDefault) {

            liquibaseFramework.putAll(framework.changesets());
        }

        if (!tables.isEmpty() || liquibaseDrops || !liquibaseFramework.isEmpty()) {

            final List<LiquibaseChangelogEmitter.Changeset> changesets
                = changesets(tables, models, constraintVersions, liquibaseFramework);
            scripts.put(MigrationWriter.LIQUIBASE_DIR + '/' + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME,
                liquibaseEmitter.changelog(withDrops(changesets, liquibaseDrops)));
        }
    }

    /**
     * The changes the rendered tables hold that no addition expresses.
     *
     * @return the refusals, in the order they were found.
     */
    List<MigrationRefusal> refusals() {

        return resolver.refusals();
    }

    private void addPinnedFlywayTable(final Map<String, String> scripts, final SchemaModel model) {

        final MigrationDirective directive = schema.directiveFor(model.entityName());
        scripts.put(flywayPath(flywayEmitter.fileName(directive.version(), model)), flywayEmitter.body(model, directive,
            schema.specialColumnsFor(model.entityName()), schema.sequencesFor(model.entityName())));
    }

    private void addFlywayTable(final Map<String, String> scripts, final LockedMigration.LockedTable table) {

        final TableShape creation = table.creation();
        scripts.put(flywayPath(flywayEmitter.fileName(MigrationWriter.padded(table.version()), table.model())),
            flywayEmitter.body(creation.table(), table.directive(), List.of(), creation.sequences()));

        for (final Map.Entry<Integer, TableShape> alteration: table.alterations().entrySet()) {

            final TableShape added = alteration.getValue();
            scripts.put(
                flywayPath(flywayEmitter.alterationFileName(MigrationWriter.padded(alteration.getKey()),
                    table.model().tableName())),
                flywayEmitter.alterationBody(added.table(), added.sequences(), table.directive()));
        }

        RetirementScripts.flyway(flywayEmitter, table).forEach((name, body) -> scripts.put(flywayPath(name), body));
    }

    // Each changeset goes where its version puts it, so the changelog applies in the order the lock numbers them;
    // the sort is stable, keeping a creation's sequences before its table.
    private List<LiquibaseChangelogEmitter.Changeset> changesets(
        final List<LockedMigration.LockedTable> tables, final List<SchemaModel> models,
        final Map<String, Integer> constraintVersions,
        final Map<Integer, LiquibaseChangelogEmitter.Changeset> framework) {

        final List<Map.Entry<Integer, LiquibaseChangelogEmitter.Changeset>> versioned = new ArrayList<>();
        framework.forEach((version, changeset) -> versioned.add(Map.entry(version, changeset)));

        for (final LockedMigration.LockedTable table: tables) {

            final TableShape creation = table.creation();
            liquibaseEmitter.creationChangesets(creation.table(), table.directive(), creation.sequences())
                .forEach(changeset -> versioned.add(Map.entry(table.version(), changeset)));

            for (final Map.Entry<Integer, TableShape> alteration: table.alterations().entrySet()) {

                final TableShape added = alteration.getValue();
                versioned.add(Map.entry(alteration.getKey(), liquibaseEmitter.alterationChangeset(
                    MigrationWriter.padded(alteration.getKey()), added.table(), table.directive(), added.sequences())));
            }

            versioned.addAll(RetirementScripts.liquibase(liquibaseEmitter, table));
        }

        for (final int version: new TreeSet<>(constraintVersions.values())) {

            versioned.add(Map.entry(version, liquibaseEmitter.constraintsChangeset(MigrationWriter.padded(version),
                constraintsAt(models, constraintVersions, version))));
        }
        return versioned.stream().sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).toList();
    }

    private Map<String, Integer> constraintVersions(final List<SchemaModel> models) {

        final Map<String, Integer> versions = new LinkedHashMap<>();

        for (final SchemaModel model: models) {

            for (final Map.Entry<String, String> constraint: DdlConstraints.constraintDefinitions(model).entrySet()) {

                final String recorded = lock.constraintDefinition(constraint.getKey());

                if (recorded != null && !recorded.equals(constraint.getValue())) {

                    resolver.refuse(model.entityName(),
                        "Entity "
                            + model.entityName()
                            + " now defines the foreign key '"
                            + constraint.getValue()
                            + "', but "
                            + lock.fileName()
                            + " records '"
                            + recorded
                            + "' as already created. A generated migration cannot redefine a constraint a database "
                            + "may already hold. Restore the previous definition, or write the change as a "
                            + "migration by hand.");
                }
                versions.put(constraint.getKey(), lock.versionOfConstraint(constraint.getKey(), constraint.getValue()));
            }
        }
        return versions;
    }

    private List<LiquibaseChangelogEmitter.Changeset> withDrops(
        final List<LiquibaseChangelogEmitter.Changeset> changesets, final boolean liquibaseDrops) {

        if (!liquibaseDrops) {

            return changesets;
        }
        final List<LiquibaseChangelogEmitter.Changeset> all = new ArrayList<>(changesets);
        LockDrops.retired(lock.scripts)
            .forEach((table, version) -> all
                .add(liquibaseEmitter.dropChangeset(table, lock.scripts.get(version).heldText())));
        return all;
    }

    private void refuseUnmappedTables(final List<SchemaModel> flywayModels, final List<SchemaModel> liquibaseModels) {

        final List<String> mapped = new ArrayList<>();
        flywayModels.forEach(model -> mapped.add(model.tableName()));
        liquibaseModels.forEach(model -> mapped.add(model.tableName()));
        lock.tables().stream().filter(table -> !mapped.contains(table)).forEach(resolver::refuseUnmapped);
    }

    private String constraintsAt(
        final List<SchemaModel> models, final Map<String, Integer> constraintVersions, final int version) {

        return DdlConstraints.foreignKeysFor(models, schema::directiveFor,
            constraint -> constraintVersions.get(constraint) == version);
    }

    private static String flywayPath(final String fileName) {

        return MigrationWriter.FLYWAY_DIR + '/' + fileName;
    }
}
