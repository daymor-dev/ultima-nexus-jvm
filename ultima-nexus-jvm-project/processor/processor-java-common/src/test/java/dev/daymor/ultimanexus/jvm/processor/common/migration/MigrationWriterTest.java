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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationWriter} covering Flyway-script and
 * Liquibase-changelog emission, per-entity provider mixing, version
 * pinning, disabled exclusion, and graceful I/O handling.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationWriterTest {

    /** The {@code name} scalar field used by the fixtures. */
    private static final String NAME = "name";

    /** The Company entity simple name reused across cases. */
    private static final String COMPANY = "Company";

    /** The expected first Flyway script path for the Company table. */
    private static final String COMPANY_SCRIPT = MigrationWriter.FLYWAY_DIR + "/V001__create_companys.sql";

    /** The expected Liquibase changelog path. */
    private static final String CHANGELOG_PATH
        = MigrationWriter.LIQUIBASE_DIR + "/" + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME;

    /** A fragment of the Company table DDL. */
    private static final String COMPANY_DDL = "CREATE TABLE companys";

    /** The mapping of a backend adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    @Test
    void shouldBeEmptyWhenNoEntityEnabled() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME),
            new MigrationDirective(false, null, "", "", List.of(), List.of()), NO_MAPPING);

        assertThat(writer.isEmpty()).isTrue();
    }

    @Test
    void shouldSkipFileCreationWhenEmpty() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources()).isEmpty();
    }

    @Test
    void shouldWriteFlywayScriptForEnabledEntity() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME), MigrationDirective.defaults(), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        final String path = COMPANY_SCRIPT;
        assertThat(environment.recorded().writtenResources()).containsKey(path);
        assertThat(environment.recorded().writtenResources().get(path)).contains(COMPANY_DDL);
    }

    @Test
    void shouldHonourPinnedVersion() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME),
            new MigrationDirective(true, null, "010", "", List.of(), List.of()), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources())
            .containsKey(MigrationWriter.FLYWAY_DIR + "/V010__create_companys.sql");
    }

    @Test
    void shouldExcludeDisabledEntityFromEmission() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME), MigrationDirective.defaults(), NO_MAPPING);
        writer.addEntity(MigrationFixtures.entity("Ledger", NAME),
            new MigrationDirective(false, null, "", "", List.of(), List.of()), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources()).containsKey(COMPANY_SCRIPT)
            .doesNotContainKey(MigrationWriter.FLYWAY_DIR + "/V002__create_ledgers.sql");
    }

    @Test
    void shouldWriteLiquibaseChangelogWhenProviderIsLiquibase() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.LIQUIBASE);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME), MigrationDirective.defaults(), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        final String path = CHANGELOG_PATH;
        assertThat(environment.recorded().writtenResources()).containsKey(path);
        assertThat(environment.recorded().writtenResources().get(path)).contains("--liquibase formatted sql")
            .contains("--changeset ultima-nexus:companys")
            .contains(COMPANY_DDL);
    }

    @Test
    void shouldSplitProvidersByPerEntityOverride() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME), MigrationDirective.defaults(), NO_MAPPING);
        writer.addEntity(MigrationFixtures.entity("Audit", NAME),
            new MigrationDirective(true, MigrationProvider.LIQUIBASE, "", "", List.of(), List.of()), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        assertThat(environment.recorded().writtenResources()).containsKey(COMPANY_SCRIPT).containsKey(CHANGELOG_PATH);
        assertThat(environment.recorded().writtenResources().get(CHANGELOG_PATH)).contains("CREATE TABLE audits");
    }

    @Test
    void shouldEmitCompositePrimaryKeyWhenKeyColumnsProvided() {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        final String varchar = "varchar";
        final List<SpecialColumn> compositeKey
            = List.of(new SpecialColumn("country", varchar, false), new SpecialColumn("region", varchar, false));
        writer.addEntity(MigrationFixtures.entity(COMPANY, NAME), MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), compositeKey));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        writer.writeIfNotEmpty(environment);

        final String body = environment.recorded().writtenResources().get(COMPANY_SCRIPT);
        assertThat(body).contains("country varchar not null")
            .contains("region varchar not null")
            .contains("PRIMARY KEY (country, region)")
            .doesNotContain("  id ");
    }
}
