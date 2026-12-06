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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiKind;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the ledger counts atomically against a real PostgreSQL database over
 * R2DBC: caps hold under concurrency, blocks refuse, and the counters outlive the ledger instance.
 */
class R2dbcAiUsageLedgerIT {

    /** The PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** Two requests a day. */
    private static final int TWO = 2;

    /** Ten requests a day. */
    private static final int TEN = 10;

    /** An effectively unlimited token cap. */
    private static final long NO_TOKEN_CAP = Long.MAX_VALUE;

    /** Tokens one request is estimated at. */
    private static final int SOME_TOKENS = 10;

    /** A token cap that fits one request of sixty tokens but not two. */
    private static final long ONE_AND_A_HALF = 100L;

    /** A request of sixty tokens. */
    private static final int SIXTY = 60;

    /** The cap of the concurrency test. */
    private static final int FIVE = 5;

    /** The number of concurrent reservations. */
    private static final int THIRTY = 30;

    /** The longer block, in seconds. */
    private static final long LONG_BLOCK = 600L;

    /** The shorter block, in seconds. */
    private static final long SHORT_BLOCK = 60L;

    /** The year of the counted day. */
    private static final int YEAR = 2026;

    /** The month of the counted day. */
    private static final int MONTH = 10;

    /** The day of the month of the counted day. */
    private static final int DAY_OF_MONTH = 12;

    /** The model every test counts against. */
    private static final String MODEL = "gemini-3.5-flash-lite";

    /** The day every test counts on. */
    private static final LocalDate DAY = LocalDate.of(YEAR, MONTH, DAY_OF_MONTH);

    /** The instant every reservation starts from, truncated to what a timestamp column keeps. */
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    /** How long a blocking read may take. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /** The connection factory over the live container. */
    private ConnectionFactory connectionFactory;

