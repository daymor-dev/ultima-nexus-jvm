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
 * End-to-end functional test of the two rules beyond expiry on the reactive stack, against a real PostgreSQL
 * database: a refresh token consumed before it expires is purged once its spent retention has passed, by
 * {@code @Expires(spent = "consumedAt")}, and a sign-in that lost its last token is purged by
 * {@code @PurgeChildless}.
 *
 * <p>
 * The cadence never fires on its own, so each test starts the run it observes. What is not spent, not expired, not
 * childless or still inside its grace is never deleted, which is the half of each rule that protects live data.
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
    "ultima-nexus.schedule.tasks.refresh-token-expiry.cron=0 0 0 1 1 *",
    "ultima-nexus.schedule.tasks.refresh-token-expiry.spent-retention=PT5M",
    "ultima-nexus.schedule.tasks.sign-in-session-childless.cron=0 0 0 1 1 *"
})
@ActiveProfiles("test")
class SessionPurgeFT {

    /** The name the token purge is registered under. */
    private static final String TOKEN_PURGE = "refresh-token-expiry";

    /** The name the sign-in purge is registered under. */
    private static final String SESSION_PURGE = "sign-in-session-childless";

    /** Past the declared one-hour grace. */
    private static final Duration PAST_GRACE = Duration.ofHours(2);

    /** Inside the declared one-hour grace. */
    private static final Duration WITHIN_GRACE = Duration.ofMinutes(10);

    /** Longer ago than the five-minute spent retention. */
    private static final Duration PAST_SPENT_RETENTION = Duration.ofMinutes(30);

    /** Shorter ago than the five-minute spent retention. */
    private static final Duration WITHIN_SPENT_RETENTION = Duration.ofMinutes(1);

    /** A token validity far from over. */
    private static final Duration LONG_VALIDITY = Duration.ofDays(30);

    /** The table of the tokens. */
    private static final String TOKENS = "refresh_token";

    /** The table of the sign-ins. */
    private static final String SESSIONS = "sign_in_session";

    /** Empties the tokens. */
    private static final String DELETE_TOKENS = "DELETE FROM refresh_token";

    /** Empties the sign-ins. */
    private static final String DELETE_SESSIONS = "DELETE FROM sign_in_session";

    /** Stores one sign-in. */
    private static final String INSERT_SESSION
        = "INSERT INTO sign_in_session (id, subject, created_at) VALUES (:id, :subject, :at)";

    /** Stores one token. */
    private static final String INSERT_TOKEN
        = "INSERT INTO refresh_token (id, hash, expires_at, consumed_at, session_id)"
            + " VALUES (:id, :hash, :expires, :consumed, :session)";

    /** The bind name of the consumption moment. */
    private static final String CONSUMED = "consumed";

    /** The bind name of a key. */
    private static final String ID = "id";

    /** The column the counts answer in. */
    private static final String COUNT_COLUMN = "n";

    /** The scheduling port the generated registrars registered the purges on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    /** Reads and writes the stored rows directly, as the purges do. */
    @Autowired
    private DatabaseClient databaseClient;

    @BeforeEach
    void emptyTheTables() {

        databaseClient.sql(DELETE_TOKENS).fetch().rowsUpdated().block();
        databaseClient.sql(DELETE_SESSIONS).fetch().rowsUpdated().block();
    }

    @Test
    void shouldDeleteConsumedTokensOnceTheSpentRetentionPassedAndKeepTheRest() {

        final UUID session = session(Instant.now());
        final UUID longConsumed
            = token(session, Instant.now().plus(LONG_VALIDITY), Instant.now().minus(PAST_SPENT_RETENTION));
        final UUID justConsumed
            = token(session, Instant.now().plus(LONG_VALIDITY), Instant.now().minus(WITHIN_SPENT_RETENTION));
        final UUID live = token(session, Instant.now().plus(LONG_VALIDITY), null);
        final UUID expired = token(session, Instant.now().minus(WITHIN_GRACE), null);

        final ScheduleRun run = run(TOKEN_PURGE);

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(exists(TOKENS, longConsumed)).isFalse();
        assertThat(exists(TOKENS, expired)).isFalse();
        assertThat(exists(TOKENS, justConsumed)).isTrue();
        assertThat(exists(TOKENS, live)).isTrue();
    }

    @Test
    void shouldDeleteSessionsOnceTheirLastTokenIsGoneAndKeepTheRest() {

        final UUID orphan = session(Instant.now().minus(PAST_GRACE));
        final UUID young = session(Instant.now().minus(WITHIN_GRACE));
        final UUID kept = session(Instant.now().minus(PAST_GRACE));
        token(kept, Instant.now().plus(LONG_VALIDITY), null);

        final ScheduleRun run = run(SESSION_PURGE);

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(exists(SESSIONS, orphan)).isFalse();
        assertThat(exists(SESSIONS, young)).isTrue();
        assertThat(exists(SESSIONS, kept)).isTrue();
    }

    @Test
    void shouldDeleteTheSessionInTheRunAfterThePurgeRemovedItsConsumedToken() {

        final UUID session = session(Instant.now().minus(PAST_GRACE));
        token(session, Instant.now().plus(LONG_VALIDITY), Instant.now().minus(PAST_SPENT_RETENTION));

        run(SESSION_PURGE);
        assertThat(exists(SESSIONS, session)).isTrue();

        run(TOKEN_PURGE);
        run(SESSION_PURGE);

        assertThat(exists(SESSIONS, session)).isFalse();
    }

    private ScheduleRun run(final String purge) {

        return scheduledTaskPort.runNowAsync(purge).toCompletableFuture().join().orElseThrow();
    }

    private UUID session(final Instant createdAt) {

        final UUID id = UUID.randomUUID();

        databaseClient.sql(INSERT_SESSION)
            .bind(ID, id)
            .bind("subject", "ada")
            .bind("at", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private UUID token(final UUID session, final Instant expiresAt, final Instant consumedAt) {

        final UUID id = UUID.randomUUID();
        DatabaseClient.GenericExecuteSpec statement = databaseClient.sql(INSERT_TOKEN)
            .bind(ID, id)
            .bind("hash", id.toString())
            .bind("expires", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
            .bind("session", session);

        if (consumedAt == null) {

            statement = statement.bindNull(CONSUMED, OffsetDateTime.class);
        } else {

            statement = statement.bind(CONSUMED, OffsetDateTime.ofInstant(consumedAt, ZoneOffset.UTC));
        }
        statement.fetch().rowsUpdated().block();
        return id;
    }

    private boolean exists(final String table, final UUID id) {

        final Map<String,
            Object> row = databaseClient.sql("SELECT count(*) AS n FROM " + table + " WHERE id = :id")
                .bind(ID, id)
                .fetch()
                .one()
                .block();

        assertThat(row).isNotNull();
        return ((Number) row.get(COUNT_COLUMN)).longValue() == 1;
    }
}
