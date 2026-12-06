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
 * A table a shipped framework script created changes by a script of its own: a database already at
 * {@code create_account} gets the sign-in index next, and the checksum of {@code create_account} never moves.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MigrationFrameworkFollowUpTest {

    /** The checksum {@code create_account} has had since it shipped. */
    private static final String SHIPPED_CREATE
        = "sha256=26948df03f6069fc7a9b43b5230963e45b13110fd696b45b948cfeabed53ab16";

    /** The lock line recording the company table. */
    private static final String COMPANY_LINE
        = "001 create_companys id uuid not null, name varchar not null, PRIMARY KEY (id)";

    /** The lock line of a database that applied {@code create_account} only. */
    private static final String CREATED_LINE = "002 framework_create_account " + SHIPPED_CREATE;

    /** The Flyway script of the creating script. */
    private static final String CREATE_FILE = MigrationWriter.FLYWAY_DIR + "/V002__create_account.sql";

    /** The Flyway script of the follow-up. */
    private static final String INDEX_FILE = MigrationWriter.FLYWAY_DIR + "/V003__add_account_sign_in_index.sql";

    private static Outcome write(final Path lock) {

        final MigrationWriter writer = new MigrationWriter(MigrationProvider.FLYWAY);
        writer.addEntity(MigrationFixtures.entity("Company", "name"), MigrationDirective.defaults(),
            RelationalMapping.of(List.of(), List.of()));
        final FakeSourceEnvironment.Builder builder
            = FakeSourceEnvironment.builder().withOption(FrameworkTables.OPTION, FrameworkTables.ACCOUNT);

        if (lock != null) {

            builder.withOption(MigrationLock.OPTION, lock.toString());
        }
        final FakeSourceEnvironment environment = builder.build();
        writer.writeIfNotEmpty(environment);
        return new Outcome(environment.recorded().writtenResources(), writer.refusals());
    }

    @Test
    void shouldGiveDatabaseAtCreateAccountTheSignInIndexInScriptOfItsOwn(@TempDir final Path directory)
        throws IOException {

        final Path lock = Files.write(directory.resolve("migrations.lock"), List.of(COMPANY_LINE, CREATED_LINE),
            StandardCharsets.UTF_8);

        final Outcome outcome = write(lock);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsKeys(CREATE_FILE, INDEX_FILE);
        assertThat(outcome.written().get(INDEX_FILE))
            .contains("CREATE INDEX IF NOT EXISTS ix_account_sign_in_authenticated ON account_sign_in");
        assertThat(outcome.written().get(CREATE_FILE)).doesNotContain("ix_account_sign_in_authenticated");
        assertThat(outcome.written().get(MigrationLock.RESOURCE)).contains(CREATED_LINE)
            .contains("\n003 framework_add_account_sign_in_index sha256=");
    }

    @Test
    void shouldCreateAccountThenIndexInFreshChain() {

        final Outcome outcome = write(null);

        assertThat(outcome.refusals()).isEmpty();
        assertThat(outcome.written()).containsKeys(CREATE_FILE, INDEX_FILE);
    }

    private record Outcome(Map<String, String> written, List<MigrationRefusal> refusals) {}
}
