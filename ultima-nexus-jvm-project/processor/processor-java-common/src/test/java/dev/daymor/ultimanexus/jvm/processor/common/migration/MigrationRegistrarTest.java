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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationRegistrar} covering provider
 * resolution from options and the relational-store gating.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationRegistrarTest {

    /** The {@code name} scalar field used by the fixtures. */
    private static final String NAME = "name";

    /** The owning entity's simple name. */
    private static final String COMPANY = "Company";

    /** The linked entity's simple name. */
    private static final String LABEL = "Label";

    /** The allocation size of a pooled sequence. */
    private static final long POOLED = 50L;

    /** The sequence the conflict probes share. */
    private static final String SHARED_SEQUENCE = "id_seq_gen";

    /** The directory Liquibase changelogs are written under. */
    private static final String LIQUIBASE_DIR = "META-INF/db/changelog";

    /** The column holding a file's checksum. */
    private static final String HASH_COLUMN = "content_hash varchar";

    /** The ledger table of the deduplicating attachment the tenant probes declare. */
    private static final String LEDGER = "company_audio_file_blob";

    /** The name of the attachment declaring no dedupe. */
    private static final String NOTES = "notes";

    /** The attachment annotation. */
    private static final String STORE_FILE = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The directory Flyway migrations are written under. */
    private static final String FLYWAY_DIR = "META-INF/db/migration";

    @Test
    void shouldResolveLiquibaseProviderFromOptions() {

        // Arrange
        final MigrationRegistrar registrar
            = MigrationRegistrar.forOptions(Map.of(MigrationRegistrar.PROVIDER_OPTION, "liquibase"));
        registrar.register(jpaEntity(), anyType(), RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources().keySet()).allMatch(path -> path.startsWith(LIQUIBASE_DIR));
    }

    @Test
    void shouldRegisterRelationalEntity() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registrar.register(jpaEntity(), anyType(), RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources().keySet()).isNotEmpty()
            .allMatch(path -> path.startsWith(FLYWAY_DIR));
    }

    @Test
    void shouldKeepCurrentUploadOfSingleAttachmentOnly() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        final SourceType company
            = anyType().withAnnotation(FakeSourceAnnotation.of(STORE_FILE).with(NAME, "photo").with("single", true))
                .withAnnotation(FakeSourceAnnotation.of(STORE_FILE).with(NAME, NOTES));
        registrar.register(jpaEntity(), company, RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        final String ddl = String.join("\n", environment.recorded().writtenResources().values());
        assertThat(ddl).contains("CREATE TABLE company_photo_current")
            .doesNotContain("company_notes_current")
            .contains("idx_company_photo_file_owner_source")
            .contains("idx_company_notes_file_owner_source");
        assertThat(ddl.split("CREATE TABLE company_photo_file")[1]).contains("source_id uuid not null");
    }

    @Test
    void shouldAddHashColumnAndLedgerTableOnlyToDeduplicatingAttachment() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        final SourceType company = anyType().withAnnotation(deduplicatedAudio())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILE).with(NAME, NOTES));
        registrar.register(jpaEntity(), company, RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        final String ddl = String.join("\n", environment.recorded().writtenResources().values());
        assertThat(statement(ddl, "company_audio_file")).contains(HASH_COLUMN);
        assertThat(statement(ddl, "company_notes_file")).doesNotContain("content_hash");
        assertThat(statement(ddl, LEDGER)).contains(HASH_COLUMN).contains("refs integer not null");
        assertThat(ddl).doesNotContain("company_notes_file_blob");
    }

    @Test
    void shouldKeyTheLedgerOfRowLevelTenantByTenantAndChecksum() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        final SourceType company = anyType().withAnnotation(deduplicatedAudio());
        registrar.register(MigrationFixtures.tenantScoped(COMPANY, NAME, TenantStrategyKind.ROW_LEVEL), company,
            RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        final String ledger = statement(String.join("\n", environment.recorded().writtenResources().values()), LEDGER);
        assertThat(ledger).contains("tenant_id varchar(255) not null")
            .contains(HASH_COLUMN)
            .contains("PRIMARY KEY (tenant_id, content_hash)");
    }

    @Test
    void shouldKeepTheLedgerOfSchemaTenantKeyedByChecksumInEachSchema() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        final SourceType company = anyType().withAnnotation(deduplicatedAudio());
        registrar.register(MigrationFixtures.tenantScoped(COMPANY, NAME, TenantStrategyKind.SCHEMA), company,
            RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        final String ledger = statement(String.join("\n", environment.recorded().writtenResources().values()), LEDGER);
        assertThat(ledger).doesNotContain("tenant_id").contains("PRIMARY KEY (content_hash)");
    }

    private static FakeSourceAnnotation deduplicatedAudio() {

        return FakeSourceAnnotation.of(STORE_FILE).with(NAME, "audio").with("dedupe", "CHECKSUM");
    }

    private static String statement(final String ddl, final String table) {

        return Arrays.stream(ddl.split("CREATE TABLE "))
            .filter(part -> part.startsWith(table + " ") || part.startsWith(table + "("))
            .findFirst()
            .orElseThrow();
    }

    @Test
    void shouldSkipTransportOnlyEntity() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registrar.register(messagingEntity(), anyType(), RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).isEmpty();
    }

    @Test
    void shouldWriteOneContiguousMigrationWhenTwoProcessorsShareTheCompilation() {

        // Arrange
        final Object compilation = new Object();
        final MigrationRegistrar stackSide = MigrationRegistrar.forCompilation(compilation, Map.of());
        final MigrationRegistrar applicationSide = MigrationRegistrar.forCompilation(compilation, Map.of());
        final RelationalMapping noMapping = RelationalMapping.of(List.of(), List.of());
        applicationSide.register(MigrationFixtures.owningManyToMany(COMPANY, "labels", LABEL), anyType(), noMapping);
        stackSide.register(MigrationFixtures.entity(LABEL, NAME), anyType(), noMapping);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        stackSide.writeIfNotEmpty(environment);
        applicationSide.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().writtenResources()).containsOnlyKeys(
            FLYWAY_DIR + "/V001__create_companys.sql", FLYWAY_DIR + "/V002__create_company_label.sql",
            FLYWAY_DIR + "/V003__create_labels.sql", FLYWAY_DIR + "/V004__add_foreign_keys.sql");
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldKeepSeparateRegistrarsWhenCompilationsDiffer() {

        // Arrange, Act
        final MigrationRegistrar first = MigrationRegistrar.forCompilation(new Object(), Map.of());
        final MigrationRegistrar second = MigrationRegistrar.forCompilation(new Object(), Map.of());

        // Assert
        assertThat(first).isNotSameAs(second);
    }

    private static FakeSourceType anyType() {

        return FakeSourceType.of("com.example.Company", SourceShape.RECORD, List.of(), List.of());
    }

    private static EntityMetadata jpaEntity() {

        return MigrationFixtures.entity(COMPANY, NAME);
    }

    private static EntityMetadata messagingEntity() {

        final AdapterPlan messagingOnly
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING));
        return MigrationFixtures.entity("Signal", NAME, messagingOnly);
    }

    @Test
    void shouldReportSharedSequenceWhenTwoEntitiesDrawFromItWithDifferentIncrements() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registrar.register(MigrationFixtures.entity(COMPANY, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, POOLED));
        registrar.register(MigrationFixtures.entity(LABEL, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, 1));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().errors())
            .containsExactly("Entities Company and Label draw their ids from the same "
                + "sequence 'id_seq_gen' with different increments: Company uses allocationSize 50, Label uses "
                + "allocationSize 1. A sequence advances by a single increment, so the two would generate colliding or "
                + "skipped ids. Give both entities the same @Id(allocationSize), or give each its own @Id(sequence).");
    }

    @Test
    void shouldAcceptSharedSequenceWhenEntitiesDrawFromItWithOneIncrement() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registrar.register(MigrationFixtures.entity(COMPANY, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, POOLED));
        registrar.register(MigrationFixtures.entity(LABEL, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, POOLED));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldCheckOnlyLatestIncrementWhenEntityIsRegisteredAgain() {

        // Arrange
        final MigrationRegistrar registrar = MigrationRegistrar.forOptions(Map.of());
        registrar.register(MigrationFixtures.entity(COMPANY, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, POOLED));
        registrar.register(MigrationFixtures.entity(LABEL, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, 1));
        registrar.register(MigrationFixtures.entity(LABEL, NAME), anyType(), drawingFrom(SHARED_SEQUENCE, POOLED));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        registrar.writeIfNotEmpty(environment);

        // Assert
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static RelationalMapping drawingFrom(final String sequence, final long increment) {

        return new RelationalMapping(List.of(), List.of(), Map.of(), List.of(),
            List.of(new RelationalMapping.Sequence(sequence, increment)));
    }
}
