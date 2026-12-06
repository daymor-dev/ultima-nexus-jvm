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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves that two instances of a cluster do not both run the {@code @Expires} purge.
 *
 * <p>
 * The clock fires the purge every second, the way it reaches every instance at the same due moment. The cluster
 * lock is a lease store shared by the "instances", and the test plays the other instance by holding the lease: while
 * it does, the due runs are passed over as {@code NOT_OWNED} and the expired row stays; once it lets go, the next
 * due run claims the lease and deletes the row.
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
    "ultima-nexus.schedule.tasks.login-attempt-expiry.cron=* * * * * *",
    "ultima-nexus.schedule.tasks.login-attempt-expiry.retention=PT1H"
})
@ActiveProfiles("test")
class LoginAttemptExpiryLockFT {

    /** The name the purge is registered under. */
    private static final String PURGE = "login-attempt-expiry";

    /** How long the clock may take to reach the awaited state. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(30);

    /** How often the store is polled while waiting. */
    private static final Duration POLL = Duration.ofMillis(200);

    /** Past the one-hour retention. */
    private static final Duration PAST_RETENTION = Duration.ofHours(2);

    /** Stores one attempt. */
    private static final String INSERT
        = "INSERT INTO login_attempt (id, address, attempted_at) VALUES (:id, :address, :at)";

    /** Counts the stored attempts. */
    private static final String COUNT = "SELECT count(*) AS n FROM login_attempt";

    /** The scheduling port the generated registrar registered the purge on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    /** Reads and writes the stored attempts directly, as the purge does. */
    @Autowired
    private DatabaseClient databaseClient;

    /** The lease store shared by the "instances". */
    @Autowired
    private SharedLeases leases;

    @BeforeEach
    void emptyTheTable() {

        databaseClient.sql("DELETE FROM login_attempt").fetch().rowsUpdated().block();
    }

    @Test
    void shouldPassTheRunOverWhileAnotherInstanceHoldsTheLeaseAndRunOnceItLetsGo() {

        assertThat(leases.holdAsAnotherInstance(PURGE)).isTrue();
        final Instant stored = Instant.now();
        store(stored.minus(PAST_RETENTION));

        await().atMost(SETTLE_TIMEOUT)
            .pollInterval(POLL)
            .untilAsserted(() -> assertThat(scheduledTaskPort.lastRun(PURGE)).get().satisfies(run -> {

                assertThat(run.startedAt()).isAfter(stored);
                assertThat(run.outcome()).isEqualTo(ScheduleOutcome.NOT_OWNED);
            }));
        assertThat(total()).isEqualTo(1);

        leases.release(PURGE);

        await().atMost(SETTLE_TIMEOUT).pollInterval(POLL).untilAsserted(() -> assertThat(total()).isZero());
        assertThat(scheduledTaskPort.lastRun(PURGE)).get()
            .extracting(ScheduleRun::outcome)
            .isEqualTo(ScheduleOutcome.SUCCEEDED);
    }

    private void store(final Instant at) {

        databaseClient.sql(INSERT)
            .bind("id", UUID.randomUUID())
            .bind("address", "old")
            .bind("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .block();
    }

    private long total() {

        final Map<String, Object> row = databaseClient.sql(COUNT).fetch().one().block();

        assertThat(row).isNotNull();
        return ((Number) row.get("n")).longValue();
    }

    /** Replaces the single-node lock with leases the test can also take. */
    @TestConfiguration(proxyBeanMethods = false)
    static class LeaseConfig {

        @Bean
        SharedLeases sharedLeases() {

            return new SharedLeases();
        }
    }
}
