/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the {@code @Expires} retention purge on the reactive stack, against a real
 * PostgreSQL database.
 *
 * <p>
 * The purge is declared once, on {@code LoginAttempt}; the environment retunes it here by the schedule's name: a
 * one-hour retention, two rows per batch and two batches per run, and a cadence that never fires on its own so
 * each test starts the run it observes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
// Nothing here is secured over HTTP, so the filter chain has no rule to enforce.
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false",
    // A cadence that never comes due during a test: only the explicit runs below purge.
    "ultima-nexus.schedule.tasks.login-attempt-expiry.cron=0 0 0 1 1 *",
    "ultima-nexus.schedule.tasks.login-attempt-expiry.retention=PT1H",
    "ultima-nexus.schedule.tasks.login-attempt-expiry.batch-size=2",
    "ultima-nexus.schedule.tasks.login-attempt-expiry.max-batches=2"
})
@ActiveProfiles("test")
class LoginAttemptExpiryFT {

    /** The name the purge is registered under. */
    private static final String PURGE = "login-attempt-expiry";

    /** The most rows one run deletes: two batches of two. */
    private static final int RUN_LIMIT = 4;

    /** How many expired rows the bounded-run test stores. */
    private static final int EXPIRED_ROWS = 10;

    /** Past the one-hour retention. */
    private static final Duration PAST_RETENTION = Duration.ofHours(2);

    /** Inside the one-hour retention. */
    private static final Duration WITHIN_RETENTION = Duration.ofMinutes(30);

    /** Stores one attempt. */
    private static final String INSERT
        = "INSERT INTO login_attempt (id, address, attempted_at) VALUES (:id, :address, :at)";

    /** Counts the stored attempts of one address. */
    private static final String COUNT_OF = "SELECT count(*) AS n FROM login_attempt WHERE address = :address";

    /** The address of the attempts past their retention. */
    private static final String OLD = "old";

    /** The address of the attempt the first test expects deleted. */
    private static final String EXPIRED = "expired";

    /** The bind name of an address. */
    private static final String ADDRESS = "address";

    /** The column the counts answer in. */
    private static final String COUNT_COLUMN = "n";

    /** The address of the attempts that must survive. */
    private static final String KEPT = "kept";

    /** The scheduling port the generated registrar registered the purge on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    /** Reads and writes the stored attempts directly, as the purge does. */
    @Autowired
    private DatabaseClient databaseClient;

    @BeforeEach
    void emptyTheTable() {

        databaseClient.sql("DELETE FROM login_attempt").fetch().rowsUpdated().block();
    }

    @Test
    void shouldNeverDeleteAnAttemptThatIsStillWithinItsRetention() {

        store(KEPT, Instant.now());
        store(KEPT, Instant.now().minus(WITHIN_RETENTION));
        store(EXPIRED, Instant.now().minus(PAST_RETENTION));

        final ScheduleRun run = runPurge();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(count(KEPT)).isEqualTo(2);
        assertThat(count(EXPIRED)).isZero();
    }

    @Test
    void shouldDeleteAtMostOneRunLimitPerRunAndWorkTheBacklogOffOverSeveralRuns() {

        IntStream.range(0, EXPIRED_ROWS).forEach(i -> store(OLD, Instant.now().minus(PAST_RETENTION)));
        store(KEPT, Instant.now());

        runPurge();
        assertThat(count(OLD)).isEqualTo(EXPIRED_ROWS - RUN_LIMIT);

        runPurge();
        assertThat(count(OLD)).isEqualTo(EXPIRED_ROWS - 2 * RUN_LIMIT);

        runPurge();
        assertThat(count(OLD)).isZero();
        assertThat(count(KEPT)).isEqualTo(1);
    }

    private ScheduleRun runPurge() {

        return scheduledTaskPort.runNowAsync(PURGE).toCompletableFuture().join().orElseThrow();
    }

    private void store(final String address, final Instant at) {

        databaseClient.sql(INSERT)
            .bind("id", UUID.randomUUID())
            .bind(ADDRESS, address)
            .bind("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .block();
    }

    private long count(final String address) {

        return number(databaseClient.sql(COUNT_OF).bind(ADDRESS, address).fetch().one().block());
    }

    private static long number(final Map<String, Object> row) {

        assertThat(row).isNotNull();
        return ((Number) row.get(COUNT_COLUMN)).longValue();
    }
}
