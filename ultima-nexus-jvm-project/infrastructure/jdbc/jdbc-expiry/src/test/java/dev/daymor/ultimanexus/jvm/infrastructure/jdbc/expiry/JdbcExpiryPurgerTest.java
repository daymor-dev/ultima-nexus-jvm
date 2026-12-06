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
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryStatements;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryTarget;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JdbcExpiryPurger} against an in-memory database: an unexpired row is never deleted, the
 * retention and the batch bounds are respected, and two purges at once do not delete a row twice.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcExpiryPurgerTest {

    /** The moment every run believes it is. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The clock the purger reads. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The name of the purge. */
    private static final String NAME = "login-attempt-expiry";

    /** The table of the fixtures. */
    private static final String TABLE = "login_attempt";

    /** The expiry column of the fixtures. */
    private static final String EXPIRY_COLUMN = "attempted_at";

    /** Counts the rows left. */
    private static final String COUNT = "SELECT COUNT(*) FROM login_attempt";

    /** Inserts a row. */
    private static final String INSERT_ATTEMPT = "INSERT INTO login_attempt (id, attempted_at) VALUES (:id, :at)";

    /** The retention of the fixtures. */
    private static final Duration WEEK = Duration.ofDays(7);

    /** How long a wait for a concurrent purge may take. */
    private static final long WAIT_SECONDS = 30;

    /** A batch size small enough to need several batches. */
    private static final int SMALL_BATCH = 3;

    /** More batches than the fixtures need. */
    private static final int MANY_BATCHES = 50;

    /** Expired rows seeded by the batch tests. */
    private static final int EXPIRED_ROWS = 10;

    /** Unexpired rows seeded by the batch tests. */
    private static final int FRESH_ROWS = 4;

    /** The rows two concurrent purges share. */
    private static final int CONTESTED_ROWS = 40;

    /** The client over the in-memory database. */
    private JdbcClient client;

    /** The purge under test. */
    private JdbcExpiryPurger purger;

    @BeforeEach
    void setUp() {

        final DriverManagerDataSource dataSource
            = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        client = JdbcClient.create(dataSource);
        client.sql("CREATE TABLE login_attempt (id UUID PRIMARY KEY, attempted_at TIMESTAMP WITH TIME ZONE)").update();
        purger = new JdbcExpiryPurger(client, CLOCK,
            new ExpiryTarget(NAME, TABLE, "id", EXPIRY_COLUMN, ExpiryColumn.INSTANT));
    }

    private UUID insert(final Instant attemptedAt) {

        final UUID id = UUID.randomUUID();

        client.sql(INSERT_ATTEMPT)
            .param("id", id)
            .param("at", OffsetDateTime.ofInstant(attemptedAt, ZoneOffset.UTC))
            .update();
        return id;
    }

    private long remaining() {

        return client.sql(COUNT).query(Long.class).single();
    }

    private boolean exists(final UUID id) {

        return client.sql("SELECT COUNT(*) FROM login_attempt WHERE id = :id")
            .param("id", id)
            .query(Long.class)
            .single()
            == 1;
    }

    @Test
    void shouldDeleteAnExpiredRowAndKeepAnUnexpiredOne() {

        final UUID expired = insert(NOW.minus(WEEK).minusSeconds(1));
        final UUID fresh = insert(NOW.minus(WEEK).plusSeconds(1));

        final ExpiryResult result = purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(expired)).isFalse();
        assertThat(exists(fresh)).isTrue();
    }

    @Test
    void shouldNeverDeleteAnyRowThatExpiresInTheFuture() {

        final UUID future = insert(NOW.plus(WEEK));

        final ExpiryResult result = purger.purge(new ExpiryPolicy(Duration.ZERO, SMALL_BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isZero();
        assertThat(exists(future)).isTrue();
    }

    @Test
    void shouldKeepOneRowForExactlyTheRetentionAndDeleteItAfter() {

        final UUID onTheEdge = insert(NOW.minus(WEEK));

        assertThat(purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES)).deleted()).isZero();
        assertThat(exists(onTheEdge)).isTrue();
        assertThat(purger.purge(new ExpiryPolicy(WEEK.minusSeconds(1), SMALL_BATCH, MANY_BATCHES)).deleted())
            .isEqualTo(1);
        assertThat(exists(onTheEdge)).isFalse();
    }

    @Test
    void shouldDrainBacklogInSeveralBatchesWithinTheLimit() {

        seed(EXPIRED_ROWS, FRESH_ROWS);

        final ExpiryResult result = purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(EXPIRED_ROWS);
        assertThat(result.batches()).isEqualTo((EXPIRED_ROWS + SMALL_BATCH - 1) / SMALL_BATCH);
        assertThat(result.truncated()).isFalse();
        assertThat(remaining()).isEqualTo(FRESH_ROWS);
    }

    @Test
    void shouldStopAtTheBatchLimitAndContinueOnTheNextRun() {

        seed(EXPIRED_ROWS, FRESH_ROWS);
        final ExpiryPolicy bounded = new ExpiryPolicy(WEEK, SMALL_BATCH, 2);

        final ExpiryResult first = purger.purge(bounded);

        assertThat(first.deleted()).isEqualTo(2L * SMALL_BATCH);
        assertThat(first.batches()).isEqualTo(2);
        assertThat(first.truncated()).isTrue();
        assertThat(remaining()).isEqualTo(EXPIRED_ROWS - 2L * SMALL_BATCH + FRESH_ROWS);

        final ExpiryResult second = purger.purge(bounded);

        assertThat(second.deleted()).isEqualTo(EXPIRED_ROWS - 2L * SMALL_BATCH);
        assertThat(second.truncated()).isFalse();
        assertThat(remaining()).isEqualTo(FRESH_ROWS);
    }

    @Test
    void shouldDeleteTheOldestRowsFirstWhenBounded() {

        final UUID oldest = insert(NOW.minus(WEEK).minusSeconds(100));
        final UUID middle = insert(NOW.minus(WEEK).minusSeconds(50));
        final UUID newest = insert(NOW.minus(WEEK).minusSeconds(1));

        purger.purge(new ExpiryPolicy(WEEK, 1, 2));

        assertThat(exists(oldest)).isFalse();
        assertThat(exists(middle)).isFalse();
        assertThat(exists(newest)).isTrue();
    }

    @Test
    void shouldReportAnEmptyRunWhenNothingHasExpired() {

        insert(NOW);

        final ExpiryResult result = purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(result).isEqualTo(new ExpiryResult(0, 0, false));
    }

    @Test
    void shouldRecheckTheExpiryWhenDeletingSelectedKeys() {

        final UUID refreshed = insert(NOW);
        final ExpiryTarget target = new ExpiryTarget(NAME, TABLE, "id", EXPIRY_COLUMN, ExpiryColumn.INSTANT);

        final int removed = client.sql(ExpiryStatements.delete(target))
            .param(ExpiryStatements.IDS, List.of(refreshed))
            .param(ExpiryStatements.CUTOFF, OffsetDateTime.ofInstant(NOW.minus(WEEK), ZoneOffset.UTC))
            .update();

        assertThat(removed).isZero();
        assertThat(exists(refreshed)).isTrue();
    }

    @Test
    void shouldNotDeleteOneRowTwiceWhenTwoPurgesRunAtOnce()
        throws InterruptedException, ExecutionException, TimeoutException {

        seed(CONTESTED_ROWS, FRESH_ROWS);
        final CountDownLatch start = new CountDownLatch(1);
        final ExpiryPolicy policy = new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES);

        final CompletableFuture<ExpiryResult> first
            = CompletableFuture.supplyAsync(() -> awaitThenPurge(start, policy));
        final CompletableFuture<ExpiryResult> second
            = CompletableFuture.supplyAsync(() -> awaitThenPurge(start, policy));
        start.countDown();

        final long deleted = first.get(WAIT_SECONDS, TimeUnit.SECONDS).deleted()
            + second.get(WAIT_SECONDS, TimeUnit.SECONDS).deleted();

        assertThat(deleted).isEqualTo(CONTESTED_ROWS);
        assertThat(remaining()).isEqualTo(FRESH_ROWS);
    }

    private ExpiryResult awaitThenPurge(final CountDownLatch start, final ExpiryPolicy policy) {

        try {

            if (!start.await(WAIT_SECONDS, TimeUnit.SECONDS)) {

                throw new IllegalStateException("The purges were never released.");
            }
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
        return purger.purge(policy);
    }

    private void seed(final int expired, final int fresh) {

        for (int i = 0; i < expired; i++) {

            insert(NOW.minus(WEEK).minusSeconds(1L + i));
        }

        for (int i = 0; i < fresh; i++) {

            insert(NOW.minus(WEEK).plusSeconds(1L + i));
        }
    }
}
