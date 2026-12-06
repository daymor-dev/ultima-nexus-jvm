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
 * End-to-end functional test of a retired column: {@code migrations.lock} records {@code product.legacy_code} as
 * added and as retired, {@link Product} no longer maps it and declares it retired, and the build still passes the
 * lock check. Flyway applies the creation, the addition that added the column, and the generated retirement, whose
 * guard finds no row holding data; the column does not exist afterwards.
 *
 * <p>
 * This stays hand-written: it asserts an application-wide fact about the migration history, in the same dedicated
 * {@code migration-flyway} profile as {@link MigrationRetirementFT}.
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
class MigrationColumnRetirementFT {

    /** Direct database access for the schema assertions. */
    @Autowired
    private DataSource dataSource;

    @Test
    void shouldApplyTheGuardedDropOfTheRetiredColumnAndLeaveNoColumnBehind() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        final Integer retired = jdbc.queryForObject(
            "SELECT count(*) FROM flyway_schema_history WHERE description = 'retire product' AND success = true",
            Integer.class);
        final Integer columns = jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
            + "WHERE table_name = 'product' AND column_name = 'legacy_code'", Integer.class);

        assertThat(retired).as("Flyway applied the generated retirement script").isEqualTo(1);
        assertThat(columns).as("the retired column").isZero();
    }
}
