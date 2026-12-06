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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the framework tables in the generated migration: they join the chain after the entities' tables in
 * the build's provider, keep their version and text under a migration lock, and are refused when they would change
 * or disappear.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationFrameworkTablesTest {

    /** The option value selecting every table. */
    private static final String ALL = "pgvector,feature-flags,transition-history,background-jobs";

    /** The Flyway script of the entity's table. */
    private static final String COMPANY = MigrationWriter.FLYWAY_DIR + "/V001__create_companys.sql";

    /** The Flyway script of the feature-flag table in an unlocked chain. */
    private static final String FLAG = MigrationWriter.FLYWAY_DIR + "/V002__create_feature_flag_override.sql";

    /** The transition-history table. */
    private static final String HISTORY_TABLE = "transition_history";

    /** The feature-flag table's token. */
    private static final String FLAGS = FrameworkTables.FEATURE_FLAGS;

    /** The transition-history table's token. */
    private static final String HISTORY = FrameworkTables.TRANSITION_HISTORY;

    /** The Flyway script of the feature-flag table behind the pgvector, history and job scripts. */
    private static final String FLAG_AFTER_STORE
        = MigrationWriter.FLYWAY_DIR + "/V003__create_feature_flag_override.sql";

    /** The Flyway script of the feature-flag table behind the pgvector table and its tenant column. */
    private static final String FLAG_AFTER_STORE_TENANT
        = MigrationWriter.FLYWAY_DIR + "/V004__create_feature_flag_override.sql";

    /** The feature-flag script's name. */
    private static final String FLAG_SCRIPT = "create_feature_flag_override";

    /** A lock line recording the feature-flag script with a checksum no text has. */
    private static final String STALE_FLAG_LINE = "002 framework_create_feature_flag_override sha256=00ff";

    /** The feature-flag table, which names its script text. */
    private static final String FLAG_TABLE = "feature_flag_override";

    /** The entity's name and its one field. */
    private static final String NAME = "name";

    /** The name of a lock file. */
    private static final String LOCK_FILE = "migrations.lock";

    /** The lock line recording the company table. */
    private static final String COMPANY_LINE
        = "001 create_companys id uuid not null, name varchar not null, " + "PRIMARY KEY (id)";

    private static Outcome write(final MigrationProvider provider, final Map<String, String> options, final Path lock) {

        final MigrationWriter writer = new MigrationWriter(provider);
        writer.addEntity(MigrationFixtures.entity("Company", NAME), MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment.Builder builder = FakeSourceEnvironment.builder();
        options.forEach(builder::withOption);

        if (lock != null) {

            builder.withOption(MigrationLock.OPTION, lock.toString());
        }
        final FakeSourceEnvironment environment = builder.build();
        writer.writeIfNotEmpty(environment);
        return new Outcome(environment.recorded().writtenResources(), writer.refusals());
    }

    private static Map<String, String> options(final String tables) {

        return Map.of(FrameworkTables.OPTION, tables, FrameworkTables.PGVECTOR_DIMENSION_OPTION, "768");
    }

    private static Path lock(final Path directory, final String... lines) throws IOException {

        return Files.write(directory.resolve(LOCK_FILE), List.of(lines), StandardCharsets.UTF_8);
    }

    @Test
    void shouldAddNothingWhenNoFrameworkTableIsSelected() {

        final Outcome outcome = write(MigrationProvider.FLYWAY, Map.of(), null);

        assertThat(outcome.written()).containsOnlyKeys(COMPANY);
    }

    @Test
    void shouldVersionFrameworkScriptsAfterTheEntitiesTablesInAnUnlockedFlywayChain() {

        final Outcome outcome = write(MigrationProvider.FLYWAY, options(ALL), null);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsOnlyKeys(COMPANY, FrameworkTables.SWITCHES_RESOURCE,
            MigrationWriter.FLYWAY_DIR + "/V002__create_embedding_store.sql",
            MigrationWriter.FLYWAY_DIR + "/V003__add_embedding_store_tenant.sql", FLAG_AFTER_STORE_TENANT,
            MigrationWriter.FLYWAY_DIR + "/V005__create_transition_history.sql",
            MigrationWriter.FLYWAY_DIR + "/V006__create_background_job.sql",
            MigrationWriter.FLYWAY_DIR + "/V007__add_background_job_tenant.sql");
        assertThat(outcome.written().get(FLAG_AFTER_STORE_TENANT)).isEqualTo(FrameworkTables.read(FLAG_TABLE));
    }

    @Test
    void shouldRenderTheSameFrameworkScriptsOnEveryBuild() {

        assertThat(write(MigrationProvider.FLYWAY, options(ALL), null).written())
            .isEqualTo(write(MigrationProvider.FLYWAY, options(ALL), null).written());
    }

    @Test
    void shouldAddFrameworkChangesetsToTheLiquibaseChangelog() {

        final Outcome outcome = write(MigrationProvider.LIQUIBASE, options(FLAGS), null);

        final String changelogPath
            = MigrationWriter.LIQUIBASE_DIR + "/" + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME;
        assertThat(outcome.written()).containsOnlyKeys(changelogPath, FrameworkTables.SWITCHES_RESOURCE);
        assertThat(outcome.written().get(changelogPath)).contains(
            "--changeset ultima-nexus:framework_create_feature_flag_override\n" + FrameworkTables.read(FLAG_TABLE));
    }

    @Test
    void shouldReportEveryProblemOfTheOptionsAsRefusal() {

        final Outcome outcome = write(MigrationProvider.FLYWAY, Map.of(FrameworkTables.OPTION, "pgvector"), null);

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.entity()).isEqualTo(MigrationRefusal.LOCK))
            .satisfies(refusal -> assertThat(refusal.message()).contains(FrameworkTables.PGVECTOR_DIMENSION_OPTION));
        assertThat(outcome.written()).containsOnlyKeys(COMPANY);
    }

    @Test
    void shouldRefuseTableAnEntityAlreadyMaps() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.inTable("TransitionHistory", HISTORY_TABLE, NAME),
            MigrationDirective.defaults(), RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(FrameworkTables.OPTION, HISTORY).build();

        writer.writeIfNotEmpty(environment);

        assertThat(writer.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains(HISTORY_TABLE)
                .contains("entity TransitionHistory maps the same table"));
        assertThat(environment.recorded().writtenResources()).hasSize(1)
            .allSatisfy((path, content) -> assertThat(content).doesNotContain("IF NOT EXISTS"));
    }

    @Test
    void shouldRecordFrameworkScriptsInTheLockAtTheNextFreeVersions(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(MigrationProvider.FLYWAY, options("feature-flags,background-jobs"), lock(directory, COMPANY_LINE));

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsKeys(FLAG,
            MigrationWriter.FLYWAY_DIR + "/V003__create_background_job.sql");
        assertThat(outcome.written().get(MigrationLock.RESOURCE))
            .contains("\n002 framework_create_feature_flag_override "
                + FrameworkTables.select(options(FLAGS), name -> false).scripts().getFirst().checksum());
    }

    @Test
    void shouldKeepTheRecordedVersionOverTheDerivedOne(@TempDir final Path directory) throws IOException {

        final String checksum = FrameworkTables.select(options(FLAGS), name -> false).scripts().getFirst().checksum();
        final Path lock = lock(directory, COMPANY_LINE, "003 framework_create_feature_flag_override " + checksum);

        final Outcome outcome = write(MigrationProvider.FLYWAY, options(FLAGS), lock);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsKey(FLAG_AFTER_STORE).doesNotContainKey(FLAG);
    }

    @Test
    void shouldRefuseFrameworkScriptWhoseTextChangedSinceTheLockRecordedIt(@TempDir final Path directory)
        throws IOException {

        final Path lock = lock(directory, COMPANY_LINE, STALE_FLAG_LINE);

        final Outcome outcome = write(MigrationProvider.FLYWAY, options(FLAGS), lock);

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains(FLAG_SCRIPT)
                .contains("sha256=00ff")
                .contains("cannot change a script a database may already have applied"));
    }

    @Test
    void shouldRefuseRecordedFrameworkScriptThatIsNoLongerSelected(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE, STALE_FLAG_LINE);

        final Outcome outcome = write(MigrationProvider.FLYWAY, Map.of(), lock);

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains(FLAG_SCRIPT)
                .contains("no longer selects it")
                .contains(FrameworkTables.OPTION));
    }

    @Test
    void shouldKeepFrameworkChangesetsInVersionOrderUnderLockedLiquibaseChain(@TempDir final Path directory)
        throws IOException {

        final Outcome outcome = write(MigrationProvider.LIQUIBASE, options(HISTORY), lock(directory, COMPANY_LINE));

        assertThat(outcome.refusals()).isEmpty();
        final String changelog = outcome.written()
            .get(MigrationWriter.LIQUIBASE_DIR + "/" + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME);
        assertThat(changelog).contains("--changeset ultima-nexus:framework_create_transition_history\n");
        assertThat(changelog.indexOf("companys")).isLessThan(changelog.indexOf("framework_create_transition_history"));
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).contains("002 framework_create_transition_history");
    }

    @Test
    void shouldReadLockHoldingFrameworkScriptsBackUnchanged(@TempDir final Path directory) throws IOException {

        final Outcome first = write(MigrationProvider.FLYWAY, options(ALL), lock(directory, COMPANY_LINE));
        final Path updated
            = Files.writeString(directory.resolve("updated.lock"), first.written().get(MigrationLock.RESOURCE));

        final Outcome second = write(MigrationProvider.FLYWAY, options(ALL), updated);

        assertThat(second.refusals()).isEmpty();
        assertThat(second.written()).isEqualTo(first.written());
    }

    @Test
    void shouldTurnOffTheStartupCreationOfEverySelectedModuleTable() {

        final Outcome outcome = write(MigrationProvider.FLYWAY,
            options("pgvector,feature-flags,transition-history,background-jobs,webhooks,sagas"), null);

        assertThat(
            outcome.written().get(FrameworkTables.SWITCHES_RESOURCE).lines().filter(line -> !line.startsWith("#")))
            .containsExactly("ultima-nexus.ai.pgvector.initialize-schema=false",
                "ultima-nexus.feature-flags.store.initialize-schema=false", "ultima-nexus.job.initialize-schema=false",
                "ultima-nexus.webhook.initialize-schema=false", "ultima-nexus.saga.initialize-schema=false");
    }

    @Test
    void shouldWriteNoSwitchesWhenOnlyModuleThatNeverCreatesItsTableIsSelected() {

        final Outcome outcome = write(MigrationProvider.FLYWAY, options(HISTORY), null);

        assertThat(outcome.written()).doesNotContainKey(FrameworkTables.SWITCHES_RESOURCE);
    }

    @Test
    void shouldWriteNoSwitchesForTableEntityMapsInstead() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.inTable("FlagOverride", FLAG_TABLE, NAME), MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(FrameworkTables.OPTION, FLAGS).build();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources()).doesNotContainKey(FrameworkTables.SWITCHES_RESOURCE);
    }

    @Test
    void shouldWriteTheSwitchesUnderLockToo(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(MigrationProvider.FLYWAY, options("background-jobs"), lock(directory, COMPANY_LINE));

        assertThat(outcome.written().get(FrameworkTables.SWITCHES_RESOURCE))
            .contains("ultima-nexus.job.initialize-schema=false\n");
    }

    /**
     * What one write produced.
     *
     * @param  written  the written resources, by path.
     * @param  refusals the changes refused.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record Outcome(Map<String, String> written, List<MigrationRefusal> refusals) {}
}
