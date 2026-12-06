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
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for retiring a column under a migration lock: a column an entity declares retired and no longer maps is
 * dropped by a script of its own behind a guard on its data, recorded once in the lock, and every other removal of
 * a recorded column is still refused.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationColumnRetirementTest {

    /** The lock line recording the company table with the column the tests retire. */
    private static final String COMPANY_LINE
        = "001 create_companys id uuid not null, name varchar not null, shared boolean not null, PRIMARY KEY (id)";

    /** The statement dropping the retired column. */
    private static final String DROP_SHARED = "ALTER TABLE companys DROP COLUMN IF EXISTS shared;";

    /** The word opening a retirement line in the lock. */
    private static final String RETIRE_WORD = "retire_";

    /** The column the tests retire. */
    private static final String SHARED = "shared";

    /** The condition proving the retired column's data was migrated. */
    private static final String CLEARED = "shared = false";

    /** The script dropping the retired column. */
    private static final String RETIRE_SCRIPT = MigrationWriter.FLYWAY_DIR + "/V002__retire_companys.sql";

    /** The script creating the table, which keeps the retired column. */
    private static final String CREATE_SCRIPT = MigrationWriter.FLYWAY_DIR + "/V001__create_companys.sql";

    /** The lock line recording the retirement. */
    private static final String RETIRE_LINE = "002 retire_companys shared WHEN shared = false";

    /** A mapping adding nothing beyond the declared columns. */
    private static final RelationalMapping NO_MAPPING = RelationalMapping.of(List.of(), List.of());

    /** The field every entity has. */
    private static final String NAME = "name";

    /** The type of a text field. */
    private static final TypeName STRING = TypeName.get(String.class);

    /** The type of a flag. */
    private static final TypeName FLAG = TypeName.BOOLEAN;

    @Test
    void shouldDropTheRetiredColumnBehindGuardAndRecordItInLock(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE), retiring(SHARED, CLEARED), MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written().get(RETIRE_SCRIPT))
            .contains("IF EXISTS (SELECT 1 FROM companys WHERE (shared = false) IS NOT TRUE)")
            .contains("RAISE EXCEPTION USING MESSAGE")
            .contains("Column companys.shared still holds data")
            .contains(DROP_SHARED);
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).contains(COMPANY_LINE + "\n" + RETIRE_LINE + "\n");
    }

    @Test
    void shouldKeepTheRetiredColumnInTheCreationScriptByteForByte(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE), retiring(SHARED, CLEARED), MigrationProvider.FLYWAY);

        assertThat(outcome.written().get(CREATE_SCRIPT)).contains("shared boolean not null");
    }

    @Test
    void shouldAcceptTheRecordedRetirementWhetherOrNotTheDeclarationStays(@TempDir final Path directory)
        throws IOException {

        final Path recorded = lock(directory, COMPANY_LINE, RETIRE_LINE);

        final Outcome kept = write(recorded, retiring(SHARED, CLEARED), MigrationProvider.FLYWAY);
        final Outcome removed = write(recorded, company(MigrationDirective.defaults()), MigrationProvider.FLYWAY);

        assertThat(kept.refusals()).isEmpty();
        assertThat(removed.refusals()).isEmpty();
        assertThat(removed.written().get(RETIRE_SCRIPT)).contains("DROP COLUMN IF EXISTS shared;");
        assertThat(removed.written().get(MigrationLock.RESOURCE)).contains(RETIRE_LINE + "\n").doesNotContain("003 ");
    }

    @Test
    void shouldStillRefuseRemovedColumnNotDeclaredRetired(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE), company(MigrationDirective.defaults()), MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).singleElement()
            .extracting(MigrationRefusal::message)
            .asString()
            .contains("no longer maps the column 'shared boolean not null'");
        assertThat(outcome.written()).doesNotContainKey(RETIRE_SCRIPT);
    }

    @Test
    void shouldRefuseRetiringColumnTheEntityStillMaps(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(
                lock(directory, COMPANY_LINE), company(directive(SHARED, CLEARED),
                    MigrationFixtures.required(NAME, STRING), MigrationFixtures.required(SHARED, FLAG)),
                MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).singleElement()
            .extracting(MigrationRefusal::message)
            .asString()
            .contains("retires the column shared")
            .contains("still maps it");
    }

    @Test
    void shouldRefuseRetiringColumnTheLockDoesNotRecord(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE), retiring("sharde", "TRUE"), MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).extracting(MigrationRefusal::message)
            .anySatisfy(message -> assertThat(message).contains("records no such column"));
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).doesNotContain(RETIRE_WORD);
    }

    @Test
    void shouldRefuseRetiringColumnWithoutCondition(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(lock(directory, COMPANY_LINE), retiring(SHARED, " "), MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).extracting(MigrationRefusal::message)
            .anySatisfy(message -> assertThat(message).contains("needs a column name and an unusedWhen condition"));
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).doesNotContain(RETIRE_WORD);
    }

    @Test
    void shouldRefuseRetiringColumnRecordedIndexDependsOn(@TempDir final Path directory) throws IOException {

        final Outcome outcome
            = write(
                lock(directory,
                    COMPANY_LINE.replace(", PRIMARY KEY (id)",
                        ", PRIMARY KEY (id), INDEX idx_companys_shared (shared)")),
                retiring(SHARED, CLEARED), MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).extracting(MigrationRefusal::message)
            .anySatisfy(message -> assertThat(message).contains("INDEX idx_companys_shared (shared)")
                .contains("depends on it"));
    }

    @Test
    void shouldRefuseMappingDroppedColumnAgain(@TempDir final Path directory) throws IOException {

        final Outcome outcome = write(
            lock(directory, COMPANY_LINE, RETIRE_LINE), company(MigrationDirective.defaults(),
                MigrationFixtures.required(NAME, STRING), MigrationFixtures.required(SHARED, FLAG)),
            MigrationProvider.FLYWAY);

        assertThat(outcome.refusals()).extracting(MigrationRefusal::message)
            .anySatisfy(message -> assertThat(message).contains("maps the column shared")
                .contains("records as dropped by version 002"));
    }

    @Test
    void shouldRetireTheColumnInTheLiquibaseChangelogWithoutSplittingTheGuard(@TempDir final Path directory)
        throws IOException {

        final Outcome outcome
            = write(lock(directory, COMPANY_LINE), retiring(SHARED, CLEARED), MigrationProvider.LIQUIBASE);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written().get(MigrationWriter.LIQUIBASE_DIR + "/db.changelog-master.sql"))
            .contains("--changeset ultima-nexus:retire_companys_002 splitStatements:false")
            .contains(DROP_SHARED);
    }

    private static MigrationDirective directive(final String column, final String unusedWhen) {

        return new MigrationDirective(true, null, "", "", List.of(),
            List.of(new ColumnRetirementSpec(column, unusedWhen)));
    }

    private static Declared retiring(final String column, final String unusedWhen) {

        return company(directive(column, unusedWhen));
    }

    private static Declared company(final MigrationDirective directive) {

        return company(directive, MigrationFixtures.required(NAME, STRING));
    }

    private static Declared company(final MigrationDirective directive, final PropertyDescriptor... properties) {

        return new Declared(MigrationFixtures.withProperties("Company", properties), directive);
    }

    private static Path lock(final Path directory, final String... lines) throws IOException {

        return Files.write(directory.resolve("migrations.lock"), List.of(lines), StandardCharsets.UTF_8);
    }

    private static Outcome write(final Path lock, final Declared declared, final MigrationProvider provider) {

        final MigrationWriter writer = new MigrationWriter(provider);
        writer.addEntity(declared.entity(), declared.directive(), NO_MAPPING);
        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withOption(MigrationLock.OPTION, lock.toString()).build();
        writer.writeIfNotEmpty(environment);
        return new Outcome(environment.recorded().writtenResources(), writer.refusals());
    }

    private record Declared(EntityMetadata entity, MigrationDirective directive) {}

    private record Outcome(Map<String, String> written, List<MigrationRefusal> refusals) {}
}
