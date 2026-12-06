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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for retiring a table under a migration lock: a table listed in the retired option and mapped by no
 * entity is dropped by a script of its own, recorded once, and every other table the lock records without an
 * entity is still refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationRetirementTest {

    /** The lock line recording the company table. */
    private static final String COMPANY_LINE
        = "001 create_companys id uuid not null, name varchar not null, PRIMARY KEY (id)";

    /** The lock line recording the table the tests retire. */
    private static final String DEPARTMENT_LINE = "002 create_departments id uuid not null, PRIMARY KEY (id)";

    /** The script dropping the retired table. */
    private static final String DROP_SCRIPT = MigrationWriter.FLYWAY_DIR + "/V003__drop_departments.sql";

    /** The lock line recording the drop. */
    private static final String DROP_LINE = "003 drop_departments DROP TABLE IF EXISTS departments CASCADE";

    /** The retired table. */
    private static final String RETIRED = "departments";

    /** A mapping adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    /** The field every entity has. */
    private static final String NAME = "name";

    /** The type of a text field. */
    private static final TypeName STRING = TypeName.get(String.class);

    @Test
    void shouldDropRetiredTableAndRecordItInTheLock(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE, DEPARTMENT_LINE);

        final Outcome outcome = write(lock, RETIRED, MigrationProvider.FLYWAY, company());

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsEntry(DROP_SCRIPT, "DROP TABLE IF EXISTS departments CASCADE;\n")
            .doesNotContainKey(MigrationWriter.FLYWAY_DIR + "/V002__create_departments.sql");
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).contains(DEPARTMENT_LINE + "\n" + DROP_LINE + "\n");
    }

    @Test
    void shouldRenderTheSameScriptsAgainWhenTheOptionIsGoneFromTheNextBuild(@TempDir final Path directory)
        throws IOException {

        final Outcome first
            = write(lock(directory, COMPANY_LINE, DEPARTMENT_LINE), RETIRED, MigrationProvider.FLYWAY, company());
        final Path updated
            = Files.writeString(directory.resolve("updated.lock"), first.written().get(MigrationLock.RESOURCE));

        final Outcome second = write(updated, "", MigrationProvider.FLYWAY, company());

        assertThat(second.refusals()).isEmpty();
        assertThat(second.written()).isEqualTo(first.written());
    }

    @Test
    void shouldKeepRefusingUnmappedTableWhenNothingRetiresIt(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE, DEPARTMENT_LINE), "", MigrationProvider.FLYWAY, company());

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains("No entity maps table departments any more"));
        assertThat(outcome.written()).doesNotContainKey(DROP_SCRIPT);
    }

    @Test
    void shouldRefuseRetiringTableAnEntityStillMaps(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(lock(directory, COMPANY_LINE), "companys", MigrationProvider.FLYWAY, company());

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains("entity Company still maps it"));
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).doesNotContain("drop_");
    }

    @Test
    void shouldRefuseRetiringTableTheLockDoesNotRecord(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(lock(directory, COMPANY_LINE), "typo", MigrationProvider.FLYWAY, company());

        assertThat(outcome.refusals()).singleElement()
            .satisfies(refusal -> assertThat(refusal.message()).contains("records no migration for it"));
    }

    @Test
    void shouldRefuseRetiringTableWithRecordedForeignKey(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE, DEPARTMENT_LINE,
            "003 add_foreign_keys fk_departments_company_id FOREIGN KEY (company_id) REFERENCES companys (id)");

        final Outcome outcome = write(lock, RETIRED, MigrationProvider.FLYWAY, company());

        assertThat(outcome.refusals()).anySatisfy(refusal -> assertThat(refusal.message()).contains("cannot be retired")
            .contains("fk_departments_company_id"));
        assertThat(outcome.written()).doesNotContainKey(DROP_SCRIPT);
    }

    @Test
    void shouldRefuseEntityMappingTableTheLockRecordsAsDropped(@TempDir final Path directory) throws IOException {

        final Path lock = lock(directory, COMPANY_LINE, DEPARTMENT_LINE, DROP_LINE);

        final Outcome outcome = write(lock, "", MigrationProvider.FLYWAY, company(), department());

        assertThat(outcome.refusals())
            .anySatisfy(refusal -> assertThat(refusal.message()).contains("maps table departments")
                .contains("records as dropped by version 003"));
    }

    @Test
    void shouldDropSchemaQualifiedTableAsWritten(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(lock(directory, COMPANY_LINE, DEPARTMENT_LINE), "billing.departments",
            MigrationProvider.FLYWAY, company());

        assertThat(outcome.written()).containsEntry(DROP_SCRIPT, "DROP TABLE IF EXISTS billing.departments CASCADE;\n");
    }

    @Test
    void shouldDropRetiredTableInTheLiquibaseChangelogWhenLiquibaseIsTheDefault(@TempDir final Path directory)
        throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE, DEPARTMENT_LINE), RETIRED, MigrationProvider.LIQUIBASE, company());

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written().get(MigrationWriter.LIQUIBASE_DIR + "/db.changelog-master.sql"))
            .contains("--changeset ultima-nexus:drop_departments")
            .contains("DROP TABLE IF EXISTS departments CASCADE;");
    }

    private static EntityMetadata company() {

        return MigrationFixtures.withProperties("Company", MigrationFixtures.required(NAME, STRING));
    }

    private static EntityMetadata department() {

        return MigrationFixtures.withProperties("Department", MigrationFixtures.required(NAME, STRING));
    }

    private static Path lock(final Path directory, final String... lines) throws IOException {

        return Files.write(directory.resolve("migrations.lock"), List.of(lines), StandardCharsets.UTF_8);
    }

    private static Outcome write(
        final Path lock, final String retired, final MigrationProvider provider, final EntityMetadata... entities) {

        final MigrationWriter writer = new MigrationWriter(provider);

        for (final EntityMetadata entity: entities) {

            writer.addEntity(entity, MigrationDirective.defaults(), NO_MAPPING);
        }
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withOption(MigrationLock.OPTION, lock.toString())
            .withOption(MigrationLock.RETIRED_OPTION, retired)
            .build();
        writer.writeIfNotEmpty(environment);
        return new Outcome(environment.recorded().writtenResources(), writer.refusals());
    }

    private record Outcome(Map<String, String> written, List<MigrationRefusal> refusals) {}
}
