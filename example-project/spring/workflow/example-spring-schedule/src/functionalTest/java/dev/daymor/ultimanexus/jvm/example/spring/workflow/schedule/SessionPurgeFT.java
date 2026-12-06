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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.schedule;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the two rules beyond expiry on the blocking stack, against a real PostgreSQL
 * database: a refresh token revoked before it expires is purged by {@code @Expires(spent = "revoked")}, and a
 * sign-in that lost its last token is purged by {@code @PurgeChildless}.
 *
 * <p>
 * The cadence never fires on its own, so each test starts the run it observes. What is not spent, not expired, not
 * childless or still inside the grace is never deleted, which is the half of each rule that protects live data.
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
    private static final String INSERT_TOKEN = "INSERT INTO refresh_token (id, hash, expires_at, revoked, session_id)"
        + " VALUES (:id, :hash, :expires, :revoked, :session)";

    /** The bind name of a key. */
    private static final String ID = "id";

    /** The scheduling port the generated registrars registered the purges on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    /** Reads and writes the stored rows directly, as the purges do. */
    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void emptyTheTables() {

        jdbc.sql(DELETE_TOKENS).update();
        jdbc.sql(DELETE_SESSIONS).update();
    }

    @Test
    void shouldDeleteRevokedTokensBeforeTheyExpireAndKeepLiveOnes() {

        final UUID session = session(Instant.now());
        final UUID revoked = token(session, Instant.now().plus(LONG_VALIDITY), true);
        final UUID live = token(session, Instant.now().plus(LONG_VALIDITY), false);
        final UUID expired = token(session, Instant.now().minus(WITHIN_GRACE), false);

        final ScheduleRun run = scheduledTaskPort.runNow(TOKEN_PURGE).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(exists(TOKENS, revoked)).isFalse();
        assertThat(exists(TOKENS, expired)).isFalse();
        assertThat(exists(TOKENS, live)).isTrue();
    }

    @Test
    void shouldDeleteSessionsOnceTheirLastTokenIsGoneAndKeepTheRest() {

        final UUID orphan = session(Instant.now().minus(PAST_GRACE));
        final UUID young = session(Instant.now().minus(WITHIN_GRACE));
        final UUID kept = session(Instant.now().minus(PAST_GRACE));
        token(kept, Instant.now().plus(LONG_VALIDITY), false);

        final ScheduleRun run = scheduledTaskPort.runNow(SESSION_PURGE).orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(exists(SESSIONS, orphan)).isFalse();
        assertThat(exists(SESSIONS, young)).isTrue();
        assertThat(exists(SESSIONS, kept)).isTrue();
    }

    @Test
    void shouldDeleteTheSessionInTheRunAfterThePurgeRemovedItsRevokedToken() {

        final UUID session = session(Instant.now().minus(PAST_GRACE));
        token(session, Instant.now().plus(LONG_VALIDITY), true);

        scheduledTaskPort.runNow(SESSION_PURGE);
        assertThat(exists(SESSIONS, session)).isTrue();

        scheduledTaskPort.runNow(TOKEN_PURGE);
        scheduledTaskPort.runNow(SESSION_PURGE);

        assertThat(exists(SESSIONS, session)).isFalse();
    }

    private UUID session(final Instant createdAt) {

        final UUID id = UUID.randomUUID();

        jdbc.sql(INSERT_SESSION)
            .param(ID, id)
            .param("subject", "ada")
            .param("at", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
            .update();
        return id;
    }

    private UUID token(final UUID session, final Instant expiresAt, final boolean revoked) {

        final UUID id = UUID.randomUUID();

        jdbc.sql(INSERT_TOKEN)
            .param(ID, id)
            .param("hash", id.toString())
            .param("expires", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
            .param("revoked", revoked)
            .param("session", session)
            .update();
        return id;
    }

    private boolean exists(final String table, final UUID id) {

        return jdbc.sql("SELECT count(*) FROM " + table + " WHERE id = :id").param(ID, id).query(Long.class).single()
            == 1;
    }
}
