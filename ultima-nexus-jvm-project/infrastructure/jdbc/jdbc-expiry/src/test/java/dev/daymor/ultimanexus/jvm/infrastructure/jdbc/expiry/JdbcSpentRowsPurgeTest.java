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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryTarget;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.SpentColumn;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the purge of rows spent before they expire, against an in-memory database: a flagged or consumed
 * row goes at once or after its spent retention, a row that is neither spent nor expired is never deleted, and the
 * rule is bounded like the expired one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSpentRowsPurgeTest {

    /** The moment every run believes it is. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The clock the purger reads. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** A moment well after {@link #NOW}, so a row expiring then is far from expired. */
    private static final Instant LATER = NOW.plus(Duration.ofDays(30));

    /** How long expired rows are kept. */
    private static final Duration WEEK = Duration.ofDays(7);

    /** How long consumed rows are kept. */
    private static final Duration HOUR = Duration.ofHours(1);

    /** The batch size of the bounded runs. */
    private static final int SMALL_BATCH = 2;

    /** More batches than the fixtures need. */
    private static final int MANY_BATCHES = 50;

    /** Inserts a token. */
    private static final String INSERT_TOKEN
        = "INSERT INTO token (id, expires_at, revoked, consumed_at) VALUES (:id, :expires, :revoked, :consumed)";

    /** The bind name of the expiry. */
    private static final String EXPIRES = "expires";

    /** The bind name of the flag. */
    private static final String REVOKED = "revoked";

    /** The name of the purge. */
    private static final String PURGE = "tokens";

    /** The table of the fixtures. */
    private static final String TABLE = "token";

    /** The expiry column of the fixtures. */
    private static final String EXPIRY_COLUMN = "expires_at";

    /** The revoked rows the bounded run starts with. */
    private static final int REVOKED_ROWS = 5;

    /** The client over the in-memory database. */
    private JdbcClient client;

    @BeforeEach
    void setUp() {

        client = JdbcClient
            .create(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        client.sql("CREATE TABLE token (id UUID PRIMARY KEY, expires_at TIMESTAMP WITH TIME ZONE NOT NULL,"
            + " revoked BOOLEAN NOT NULL, consumed_at TIMESTAMP WITH TIME ZONE)").update();
    }

    private JdbcExpiryPurger flagged() {

        return new JdbcExpiryPurger(client, CLOCK,
            new ExpiryTarget(PURGE, TABLE, "id", EXPIRY_COLUMN, ExpiryColumn.INSTANT, SpentColumn.flag(REVOKED)));
    }

    private JdbcExpiryPurger consumed() {

        return new JdbcExpiryPurger(client, CLOCK, new ExpiryTarget(PURGE, TABLE, "id", EXPIRY_COLUMN,
            ExpiryColumn.INSTANT, SpentColumn.moment("consumed_at", ExpiryColumn.INSTANT)));
    }

    private UUID insert(final Instant expiresAt, final boolean revoked, final Instant consumedAt) {

        final UUID id = UUID.randomUUID();

        client.sql(INSERT_TOKEN)
            .param("id", id)
            .param(EXPIRES, OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
            .param(REVOKED, revoked)
            .param("consumed", toOffset(consumedAt))
            .update();
        return id;
    }

    private static OffsetDateTime toOffset(final Instant moment) {

        if (moment == null) {

            return null;
        }
        return OffsetDateTime.ofInstant(moment, ZoneOffset.UTC);
    }

    private boolean exists(final UUID id) {

        return client.sql("SELECT COUNT(*) FROM token WHERE id = :id").param("id", id).query(Long.class).single() == 1;
    }

    @Test
    void shouldDeleteFlaggedRowsThatHaveNotExpired() {

        final UUID revoked = insert(LATER, true, null);
        final UUID live = insert(LATER, false, null);

        final ExpiryResult result = flagged().purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(revoked)).isFalse();
        assertThat(exists(live)).isTrue();
    }

    @Test
    void shouldStillDeleteExpiredRowsOfAnEntityWithSpentRows() {

        final UUID expired = insert(NOW.minus(WEEK).minusSeconds(1), false, null);
        final UUID revoked = insert(LATER, true, null);
        final UUID live = insert(LATER, false, null);

        final ExpiryResult result = flagged().purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(2);
        assertThat(exists(expired)).isFalse();
        assertThat(exists(revoked)).isFalse();
        assertThat(exists(live)).isTrue();
    }

    @Test
    void shouldKeepConsumedRowsForTheSpentRetention() {

        final UUID justNow = insert(LATER, false, NOW.minus(HOUR).plusSeconds(1));
        final UUID longAgo = insert(LATER, false, NOW.minus(HOUR).minusSeconds(1));
        final UUID unused = insert(LATER, false, null);

        final ExpiryResult result = consumed().purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES, HOUR));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(longAgo)).isFalse();
        assertThat(exists(justNow)).isTrue();
        assertThat(exists(unused)).isTrue();
    }

    @Test
    void shouldDeleteConsumedRowsAtOnceWhenTheSpentRetentionIsZero() {

        final UUID consumed = insert(LATER, false, NOW.minusSeconds(1));
        final UUID unused = insert(LATER, false, null);

        consumed().purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(exists(consumed)).isFalse();
        assertThat(exists(unused)).isTrue();
    }

    @Test
    void shouldBoundTheSpentRuleLikeTheExpiredOne() {

        for (int i = 0; i < REVOKED_ROWS; i++) {

            insert(LATER, true, null);
        }

        final ExpiryResult result = flagged().purge(new ExpiryPolicy(WEEK, SMALL_BATCH, 2));

        assertThat(result.deleted()).isEqualTo(2L * SMALL_BATCH);
        assertThat(result.truncated()).isTrue();
        assertThat(client.sql("SELECT COUNT(*) FROM token").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void shouldNotDeleteRowsFlaggedSpentWhenTheEntityDeclaresNone() {

        final UUID revoked = insert(LATER, true, null);

        new JdbcExpiryPurger(client, CLOCK, new ExpiryTarget(PURGE, TABLE, "id", EXPIRY_COLUMN, ExpiryColumn.INSTANT))
            .purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(exists(revoked)).isTrue();
    }
}
