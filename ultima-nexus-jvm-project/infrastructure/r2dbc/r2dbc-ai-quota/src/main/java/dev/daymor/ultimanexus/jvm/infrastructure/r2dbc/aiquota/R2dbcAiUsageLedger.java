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

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiKind;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;

/**
 * The ledger over the {@code ultima_ai_usage} table.
 *
 * <p>
 * The increment and its cap check are one statement
 * ({@code UPDATE ... SET requests = requests + 1 WHERE requests < :cap}), so two instances, or a restart
 * between a read and a write, cannot overshoot the cap. Written for PostgreSQL ({@code ON CONFLICT},
 * {@code GREATEST}).
 * </p>
 *
 * {@snippet :
 *
 * AiUsageLedger ledger = new R2dbcAiUsageLedger(DatabaseClient.create(connectionFactory));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class R2dbcAiUsageLedger implements AiUsageLedger {

    /** Creates the day's row on first use; a concurrent creator wins harmlessly. */
    private static final String ENSURE_ROW = """
                                             INSERT INTO ultima_ai_usage
                                                 (model, usage_day, requests, embed_requests, tokens_est, updated_at)
                                             VALUES (:model, :day, 0, 0, 0, :now)
                                             ON CONFLICT (model, usage_day) DO NOTHING
                                             """;

    /** Counts a completion if it fits under both caps and no block is active. */
    private static final String RESERVE_COMPLETION = """
                                                     UPDATE ultima_ai_usage
                                                        SET requests = requests + 1,
                                                            tokens_est = tokens_est + :tokens,
                                                            updated_at = :now
                                                      WHERE model = :model AND usage_day = :day
                                                        AND requests < :cap
                                                        AND tokens_est + :tokens <= :tokenCap
                                                        AND (blocked_until IS NULL OR blocked_until <= :now)
                                                     """;

    /** Counts an embedding if it fits under its cap and no block is active. */
    private static final String RESERVE_EMBEDDING = """
                                                    UPDATE ultima_ai_usage
                                                       SET embed_requests = embed_requests + 1,
                                                           updated_at = :now
                                                     WHERE model = :model AND usage_day = :day
                                                       AND embed_requests < :cap
                                                       AND (blocked_until IS NULL OR blocked_until <= :now)
                                                    """;

    /** Reads the day's counters. */
    private static final String READ = """
                                       SELECT requests, embed_requests, tokens_est, blocked_until
                                         FROM ultima_ai_usage
                                        WHERE model = :model AND usage_day = :day
                                       """;

    /** Records a block, keeping the longer of two. */
    private static final String BLOCK = """
                                        UPDATE ultima_ai_usage
                                           SET blocked_until = GREATEST(COALESCE(blocked_until, :until), :until),
                                               updated_at = :now
                                         WHERE model = :model AND usage_day = :day
                                        """;

    /** Moves the day's estimated tokens by a signed delta, never below zero. */
    private static final String ADJUST = """
                                         UPDATE ultima_ai_usage
                                            SET tokens_est = GREATEST(0, tokens_est + :delta),
                                                updated_at = :now
                                          WHERE model = :model AND usage_day = :day
                                         """;

    /** The bind name of the day. */
    private static final String DAY = "day";

    /** The bind name of the current instant. */
    private static final String NOW = "now";

    /** The bind name of the model. */
    private static final String MODEL = "model";

    /** The client the statements run through. */
    private final DatabaseClient databaseClient;

    /**
     * Creates the ledger.
     *
     * @param client the client the statements run through.
     */
    public R2dbcAiUsageLedger(final DatabaseClient client) {

        this.databaseClient = Objects.requireNonNull(client, "client");
    }

    @Override
    public Mono<Boolean> reserve(
        final String model, final LocalDate day, final AiKind kind, final int tokens, final int requestCap,
        final long tokenCap, final Instant now) {

        final OffsetDateTime stamp = at(now);
        final Mono<Long> updated;

        if (kind == AiKind.EMBEDDING) {

            updated = databaseClient.sql(RESERVE_EMBEDDING)
                .bind(MODEL, model)
                .bind(DAY, day)
                .bind("cap", requestCap)
                .bind(NOW, stamp)
                .fetch()
                .rowsUpdated();
        } else {

            updated = databaseClient.sql(RESERVE_COMPLETION)
                .bind(MODEL, model)
                .bind(DAY, day)
                .bind("cap", requestCap)
                .bind("tokens", (long) tokens)
                .bind("tokenCap", tokenCap)
                .bind(NOW, stamp)
                .fetch()
                .rowsUpdated();
        }

        return ensureRow(model, day, stamp).then(updated).map(rows -> rows > 0);
    }

    @Override
    public Mono<Usage> usage(final String model, final LocalDate day) {

        return databaseClient.sql(READ)
            .bind(MODEL, model)
            .bind(DAY, day)
            .map(row -> new Usage(Objects.requireNonNullElse(row.get("requests", Integer.class), 0),
                Objects.requireNonNullElse(row.get("embed_requests", Integer.class), 0),
                Objects.requireNonNullElse(row.get("tokens_est", Long.class), 0L),
                instant(row.get("blocked_until", OffsetDateTime.class))))
            .one()
            .defaultIfEmpty(Usage.NONE);
    }

    @Override
    public Mono<Void> blockUntil(final String model, final LocalDate day, final Instant until) {

        final OffsetDateTime stamp = at(until);

        return ensureRow(model, day, stamp).then(databaseClient.sql(BLOCK)
            .bind(MODEL, model)
            .bind(DAY, day)
            .bind("until", stamp)
            .bind(NOW, OffsetDateTime.now(ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .then());
    }

    @Override
    public Mono<Void> adjustTokens(final String model, final LocalDate day, final long delta) {

        return databaseClient.sql(ADJUST)
            .bind(MODEL, model)
            .bind(DAY, day)
            .bind("delta", delta)
            .bind(NOW, OffsetDateTime.now(ZoneOffset.UTC))
            .fetch()
            .rowsUpdated()
            .then();
    }

    private Mono<Void> ensureRow(final String model, final LocalDate day, final OffsetDateTime now) {

        return databaseClient.sql(ENSURE_ROW)
            .bind(MODEL, model)
            .bind(DAY, day)
            .bind(NOW, now)
            .fetch()
            .rowsUpdated()
            .then();
    }

    private static OffsetDateTime at(final Instant instant) {

        return instant.atOffset(ZoneOffset.UTC);
    }

    private static @Nullable Instant instant(final @Nullable OffsetDateTime value) {

        if (value == null) {

            return null;
        }

        return value.toInstant();
    }
}
