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

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MigrationWriter} under a migration lock: a recorded table's creation keeps its recorded
 * content, what an entity gains is added by a script of its own, and a change no addition expresses is refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationLockedWriterTest {

    /** The entity whose table the tests evolve. */
    private static final String COMPANY = "Company";

    /** The entity referencing the company. */
    private static final String DEPARTMENT = "Department";

    /** The creation of the company table. */
    private static final String COMPANY_CREATION = MigrationWriter.FLYWAY_DIR + "/V001__create_companys.sql";

    /** The first script adding to the company table. */
    private static final String COMPANY_ALTERATION = MigrationWriter.FLYWAY_DIR + "/V002__alter_companys.sql";

    /** The lock line recording the company table with its name column only. */
    private static final String COMPANY_LINE
        = "001 create_companys id uuid not null, name varchar not null, " + "PRIMARY KEY (id)";

    /** The name of the lock file a build wrote, read back by the next one. */
    private static final String UPDATED_LOCK = "updated.lock";

    /** The field referencing the company. */
    private static final String COMPANY_FIELD = "company";

    /** The lock line recording the nickname column added to the company table. */
    private static final String NICKNAME_ALTERATION = "002 alter_companys nickname varchar";

    /** The refusal of a company table that lost the nickname column. */
    private static final String REMOVED_NICKNAME
        = "Entity Company no longer maps the column 'nickname varchar' of table companys";

    /** The name of the unique constraint over the company's name. */
    private static final String UNIQUE_NAME = "uk_company_name";

    /** The name of a lock file. */
    private static final String LOCK_FILE = "migrations.lock";

    /** The type of a text field. */
    private static final TypeName STRING = TypeName.get(String.class);

    /** The field every company has. */
    private static final String NAME = "name";

    /** The field a company gains. */
    private static final String NICKNAME = "nickname";

    /** The mapping of a backend adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    @Test
    void shouldKeepRecordedCreationAndAddNewColumnInScriptOfItsOwn(@TempDir final Path directory) throws IOException {

        final String recordedCreation = unlocked(plainCompany()).get(COMPANY_CREATION);
        final Path lock = lock(directory, COMPANY_LINE);

        final Outcome outcome = write(lock, MigrationProvider.FLYWAY, companyWithNickname());

        assertThat(outcome.written()).containsEntry(COMPANY_CREATION, recordedCreation)
            .containsEntry(COMPANY_ALTERATION, "ALTER TABLE companys ADD COLUMN nickname varchar;\n");
        assertThat(lockOf(outcome)).endsWith(COMPANY_LINE + "\n002 alter_companys nickname varchar\n");
        assertThat(outcome.refusals()).isEmpty();
    }

    @Test
    void shouldRenderTheSameScriptsAgainFromTheUpdatedLock(@TempDir final Path directory) throws IOException {

        final Outcome first = write(lock(directory, COMPANY_LINE), MigrationProvider.FLYWAY, companyWithNickname());
        final Path updated = Files.writeString(directory.resolve(UPDATED_LOCK), lockOf(first));

        final Outcome second = write(updated, MigrationProvider.FLYWAY, companyWithNickname());

        assertThat(second.written()).isEqualTo(first.written());
    }

    @Test
    void shouldCreateNewReferenceColumnBeforeItsForeignKey(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE,
            "002 create_departments id uuid not null, name varchar not null, PRIMARY KEY (id)");

        final Outcome outcome
            = write(lock, MigrationProvider.FLYWAY, plainCompany(), MigrationFixtures.withProperties(DEPARTMENT,
                MigrationFixtures.required(NAME, STRING), MigrationFixtures.optionalReference(COMPANY_FIELD, COMPANY)));

        final Map<String, String> written = outcome.written();
        assertThat(written.get(MigrationWriter.FLYWAY_DIR + "/V003__alter_departments.sql"))
            .startsWith("ALTER TABLE departments ADD COLUMN company_id uuid;\n")
            .contains("CREATE INDEX");
        assertThat(written.get(MigrationWriter.FLYWAY_DIR + "/V004__add_foreign_keys.sql"))
            .contains("ADD CONSTRAINT fk_departments_company_id FOREIGN KEY (company_id) REFERENCES companys (id)");
    }

    @Test
    void shouldAddComputedColumnInsideJooqIgnoreMarkers(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE);
        final SpecialColumn searchVector = new SpecialColumn("searchVector",
            "tsvector GENERATED ALWAYS AS (to_tsvector('english', coalesce(name, ''))) STORED", true);

        final Outcome outcome = writeWith(lock, MigrationProvider.FLYWAY, plainCompany(),
            RelationalMapping.of(List.of(searchVector), List.of()));

        assertThat(outcome.written()).containsEntry(COMPANY_ALTERATION,
            "-- [jooq ignore start]\nALTER TABLE companys ADD COLUMN search_vector tsvector GENERATED ALWAYS AS "
                + "(to_tsvector('english', coalesce(name, ''))) STORED;\n-- [jooq ignore stop]\n");
        assertThat(lockOf(outcome)).endsWith("002 alter_companys search_vector tsvector GENERATED ALWAYS AS "
            + "(to_tsvector('english', coalesce(name, ''))) STORED\n");
    }

    @Test
    void shouldAddVersionColumnWithDefaultToExistingTableInFlyway(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE);

        final Outcome outcome = writeWith(lock, MigrationProvider.FLYWAY, plainCompany(), versionedMapping());

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsEntry(COMPANY_ALTERATION,
            "ALTER TABLE companys ADD COLUMN version bigint default 0 not null;\n");
        assertThat(lockOf(outcome)).endsWith("002 alter_companys version bigint not null\n");
    }

    @Test
    void shouldAddVersionColumnWithDefaultToExistingTableInLiquibase(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE);

        final Outcome outcome = writeWith(lock, MigrationProvider.LIQUIBASE, plainCompany(), versionedMapping());

        assertThat(outcome.refusals()).isEmpty();
        assertThat(
            outcome.written().get(MigrationWriter.LIQUIBASE_DIR + "/" + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME))
            .contains("ALTER TABLE companys ADD COLUMN version bigint default 0 not null;");
    }

    @Test
    void shouldRenderTheSameScriptsAgainAfterAddingVersionColumnWithDefault(@TempDir final Path directory)
        throws IOException {

        final Outcome first
            = writeWith(lock(directory, COMPANY_LINE), MigrationProvider.FLYWAY, plainCompany(), versionedMapping());
        final Path updated = Files.writeString(directory.resolve(UPDATED_LOCK), lockOf(first));

        final Outcome second = writeWith(updated, MigrationProvider.FLYWAY, plainCompany(), versionedMapping());

        assertThat(second.refusals()).isEmpty();
        assertThat(second.written()).isEqualTo(first.written());
    }

    private static RelationalMapping versionedMapping() {

        return RelationalMapping.of(List.of(new SpecialColumn("version", "bigint", false, "0")), List.of());
    }

    @Test
    void shouldKeepLiquibaseCreationAndAddChangesetOfItsOwn(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE);

        final Outcome outcome = write(lock, MigrationProvider.LIQUIBASE, companyWithNickname());

        assertThat(
            outcome.written().get(MigrationWriter.LIQUIBASE_DIR + "/" + LiquibaseChangelogEmitter.CHANGELOG_FILE_NAME))
            .isEqualTo("--liquibase formatted sql\n\n--changeset ultima-nexus:companys\nCREATE TABLE companys (\n"
                + "  id uuid not null,\n  name varchar not null,\n  PRIMARY KEY (id)\n);\n\n"
                + "--changeset ultima-nexus:alter_companys_002\nALTER TABLE companys ADD COLUMN nickname varchar;\n\n");
    }

    @Test
    void shouldGiveLiquibaseTableItsOwnLockLine(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(directory.resolve(LOCK_FILE), MigrationProvider.LIQUIBASE, plainCompany());

        assertThat(lockOf(outcome)).endsWith(COMPANY_LINE + "\n");
    }

    private static EntityMetadata departmentReferencingCompany() {

        return MigrationFixtures.withProperties(DEPARTMENT, MigrationFixtures.required(NAME, STRING),
            MigrationFixtures.optionalReference(COMPANY_FIELD, COMPANY));
    }

    private static EntityMetadata plainCompany() {

        return MigrationFixtures.withProperties(COMPANY, MigrationFixtures.required(NAME, STRING));
    }

    private static EntityMetadata companyWithNickname() {

        return MigrationFixtures.withProperties(COMPANY, MigrationFixtures.required(NAME, STRING),
            MigrationFixtures.optional(NICKNAME, STRING));
    }

    private static Path lock(final Path directory, final String... lines) throws IOException {

        return Files.write(directory.resolve(LOCK_FILE), List.of(lines), StandardCharsets.UTF_8);
    }

    private static Map<String, String> unlocked(final EntityMetadata entity) {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(entity, MigrationDirective.defaults(), NO_MAPPING);
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        writer.writeIfNotEmpty(environment);
        return environment.recorded().writtenResources();
    }

    private static Outcome write(final Path lock, final MigrationProvider provider, final EntityMetadata... entities) {

        final MigrationWriter writer = new MigrationWriter(provider);

        for (final EntityMetadata entity: entities) {

            writer.addEntity(entity, MigrationDirective.defaults(), NO_MAPPING);
        }
        return flush(writer, lock);
    }

    private static Outcome writeWith(
        final Path lock, final MigrationProvider provider, final EntityMetadata entity,
        final RelationalMapping mapping) {

        final MigrationWriter writer = new MigrationWriter(provider);
        writer.addEntity(entity, MigrationDirective.defaults(), mapping);
        return flush(writer, lock);
    }

    private static Outcome flush(final MigrationWriter writer, final Path lock) {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(MigrationLock.OPTION, lock.toString()).build();
        writer.writeIfNotEmpty(environment);
        return new Outcome(environment.recorded().writtenResources(), writer.refusals());
    }

    private static List<MigrationRefusal> refusalsOf(final Outcome outcome) {

        return outcome.refusals();
    }

    private static String lockOf(final Outcome outcome) {

        return outcome.written().get(MigrationLock.RESOURCE);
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

    /** Changes no addition expresses are refused, and what a lock records about foreign keys is kept. */
    @Nested
    class Refusals {

        @Test
        void shouldRefuseRemovedColumn(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, COMPANY_LINE, NICKNAME_ALTERATION);

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY, plainCompany());

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.entity()).isEqualTo(COMPANY))
                .satisfies(refusal -> assertThat(refusal.message()).contains(REMOVED_NICKNAME).contains("Restore it"));
        }

        @Test
        void shouldRefuseChangedNullability(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, "001 create_companys id uuid not null, name varchar, PRIMARY KEY (id)");

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY, plainCompany());

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message()).contains(
                    "Entity Company changes the column 'name varchar' of table companys to 'name varchar not null'"));
        }

        @Test
        void shouldRefuseNewRequiredColumnAndAddNothing(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, COMPANY_LINE);

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY, MigrationFixtures.withProperties(COMPANY,
                MigrationFixtures.required(NAME, STRING), MigrationFixtures.required("code", STRING)));

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message())
                    .contains("adds the required column 'code varchar not null' to the existing table companys")
                    .contains("Make the new field nullable"));
            assertThat(outcome.written()).doesNotContainKey(COMPANY_ALTERATION);
            assertThat(lockOf(outcome)).endsWith(COMPANY_LINE + "\n");
        }

        @Test
        void shouldRefuseChangedColumnType(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, COMPANY_LINE);

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY,
                MigrationFixtures.withProperties(COMPANY, MigrationFixtures.required(NAME, TypeName.INT)));

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message())
                    .contains("changes the column 'name varchar not null' of table companys to 'name integer not null'")
                    .contains("add a new field"));
        }

        @Test
        void shouldRefusePrimaryKeyAddedToRecordedTable(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, "001 create_companys id uuid not null, name varchar not null");

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY, plainCompany());

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message())
                    .contains("adds the primary key 'PRIMARY KEY (id)' to the existing table companys")
                    .contains("part of its creation"));
        }

        @Test
        void shouldRefuseRenamedFieldThroughItsRemovedColumnAndAddNothing(@TempDir final Path directory)
            throws IOException {

            final Path lock = lock(directory, COMPANY_LINE);

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY,
                MigrationFixtures.withProperties(COMPANY, MigrationFixtures.optional("title", STRING)));

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message())
                    .contains("no longer maps the column 'name varchar not null' of table companys"));
            assertThat(outcome.written()).doesNotContainKey(COMPANY_ALTERATION);
        }

        @Test
        void shouldRefuseRemovedColumnOfLiquibaseTable(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, COMPANY_LINE, NICKNAME_ALTERATION);

            final Outcome outcome = write(lock, MigrationProvider.LIQUIBASE, plainCompany());

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.message()).contains(REMOVED_NICKNAME));
        }

        @Test
        void shouldRefuseNewUniqueConstraintOnRecordedTableAndAddNothing(@TempDir final Path directory)
            throws IOException {

            final Path lock = lock(directory, COMPANY_LINE);

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY,
                MigrationFixtures.withUniqueConstraint(COMPANY,
                    new PersistenceConfig.UniqueConstraintDefinition(UNIQUE_NAME, List.of(NAME)),
                    MigrationFixtures.required(NAME, STRING)));

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(
                    refusal -> assertThat(refusal.message())
                        .contains(
                            "adds the constraint 'CONSTRAINT uk_company_name UNIQUE (name)' to the existing table "
                                + "companys")
                        .contains("fails when an existing row violates it"));
            assertThat(outcome.written()).doesNotContainKey(COMPANY_ALTERATION);
        }

        @Test
        void shouldAllowUniqueConstraintInCreationOfNewTable(@TempDir final Path directory) {

            final Outcome outcome = write(directory.resolve(LOCK_FILE), MigrationProvider.FLYWAY,
                MigrationFixtures.withUniqueConstraint(COMPANY,
                    new PersistenceConfig.UniqueConstraintDefinition(UNIQUE_NAME, List.of(NAME)),
                    MigrationFixtures.required(NAME, STRING)));

            assertThat(outcome.refusals()).isEmpty();
            assertThat(outcome.written().get(COMPANY_CREATION))
                .contains("CONSTRAINT " + UNIQUE_NAME + " UNIQUE (name)");
        }

        @Test
        void shouldRefuseTableTheLockRecordsAndNoEntityMapsAnyMore(@TempDir final Path directory) throws IOException {

            final Path lock = lock(directory, COMPANY_LINE, "002 create_departments id uuid not null, PRIMARY KEY (id)",
                "003 alter_departments rating integer");

            final Outcome outcome = write(lock, MigrationProvider.FLYWAY, plainCompany());

            assertThat(refusalsOf(outcome)).singleElement()
                .satisfies(refusal -> assertThat(refusal.entity()).isEqualTo(MigrationRefusal.LOCK))
                .satisfies(
                    refusal -> assertThat(refusal.message()).contains("No entity maps table departments any more")
                        .contains("migrations.lock records it as already created")
                        .contains("list the table in the 'ultimanexus.migration.retired' processor option"));
        }

        @Test
        void shouldRecordForeignKeyDefinitionAndKeepItAcrossBuilds(@TempDir final Path directory) throws IOException {

            final Outcome first = write(directory.resolve(LOCK_FILE), MigrationProvider.FLYWAY, plainCompany(),
                departmentReferencingCompany());
            final Path updated = Files.writeString(directory.resolve(UPDATED_LOCK), lockOf(first));

            final Outcome second
                = write(updated, MigrationProvider.FLYWAY, plainCompany(), departmentReferencingCompany());

            assertThat(lockOf(first)).contains("add_foreign_keys fk_departments_company_id FOREIGN KEY (company_id) "
                + "REFERENCES companys (id) ON DELETE");
            assertThat(second.written()).isEqualTo(first.written());
            assertThat(second.refusals()).isEmpty();
        }

        @Test
        void shouldRefuseForeignKeyWhoseDefinitionChangedUnderTheSameName(@TempDir final Path directory)
            throws IOException {

            final Outcome first = write(directory.resolve(LOCK_FILE), MigrationProvider.FLYWAY, plainCompany(),
                departmentReferencingCompany());
            final String changed = lockOf(first).replace("REFERENCES companys (id)", "REFERENCES companys (code)");
            final Path updated = Files.writeString(directory.resolve(UPDATED_LOCK), changed);

            final Outcome second
                = write(updated, MigrationProvider.FLYWAY, plainCompany(), departmentReferencingCompany());

            assertThat(refusalsOf(second)).singleElement()
                .satisfies(refusal -> assertThat(refusal.entity()).isEqualTo(DEPARTMENT))
                .satisfies(refusal -> assertThat(refusal.message())
                    .contains("now defines the foreign key "
                        + "'fk_departments_company_id FOREIGN KEY (company_id) REFERENCES companys (id)")
                    .contains(
                        "records 'fk_departments_company_id FOREIGN KEY (company_id) REFERENCES companys (code)"));
        }
    }
}
