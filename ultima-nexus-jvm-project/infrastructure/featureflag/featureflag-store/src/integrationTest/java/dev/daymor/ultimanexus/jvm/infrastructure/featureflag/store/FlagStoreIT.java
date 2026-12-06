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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactories;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving both flag stores read and write the
 * same override table on a real PostgreSQL database.
 *
 * <p>
 * What a mock cannot show: that the upsert is accepted, replaces the earlier
 * state of a flag, and that a blocking and a reactive store see each other's
 * writes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagStoreIT {

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The flag most tests override. */
    private static final String FLAG = "ai-tagging";

    /** A second flag. */
    private static final String OTHER = "semantic-search";

    /** How long a blocking read of a publisher may take. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /** The blocking store under test. */
    private JdbcFlagStore jdbc;

    /** The reactive store under test, on the same database. */
    private R2dbcFlagStore r2dbc;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void emptyTheTable() {

        final DriverManagerDataSource dataSource
            = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        final JdbcClient client = JdbcClient.create(dataSource);
        jdbc = new JdbcFlagStore(client);
        jdbc.createTable();
        client.sql("DELETE FROM feature_flag_override").update();
        r2dbc = new R2dbcFlagStore(DatabaseClient.create(ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName())));
    }

    @Test
    void shouldReturnNothingWhenNoFlagIsOverridden() {

        assertThat(jdbc.overrides()).isEmpty();
    }

    @Test
    void shouldReplaceTheEarlierStateWhenTheSameFlagIsSetTwice() {

        jdbc.set(new FlagOverride(FLAG, false));
        jdbc.set(new FlagOverride(FLAG, true));

        assertThat(jdbc.overrides()).containsExactly(Map.entry(FLAG, true));
    }

    @Test
    void shouldRestoreTheDefaultWhenTheOverrideIsCleared() {

        jdbc.set(new FlagOverride(FLAG, false));
        jdbc.set(new FlagOverride(OTHER, true));
        jdbc.clear(FLAG);

        assertThat(jdbc.overrides()).containsExactly(Map.entry(OTHER, true));
    }

    @Test
    void shouldShowTheReactiveStoreTheBlockingStoresWrites() {

        jdbc.set(new FlagOverride(FLAG, false));

        assertThat(read(r2dbc.overrides())).containsExactly(Map.entry(FLAG, false));
    }

    @Test
    void shouldShowTheBlockingStoreTheReactiveStoresWrites() {

        await(r2dbc.set(new FlagOverride(FLAG, true)));
        await(r2dbc.set(new FlagOverride(OTHER, false)));
        await(r2dbc.clear(OTHER));

        assertThat(jdbc.overrides()).containsExactly(Map.entry(FLAG, true));
    }

    private static Map<String, Boolean> read(final Flow.Publisher<Map<String, Boolean>> publisher) {

        return Objects.requireNonNull(Mono.from(ReactorFlow.toFlux(publisher)).block(READ_TIMEOUT));
    }

    private static void await(final Flow.Publisher<Void> publisher) {

        Mono.from(ReactorFlow.toFlux(publisher)).block(READ_TIMEOUT);
    }
}
