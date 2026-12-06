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
import java.util.UUID;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.h2.H2ConnectionOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryTarget;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcExpiryPurger} against an in-memory database: an unexpired row is never deleted, the
 * retention and the batch bounds are respected, and nothing runs until the publisher is subscribed to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcExpiryPurgerTest {

    /** The moment every run believes it is. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The clock the purger reads. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The retention of the fixtures. */
    private static final Duration WEEK = Duration.ofDays(7);

    /** A batch size small enough to need several batches. */
    private static final int SMALL_BATCH = 3;

    /** More batches than the fixtures need. */
    private static final int MANY_BATCHES = 50;

    /** Expired rows seeded by the batch tests. */
    private static final int EXPIRED_ROWS = 10;

    /** Unexpired rows seeded by the batch tests. */
    private static final int FRESH_ROWS = 4;

    /** Counts the rows left. */
    private static final String COUNT = "SELECT COUNT(*) AS n FROM login_attempt";

    /** Inserts a row. */
    private static final String INSERT_ATTEMPT = "INSERT INTO login_attempt (id, attempted_at) VALUES (:id, :at)";

    /** The client over the in-memory database. */
    private DatabaseClient client;

    /** The purge under test. */
    private R2dbcExpiryPurger purger;

    @BeforeEach
    void setUp() {

        client = DatabaseClient.create(new H2ConnectionFactory(H2ConnectionConfiguration.builder()
            .inMemory(UUID.randomUUID().toString())
            .username("sa")
            .password("")
            .property(H2ConnectionOption.DB_CLOSE_DELAY, "-1")
            .build()));
        client.sql("CREATE TABLE login_attempt (id UUID PRIMARY KEY, attempted_at TIMESTAMP WITH TIME ZONE)")
            .fetch()
            .rowsUpdated()
            .block();
        purger = new R2dbcExpiryPurger(client, CLOCK,
            new ExpiryTarget("login-attempt-expiry", "login_attempt", "id", "attempted_at", ExpiryColumn.INSTANT));
    }

    private UUID insert(final Instant attemptedAt) {

        final UUID id = UUID.randomUUID();

        client.sql(INSERT_ATTEMPT)
            .bind("id", id)
            .bind("at", OffsetDateTime.ofInstant(attemptedAt, ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private long remaining() {

        final Long count = client.sql(COUNT).map((row, metadata) -> row.get("n", Long.class)).one().block();

        assertThat(count).isNotNull();
        return count;
    }

    private void seed(final int expired, final int fresh) {

        for (int i = 0; i < expired; i++) {

            insert(NOW.minus(WEEK).minusSeconds(1L + i));
        }

        for (int i = 0; i < fresh; i++) {

            insert(NOW.minus(WEEK).plusSeconds(1L + i));
        }
    }

    @Test
    void shouldDeleteAnExpiredRowAndKeepAnUnexpiredOne() {

        insert(NOW.minus(WEEK).minusSeconds(1));
        insert(NOW.minus(WEEK).plusSeconds(1));

        StepVerifier.create(purger.run(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES)))
            .assertNext(result -> assertThat(result).isEqualTo(new ExpiryResult(1, 1, false)))
            .verifyComplete();
        assertThat(remaining()).isEqualTo(1);
    }

    @Test
    void shouldNeverDeleteAnyRowThatExpiresInTheFuture() {

        insert(NOW.plus(WEEK));

        StepVerifier.create(purger.run(new ExpiryPolicy(Duration.ZERO, SMALL_BATCH, MANY_BATCHES)))
            .assertNext(result -> assertThat(result).isEqualTo(new ExpiryResult(0, 0, false)))
            .verifyComplete();
        assertThat(remaining()).isEqualTo(1);
    }

    @Test
    void shouldDrainBacklogInSeveralBatchesWithinTheLimit() {

        seed(EXPIRED_ROWS, FRESH_ROWS);

        StepVerifier.create(purger.run(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES))).assertNext(result -> {

            assertThat(result.deleted()).isEqualTo(EXPIRED_ROWS);
            assertThat(result.batches()).isEqualTo((EXPIRED_ROWS + SMALL_BATCH - 1) / SMALL_BATCH);
            assertThat(result.truncated()).isFalse();
        }).verifyComplete();
        assertThat(remaining()).isEqualTo(FRESH_ROWS);
    }

    @Test
    void shouldStopAtTheBatchLimitAndContinueOnTheNextRun() {

        seed(EXPIRED_ROWS, FRESH_ROWS);
        final ExpiryPolicy bounded = new ExpiryPolicy(WEEK, SMALL_BATCH, 2);

        StepVerifier.create(purger.run(bounded))
            .assertNext(result -> assertThat(result).isEqualTo(new ExpiryResult(2L * SMALL_BATCH, 2, true)))
            .verifyComplete();
        assertThat(remaining()).isEqualTo(EXPIRED_ROWS - 2L * SMALL_BATCH + FRESH_ROWS);

        StepVerifier.create(purger.run(bounded))
            .assertNext(result -> assertThat(result.deleted()).isEqualTo(EXPIRED_ROWS - 2L * SMALL_BATCH))
            .verifyComplete();
        assertThat(remaining()).isEqualTo(FRESH_ROWS);
    }

    @Test
    void shouldDeleteNothingUntilThePublisherIsSubscribedTo() {

        insert(NOW.minus(WEEK).minusSeconds(1));

        purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES));

        assertThat(remaining()).isEqualTo(1);
    }

    @Test
    void shouldAnswerTheRunThroughTheFlowPublisher() {

        insert(NOW.minus(WEEK).minusSeconds(1));

        StepVerifier.create(ReactorFlow.toFlux(purger.purge(new ExpiryPolicy(WEEK, SMALL_BATCH, MANY_BATCHES))))
            .assertNext(result -> assertThat(result.deleted()).isEqualTo(1))
            .verifyComplete();
        assertThat(remaining()).isZero();
    }
}
