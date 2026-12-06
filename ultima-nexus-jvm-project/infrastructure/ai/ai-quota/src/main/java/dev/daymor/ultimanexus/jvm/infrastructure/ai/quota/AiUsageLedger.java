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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * Where the day's usage of each model is counted, atomically.
 *
 * <p>
 * The port the storage hides behind: an R2DBC table, a JDBC table or memory
 * can implement it. {@link #reserve} must check the caps and count in one
 * step, so two instances, or a restart between a read and a write, cannot
 * overshoot a cap.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Boolean> counted
 *     = ledger.reserve("gemini-3.5-flash-lite", day, AiKind.COMPLETION, 400, 450, Long.MAX_VALUE, now);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface AiUsageLedger {

    /**
     * Counts one request if, and only if, it fits under the caps and calls are not blocked, in one atomic step.
     *
     * {@snippet :
     *
     * Mono<Boolean> counted = ledger.reserve(model, day, AiKind.EMBEDDING, 0, 90, Long.MAX_VALUE, now);
     * }
     *
     * @param  model      the model.
     * @param  day        the day in the reset zone.
     * @param  kind       which counter the request is counted against.
     * @param  tokens     the estimated tokens (ignored for an embedding).
     * @param  requestCap the request count that must not be reached (exclusive).
     * @param  tokenCap   the token total that must not be exceeded.
     * @param  now        the current instant, to test the block against.
     * @return            {@code true} when the request was counted.
     */
    Mono<Boolean>
        reserve(String model, LocalDate day, AiKind kind, int tokens, int requestCap, long tokenCap, Instant now);

    /**
     * Reads the day's usage; a day with no row reads as zero.
     *
     * {@snippet :
     *
     * Mono<AiUsageLedger.Usage> usage = ledger.usage(model, day);
     * }
     *
     * @param  model the model.
     * @param  day   the day in the reset zone.
     * @return       the usage.
     */
    Mono<Usage> usage(String model, LocalDate day);

    /**
     * Refuses calls until the given instant, keeping the longer of two blocks.
     *
     * {@snippet :
     *
     * Mono<Void> blocked = ledger.blockUntil(model, day, now.plusSeconds(60));
     * }
     *
     * @param  model the model.
     * @param  day   the day in the reset zone.
     * @param  until when calls may resume.
     * @return       completes once recorded.
     */
    Mono<Void> blockUntil(String model, LocalDate day, Instant until);

    /**
     * Moves the day's estimated token count by the difference between the provider's figure and the estimate,
     * never below zero.
     *
     * {@snippet :
     *
     * Mono<Void> settled = ledger.adjustTokens(model, day, -120L);
     * }
     *
     * @param  model the model.
     * @param  day   the day in the reset zone.
     * @param  delta the signed change; negative when the estimate was too high.
     * @return       completes once recorded.
     */
    Mono<Void> adjustTokens(String model, LocalDate day, long delta);

    /**
     * One day's counters.
     *
     * {@snippet :
     *
     * AiUsageLedger.Usage none = AiUsageLedger.Usage.NONE;
     * }
     *
     * @param requests      completion requests counted.
     * @param embedRequests embedding requests counted.
     * @param tokensEst     estimated tokens counted.
     * @param blockedUntil  the block, or {@code null}.
     */
    record Usage(int requests, int embedRequests, long tokensEst, @Nullable Instant blockedUntil) {

        /** A day nothing has been counted on. */
        public static final Usage NONE = new Usage(0, 0, 0L, null);
    }
}
