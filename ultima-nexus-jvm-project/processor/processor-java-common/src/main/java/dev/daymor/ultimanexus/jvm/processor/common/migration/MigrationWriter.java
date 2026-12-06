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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Accumulates relational entities across annotation-processing rounds
 * and emits database migrations under {@code META-INF/db/migration/}
 * (Flyway versioned scripts) or {@code META-INF/db/changelog/}
 * (a Liquibase changelog) for the {@code processMigrations} Gradle task
 * to collect into the runtime resources.
 *
 * <p>
 * The writer mirrors {@code SchemaDocWriter}: it registers
 * {@link EntityMetadata} with its resolved {@link MigrationDirective} and
 * the {@link RelationalMapping} its persistence backend maps it to, and
 * flushes once processing completes. Which tables exist is resolved by
 * {@link MigrationSchema} once every entity is known; the writer renders
 * them in the provider each table's directive selects and numbers the
 * scripts.
 * The build-level {@link MigrationProvider} is the default; a
 * per-entity {@code @GenerateMigration(provider = ...)} overrides it,
 * so a single accumulated set can split into Flyway scripts and a
 * Liquibase changelog at once. An entity whose directive is disabled is
 * skipped. Output is deterministic for a given accumulated set:
 * migrations are re-derived from the annotations every build rather
 * than appended, so the generated files are reproducible.
 * </p>
 *
 * <p>
 * When a {@link MigrationLock} is named, the lock decides instead: every
 * table keeps the version and the creation it records, and what the entities
 * gained since — a column, an index, a constraint — goes into a script (or
 * changeset) of its own at the next free version. A change no addition
 * expresses is returned as a {@link MigrationRefusal} for the caller to
 * report.
 * </p>
 *
 * {@snippet :
 * MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
 * writer.addEntity(companyMetadata, MigrationDirective.defaults(), RelationalMapping.of(List.of(), List.of()));
 * writer.writeIfNotEmpty(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationWriter {

    /** Resource directory for generated Flyway versioned scripts. */
    public static final String FLYWAY_DIR = "META-INF/db/migration";

    /** Resource directory for the generated Liquibase changelog. */
    public static final String LIQUIBASE_DIR = "META-INF/db/changelog";

    /** Width the derived version prefix is zero-padded to. */
    private static final int VERSION_WIDTH = 3;

    /** The build-level default provider for entities without an override. */
    private final MigrationProvider buildDefault;

    /** The tables the migration creates. */
    private final MigrationSchema schema = new MigrationSchema();

    /** Renders Flyway versioned scripts from schema models. */
    private final FlywaySqlEmitter flywayEmitter = new FlywaySqlEmitter();

    /** Renders a Liquibase changelog from schema models. */
    private final LiquibaseChangelogEmitter liquibaseEmitter = new LiquibaseChangelogEmitter();

    /** Every script written, by resource path, in the order it was written. */
    private final Map<String, String> scriptsWritten = new LinkedHashMap<>();

    /** The changes to existing tables the last write found no addition for. */
    private final List<MigrationRefusal> refused = new ArrayList<>();

    /**
     * Creates a writer whose entities without a per-entity override use
     * the given provider.
     *
     * @param buildDefaultProvider the build-level default provider
     */
    public MigrationWriter(final MigrationProvider buildDefaultProvider) {

        this.buildDefault = buildDefaultProvider;
    }

    /**
     * Registers an entity for migration emission with its resolved
     * directive. The last registration for a given entity simple name
     * wins, so re-processing across rounds is safe. A disabled
     * directive registers the entity but excludes it from emission.
     *
     * @param metadata  the entity metadata to migrate
     * @param directive the resolved per-entity migration directive
     * @param mapping   what the persistence backend maps the entity's
     *                  table to beyond its declared columns
     */
    public void addEntity(
        final EntityMetadata metadata, final MigrationDirective directive, final RelationalMapping mapping) {

        schema.addEntity(metadata, directive, mapping);
    }

    /**
     * Registers a table the framework generates alongside an entity
     * rather than from one — the {@code @StoreFile} attachment-metadata
     * table, for instance.
     *
     * <p>
     * Such a table has no {@link EntityMetadata} of its own, but it is
     * every bit as real in the database: a migration that omits it
     * produces a schema the application cannot run against. It inherits
     * the owning entity's directive, so disabling migrations for an
     * entity disables its auxiliary tables too.
     * </p>
     *
     * @param owningEntitySimpleName the simple name of the entity the
     *                               table belongs to
     * @param model                  the auxiliary table's schema
     * @param directive              the owning entity's resolved migration
     *                               directive
     */
    public void addAuxiliaryTable(
        final String owningEntitySimpleName, final SchemaModel model, final MigrationDirective directive) {

        schema.addAuxiliaryTable(owningEntitySimpleName, model.entityName(), model.tableName(), targets -> model,
            directive);
    }

    /**
     * Registers the join table of an owning many-to-many relationship,
     * whose references are resolved once every entity is known.
     *
     * @param owningEntitySimpleName the simple name of the owning entity
     * @param link                   the join table's shape
     * @param directive              the owning entity's resolved migration
     *                               directive
     */
    void addJoinTable(
        final String owningEntitySimpleName, final LinkTables.JoinTable link, final MigrationDirective directive) {

        schema.addAuxiliaryTable(owningEntitySimpleName, link.entityName(), link.tableName(),
            targets -> LinkTables.joinTable(link, targets), directive);
    }

    /**
     * Returns whether no entity is enabled for migration emission.
     *
     * @return {@code true} when no registered entity has an enabled
     *         directive
     */
    public boolean isEmpty() {

        return !schema.hasEnabledEntity();
    }

    /**
     * Returns every script the writer has written, keyed by resource path,
     * so a check comparing the migration with another generated artefact
     * reads exactly what was emitted.
     *
     * {@snippet :
     *
     * writer.writeIfNotEmpty(environment);
     * Map<String, String> scripts = writer.writtenScripts();
     * }
     *
     * @return the written scripts, in writing order; empty before the
     *         migrations are written.
     */
    public Map<String, String> writtenScripts() {

        return Collections.unmodifiableMap(scriptsWritten);
    }

    /**
     * Writes the migrations to the filer when at least one registered
     * entity is enabled.
     *
     * <p>
     * A file that cannot be written is reported as a compilation error: the
     * migration is the application's schema, so losing one script silently
     * would leave a build that compiles and a database that does not match.
     * </p>
     *
     * @param environment the host compiler services
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        if (isEmpty()) {

            return;
        }
        final List<SchemaModel> flywayModels = new ArrayList<>();
        final List<SchemaModel> liquibaseModels = new ArrayList<>();

        // A dependent table carries its owner's provider, so each table's own directive picks its format.
        for (final SchemaModel table: schema.tables()) {

            if (schema.directiveFor(table.entityName()).resolveProvider(buildDefault) == MigrationProvider.LIQUIBASE) {

                liquibaseModels.add(table);
            } else {

                flywayModels.add(table);
            }
        }
        refused.clear();
        final List<SchemaModel> mappedModels = new ArrayList<>(flywayModels);
        mappedModels.addAll(liquibaseModels);
        final List<FrameworkScript> framework = FrameworkChain.scripts(environment, mappedModels, refused);
        FrameworkTables.writeSchemaSwitches(environment, framework);
        final MigrationLock lock = MigrationLock.from(environment.options());

        if (lock.active()) {

            writeLocked(environment, flywayModels, liquibaseModels, framework, lock);
            return;
        }
        final List<FrameworkScript> flywayFramework = new ArrayList<>();
        final List<FrameworkScript> liquibaseFramework = new ArrayList<>();

        if (buildDefault == MigrationProvider.LIQUIBASE) {

            liquibaseFramework.addAll(framework);
        } else {

            flywayFramework.addAll(framework);
        }
        writeFlyway(environment, flywayModels, flywayFramework);
        writeLiquibase(environment, liquibaseModels, liquibaseFramework);
    }

    /**
     * Returns the changes to existing tables that the last write found no
     * addition for, each to be reported on the entity it names.
     *
     * {@snippet :
     *
     * writer.writeIfNotEmpty(environment);
     * writer.refusals().forEach(refusal -> environment.error(refusal.message(), typeOf(refusal.entity())));
     * }
     *
     * @return the refusals; empty before the migrations are written, and
     *         whenever no migration lock is named.
     */
    List<MigrationRefusal> refusals() {

        return Collections.unmodifiableList(refused);
    }

    private void writeFlyway(
        final SourceEnvironment environment, final List<SchemaModel> models, final List<FrameworkScript> framework) {

        int version = 1;

        for (final SchemaModel model: models) {

            final MigrationDirective directive = schema.directiveFor(model.entityName());
            final String prefix = resolveVersion(directive, version);
            writeFlywayTable(environment, model, directive, prefix);
            version++;
        }

        for (final FrameworkScript script: framework) {

            write(environment, FLYWAY_DIR, flywayEmitter.frameworkFileName(padded(version), script), script.sql());
            version++;
        }
        writeFlywayConstraints(environment, models, version);
    }

    private void writeLocked(
        final SourceEnvironment environment, final List<SchemaModel> flywayModels,
        final List<SchemaModel> liquibaseModels, final List<FrameworkScript> framework, final MigrationLock lock) {

        final LockedScripts locked = new LockedScripts(schema, lock, buildDefault);
        final LockedFramework lockedFramework = new LockedFramework(lock, framework);
        locked.render(flywayModels, liquibaseModels, lockedFramework)
            .forEach((path, content) -> write(environment, path, content));
        refused.addAll(locked.refusals());
        refused.addAll(lockedFramework.refusals());
        environment.output().writeRequiredAggregateResource(MigrationLock.RESOURCE, lock.render());
    }

    private void writeFlywayTable(
        final SourceEnvironment environment, final SchemaModel model, final MigrationDirective directive,
        final String prefix) {

        final String body = flywayEmitter.body(model, directive, schema.specialColumnsFor(model.entityName()),
            schema.sequencesFor(model.entityName()));
        write(environment, FLYWAY_DIR, flywayEmitter.fileName(prefix, model), body);
    }

    private void writeFlywayConstraints(
        final SourceEnvironment environment, final List<SchemaModel> models, final int version) {

        final String body = flywayEmitter.constraintsBody(models, schema::directiveFor);

        if (body.isEmpty()) {

            return;
        }
        write(environment, FLYWAY_DIR, flywayEmitter.constraintsFileName(padded(version)), body);
    }

    private void writeLiquibase(
        final SourceEnvironment environment, final List<SchemaModel> models, final List<FrameworkScript> framework) {

        if (models.isEmpty() && framework.isEmpty()) {

            return;
        }
        write(environment, LIQUIBASE_DIR, LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME,
            liquibaseEmitter.changelog(models, schema, framework));
    }

    private static String resolveVersion(final MigrationDirective directive, final int derived) {

        if (!directive.version().isBlank()) {

            return directive.version();
        }
        return padded(derived);
    }

    /**
     * A script version zero-padded to the width every generated script name uses.
     *
     * @param  version the version.
     * @return         the padded version, e.g. {@code 007}.
     */
    static String padded(final int version) {

        return String.format("%0" + VERSION_WIDTH + 'd', version);
    }

    private
        void write(final SourceEnvironment environment, final String dir, final String fileName, final String content) {

        write(environment, dir + "/" + fileName, content);
    }

    private void write(final SourceEnvironment environment, final String path, final String content) {

        environment.output().writeRequiredAggregateResource(path, content);
        scriptsWritten.put(path, content);
    }
}
