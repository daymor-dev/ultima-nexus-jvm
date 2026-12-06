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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of adopting {@code versioned = true} on a table that already holds rows: {@link Ledger}
 * was created without a {@code version} column, and the generated alteration adds it with a default of {@code 0}.
 * The test applies the generated scripts up to the table's creation in a schema of its own, inserts a row, applies
 * the rest, and reads the row back with the filled column.
 *
 * <p>
 * This stays hand-written: it migrates a database in two steps with data in between, which the application's own
 * start-up migration, run once, cannot express.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("migration-flyway")
class MigrationVersionAdoptionFT {

    /** The schema the two-step migration runs in. */
    private static final String SCHEMA = "adoption";

    /** Where the generated Flyway scripts live. */
    private static final String LOCATION = "classpath:/META-INF/db/migration";

    /** The version of the script creating the ledger table. */
    private static final String LEDGER_CREATION = "033";

    /** Direct database access for the schema assertions. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldFillExistingRowsWithZeroWhenVersionedIsAdopted() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE SCHEMA " + SCHEMA);
        final UUID id = UUID.randomUUID();
        final Flyway upToCreation = Flyway.configure()
            .dataSource(dataSource)
            .schemas(SCHEMA)
            .locations(LOCATION)
            .target(LEDGER_CREATION)
            .load();
        upToCreation.migrate();
        jdbc.update("INSERT INTO " + SCHEMA + ".ledger (id, reference) VALUES (?, 'REF-1')", id);

        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations(LOCATION).load().migrate();

        final Long version
            = jdbc.queryForObject("SELECT version FROM " + SCHEMA + ".ledger WHERE id = ?", Long.class, id);
        assertThat(version).as("the version of a row that existed before the column").isZero();
    }
}
