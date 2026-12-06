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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.expiry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.h2.H2ConnectionOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ChildlessTarget;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryTarget;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeTarget;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.SpentColumn;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive purge of rows spent before they expire and of parents without children, against an
 * in-memory database: spent rows go, live rows and parents with a child or inside the grace never do, and each rule
 * is bounded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcSpentAndChildlessPurgeTest {

    /** The moment every run believes it is. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The clock the purger reads. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** A moment well after {@link #NOW}. */
    private static final Instant LATER = NOW.plus(Duration.ofDays(30));

    /** How long expired rows are kept. */
    private static final Duration WEEK = Duration.ofDays(7);

    /** How long consumed rows are kept, and how old a parent must be. */
    private static final Duration HOUR = Duration.ofHours(1);

    /** The batch size of the runs. */
    private static final int BATCH = 2;

    /** More batches than the fixtures need. */
    private static final int MANY_BATCHES = 50;

    /** The rows the bounded runs start with. */
    private static final int ROWS = 5;

    /** The name of the purge. */
    private static final String PURGE_NAME = "purge";

    /** The token table. */
    private static final String TOKEN_TABLE = "token";

    /** The session table and the name of the revoked flag. */
    private static final String SESSION_TABLE = "session";

    /** The revoked flag, as a column and a bind name. */
    private static final String REVOKED = "revoked";

    /** The consumed moment, as a bind name. */
    private static final String CONSUMED_BIND = "consumed";

    /** The key column. */
    private static final String ID = "id";

    /** The expiry column of the token table. */
    private static final String EXPIRY_COLUMN = "expires_at";

    /** The bind name of a key. */
    private static final String ID_BIND = "id";

    /** The client over the in-memory database. */
    private DatabaseClient client;

    @BeforeEach
    void setUp() {

        client = DatabaseClient.create(new H2ConnectionFactory(H2ConnectionConfiguration.builder()
            .inMemory(UUID.randomUUID().toString())
            .username("sa")
            .password("")
            .property(H2ConnectionOption.DB_CLOSE_DELAY, "-1")
            .build()));
        run("CREATE TABLE token (id UUID PRIMARY KEY, expires_at TIMESTAMP WITH TIME ZONE NOT NULL,"
            + " revoked BOOLEAN NOT NULL, consumed_at TIMESTAMP WITH TIME ZONE)");
        run("CREATE TABLE session (id UUID PRIMARY KEY, created_at TIMESTAMP WITH TIME ZONE NOT NULL)");
        run("CREATE TABLE login (id UUID PRIMARY KEY, session_id UUID NOT NULL)");
    }

    private void run(final String sql) {

        client.sql(sql).fetch().rowsUpdated().block();
    }

    private ExpiryResult purge(final PurgeTarget target, final ExpiryPolicy policy) {

        return new R2dbcExpiryPurger(client, CLOCK, target).run(policy).block();
    }

    private ExpiryTarget flagged() {

        return new ExpiryTarget(PURGE_NAME, TOKEN_TABLE, ID, EXPIRY_COLUMN, ExpiryColumn.INSTANT,
            SpentColumn.flag(REVOKED));
    }

    private ExpiryTarget consumed() {

        return new ExpiryTarget(PURGE_NAME, TOKEN_TABLE, ID, EXPIRY_COLUMN, ExpiryColumn.INSTANT,
            SpentColumn.moment("consumed_at", ExpiryColumn.INSTANT));
    }

    private ChildlessTarget sessions() {

        return new ChildlessTarget(PURGE_NAME, SESSION_TABLE, ID, "created_at", ExpiryColumn.INSTANT,
            List.of(new ChildlessTarget.Child("login", "session_id")));
    }

    private UUID token(final boolean revoked, final Instant consumedAt) {

        final UUID id = UUID.randomUUID();
        DatabaseClient.GenericExecuteSpec statement = client
            .sql("INSERT INTO token (id, expires_at, revoked, consumed_at) VALUES (:id, :expires, :revoked, :consumed)")
            .bind(ID_BIND, id)
            .bind("expires", OffsetDateTime.ofInstant(LATER, ZoneOffset.UTC))
            .bind(REVOKED, revoked);

        if (consumedAt == null) {

            statement = statement.bindNull(CONSUMED_BIND, OffsetDateTime.class);
        } else {

            statement = statement.bind(CONSUMED_BIND, OffsetDateTime.ofInstant(consumedAt, ZoneOffset.UTC));
        }
        statement.fetch().rowsUpdated().block();
        return id;
    }

    private UUID session(final Instant createdAt) {

        final UUID id = UUID.randomUUID();

        client.sql("INSERT INTO session (id, created_at) VALUES (:id, :at)")
            .bind(ID_BIND, id)
            .bind("at", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private boolean exists(final String table, final UUID id) {

        final Long count = client.sql("SELECT COUNT(*) AS n FROM " + table + " WHERE id = :id")
            .bind(ID_BIND, id)
            .map((row, metadata) -> row.get("n", Long.class))
            .one()
            .block();

        return count != null && count == 1;
    }

    @Test
    void shouldDeleteFlaggedRowsThatHaveNotExpired() {

        final UUID revoked = token(true, null);
        final UUID live = token(false, null);

        final ExpiryResult result = purge(flagged(), new ExpiryPolicy(WEEK, BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(TOKEN_TABLE, revoked)).isFalse();
        assertThat(exists(TOKEN_TABLE, live)).isTrue();
    }

    @Test
    void shouldKeepConsumedRowsForTheSpentRetention() {

        final UUID justNow = token(false, NOW.minus(HOUR).plusSeconds(1));
        final UUID longAgo = token(false, NOW.minus(HOUR).minusSeconds(1));
        final UUID unused = token(false, null);

        final ExpiryResult result = purge(consumed(), new ExpiryPolicy(WEEK, BATCH, MANY_BATCHES, HOUR));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(TOKEN_TABLE, longAgo)).isFalse();
        assertThat(exists(TOKEN_TABLE, justNow)).isTrue();
        assertThat(exists(TOKEN_TABLE, unused)).isTrue();
    }

    @Test
    void shouldBoundTheSpentRuleLikeTheExpiredOne() {

        for (int i = 0; i < ROWS; i++) {

            token(true, null);
        }

        final ExpiryResult result = purge(flagged(), new ExpiryPolicy(WEEK, BATCH, 2));

        assertThat(result.deleted()).isEqualTo(2L * BATCH);
        assertThat(result.truncated()).isTrue();
    }

    @Test
    void shouldDeleteOldParentsWithoutChildrenAndKeepTheRest() {

        final UUID orphan = session(NOW.minus(HOUR).minusSeconds(1));
        final UUID young = session(NOW.minus(HOUR).plusSeconds(1));
        final UUID parent = session(NOW.minus(HOUR).minusSeconds(1));
        run("INSERT INTO login (id, session_id) VALUES ('" + UUID.randomUUID() + "', '" + parent + "')");

        final ExpiryResult result = purge(sessions(), new ExpiryPolicy(HOUR, BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(SESSION_TABLE, orphan)).isFalse();
        assertThat(exists(SESSION_TABLE, young)).isTrue();
        assertThat(exists(SESSION_TABLE, parent)).isTrue();
    }

    @Test
    void shouldBoundTheNumberOfParentsDeletedPerRun() {

        for (int i = 0; i < ROWS; i++) {

            session(NOW.minus(HOUR).minusSeconds(1));
        }

        final ExpiryResult result = purge(sessions(), new ExpiryPolicy(HOUR, BATCH, 2));

        assertThat(result.deleted()).isEqualTo(2L * BATCH);
        assertThat(result.truncated()).isTrue();
    }
}