    /** The ledger under test. */
    private R2dbcAiUsageLedger ledger;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        connectionFactory = ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName());
        new AiUsageSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        client.sql("DELETE FROM ultima_ai_usage").fetch().rowsUpdated().block(READ_TIMEOUT);
        ledger = new R2dbcAiUsageLedger(client);
    }

    private boolean reserve(final AiKind kind, final int tokens, final int cap, final long tokenCap) {

        return Boolean.TRUE.equals(ledger.reserve(MODEL, DAY, kind, tokens, cap, tokenCap, NOW).block(READ_TIMEOUT));
    }

    @Test
    void shouldRefuseTheRequestThatReachesTheCapWhenRequestsAreCounted() {

        assertThat(reserve(AiKind.COMPLETION, SOME_TOKENS, TWO, NO_TOKEN_CAP)).isTrue();
        assertThat(reserve(AiKind.COMPLETION, SOME_TOKENS, TWO, NO_TOKEN_CAP)).isTrue();
        assertThat(reserve(AiKind.COMPLETION, SOME_TOKENS, TWO, NO_TOKEN_CAP)).isFalse();

        final AiUsageLedger.Usage usage = ledger.usage(MODEL, DAY).block(READ_TIMEOUT);

        assertThat(usage.requests()).isEqualTo(TWO);
        assertThat(usage.tokensEst()).isEqualTo(TWO * (long) SOME_TOKENS);
    }

    @Test
    void shouldRefuseWhenTheTokenTotalWouldExceedItsCap() {

        assertThat(reserve(AiKind.COMPLETION, SIXTY, TEN, ONE_AND_A_HALF)).isTrue();
        assertThat(reserve(AiKind.COMPLETION, SIXTY, TEN, ONE_AND_A_HALF)).isFalse();
    }

    @Test
    void shouldCountEmbeddingsApartFromCompletionsWhenBothAreReserved() {

        assertThat(reserve(AiKind.EMBEDDING, 0, 1, NO_TOKEN_CAP)).isTrue();
        assertThat(reserve(AiKind.EMBEDDING, 0, 1, NO_TOKEN_CAP)).isFalse();
        assertThat(reserve(AiKind.COMPLETION, 1, 1, NO_TOKEN_CAP)).isTrue();

        final AiUsageLedger.Usage usage = ledger.usage(MODEL, DAY).block(READ_TIMEOUT);

        assertThat(usage.embedRequests()).isEqualTo(1);
        assertThat(usage.requests()).isEqualTo(1);
    }

    @Test
    void shouldNeverOvershootTheCapWhenReservationsRunConcurrently() {

        final List<Boolean> results = Flux.range(0, THIRTY)
            .flatMap(i -> ledger.reserve(MODEL, DAY, AiKind.COMPLETION, 1, FIVE, NO_TOKEN_CAP, NOW), THIRTY)
            .collectList()
            .block(READ_TIMEOUT);

        assertThat(results).filteredOn(Boolean::booleanValue).hasSize(FIVE);
        assertThat(ledger.usage(MODEL, DAY).block(READ_TIMEOUT).requests()).isEqualTo(FIVE);
    }

    @Test
    void shouldRefuseWhileBlockedAndKeepTheLongerBlockWhenTwoAreRecorded() {

        ledger.blockUntil(MODEL, DAY, NOW.plusSeconds(LONG_BLOCK)).block(READ_TIMEOUT);
        ledger.blockUntil(MODEL, DAY, NOW.plusSeconds(SHORT_BLOCK)).block(READ_TIMEOUT);

        assertThat(reserve(AiKind.COMPLETION, 1, TEN, NO_TOKEN_CAP)).isFalse();
        assertThat(ledger.usage(MODEL, DAY).block(READ_TIMEOUT).blockedUntil()).isEqualTo(NOW.plusSeconds(LONG_BLOCK));
    }

    @Test
    void shouldKeepTheCountWhenNewLedgerReadsTheSameDatabase() {

        reserve(AiKind.COMPLETION, 1, TEN, NO_TOKEN_CAP);

        final R2dbcAiUsageLedger restarted = new R2dbcAiUsageLedger(DatabaseClient.create(connectionFactory));

        assertThat(restarted.usage(MODEL, DAY).block(READ_TIMEOUT).requests()).isEqualTo(1);
        assertThat(restarted.usage(MODEL, DAY.plusDays(1)).block(READ_TIMEOUT)).isEqualTo(AiUsageLedger.Usage.NONE);
    }

    @Test
    void shouldCorrectTheTokenCountBothWaysAndNeverGoBelowZeroWhenAdjusted() {

        reserve(AiKind.COMPLETION, SOME_TOKENS, TEN, NO_TOKEN_CAP);

        ledger.adjustTokens(MODEL, DAY, SIXTY).block(READ_TIMEOUT);
        assertThat(ledger.usage(MODEL, DAY).block(READ_TIMEOUT).tokensEst()).isEqualTo(SOME_TOKENS + SIXTY);

        ledger.adjustTokens(MODEL, DAY, -SIXTY).block(READ_TIMEOUT);
        assertThat(ledger.usage(MODEL, DAY).block(READ_TIMEOUT).tokensEst()).isEqualTo(SOME_TOKENS);

        ledger.adjustTokens(MODEL, DAY, -LONG_BLOCK).block(READ_TIMEOUT);
        assertThat(ledger.usage(MODEL, DAY).block(READ_TIMEOUT).tokensEst()).isZero();
    }

    @Test
    void shouldKeepTheCorrectedTokenCountWhenNewLedgerReadsTheSameDatabase() {

        reserve(AiKind.COMPLETION, SOME_TOKENS, TEN, NO_TOKEN_CAP);
        ledger.adjustTokens(MODEL, DAY, SIXTY).block(READ_TIMEOUT);

        final R2dbcAiUsageLedger restarted = new R2dbcAiUsageLedger(DatabaseClient.create(connectionFactory));

        assertThat(restarted.usage(MODEL, DAY).block(READ_TIMEOUT).tokensEst()).isEqualTo(SOME_TOKENS + SIXTY);
    }
}
