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

import javax.sql.DataSource;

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
 * End-to-end functional test of a retired table: {@code migrations.lock} records {@code legacy_ticket} as created
 * and as dropped, no entity maps it any more, and the build still passes the lock check. The generated
 * {@code V072__drop_legacy_ticket.sql} is applied by Flyway and the table does not exist afterwards.
 *
 * <p>
 * This stays hand-written: it asserts an application-wide fact about the migration history, in the same dedicated
 * {@code migration-flyway} profile as {@link MigrationFlywayFT}.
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
class MigrationRetirementFT {

    /** Direct database access for the schema assertions. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldApplyTheDropOfRetiredTableAndLeaveNoTableBehind() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        final Integer dropped = jdbc.queryForObject(
            "SELECT count(*) FROM flyway_schema_history WHERE description = 'drop legacy ticket' AND success = true",
            Integer.class);
        final String table = jdbc.queryForObject("SELECT to_regclass('legacy_ticket')::text", String.class);

        assertThat(dropped).as("Flyway applied the generated drop script").isEqualTo(1);
        assertThat(table).as("the retired table").isNull();
    }
}
