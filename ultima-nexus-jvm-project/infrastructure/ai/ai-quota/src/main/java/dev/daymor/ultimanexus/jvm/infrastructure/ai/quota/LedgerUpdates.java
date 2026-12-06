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

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/**
 * Applies the provider's feedback to the counters: 429 answers as blocks, reported usage as settled tokens.
 */
final class LedgerUpdates {

    /** The log. */
    private static final Logger LOGGER = LoggerFactory.getLogger(LedgerUpdates.class);

    /** How many times the backoff may double. */
    private static final int MAX_DOUBLINGS = 6;

    /** The rules. */
    private final QuotaPolicy policy;

    /** The counters the block is recorded in. */
    private final AiUsageLedger ledger;

    /** The in-memory pace of each model. */
    private final RateGates gates;

    LedgerUpdates(final QuotaPolicy quotaPolicy, final AiUsageLedger usageLedger, final RateGates paces) {

        this.policy = quotaPolicy;
        this.ledger = usageLedger;
        this.gates = paces;
    }

    Mono<Instant>
        record(final Instant now, final String model, final RateLimitKind kind, final @Nullable Duration retryAfter) {

        final LocalDate day = ResetCalendar.dayOf(now, policy.resetZone());
        final int run = gates.of(model).rateLimited();
        final Candidate candidate = candidateOf(model);

        return ledger.usage(model, day).flatMap(usage -> {

            final int cap = candidate.requestCap(policy.safetyMargin());
            final int used = candidate.usedBy(usage);
            final boolean limitWrong = kind == RateLimitKind.PER_DAY && used < cap || run > 1 && retryAfter == null;
            final Instant until
                = blockEnd(now, ResetCalendar.nextMidnight(now, policy.resetZone()), run, limitWrong, retryAfter);

            report(model, used, cap, run, limitWrong, until);

            return ledger.blockUntil(model, day, until).thenReturn(until);
        });
    }

    Mono<Instant> overloaded(final Instant now, final String model, final @Nullable Duration retryAfter) {

        final LocalDate day = ResetCalendar.dayOf(now, policy.resetZone());
        final Instant until;

        if (retryAfter != null) {

            until = now.plus(retryAfter);
        } else {

            until = now.plus(policy.backoff());
        }

        if (LOGGER.isWarnEnabled()) {

            LOGGER.warn("The provider answered {} as unavailable or overloaded; the chain skips it until {}.", model,
                until);
        }
        return ledger.blockUntil(model, day, until).thenReturn(until);
    }

    private static void report(
        final String model, final int used, final int cap, final int run, final boolean limitWrong,
        final Instant until) {

        if (limitWrong) {

            LOGGER.warn(
                "The provider answered 429 for {} after {} requests today against a configured daily cap of {}"
                    + " (consecutive 429: {}). The configured limits are higher than the real ones: lower the"
                    + " limits of {} to the provider console's figures. Blocked until {}.",
                model, used, cap, run, model, until);
        } else {

            LOGGER.info("The provider answered 429 for {}; calls are blocked until {}.", model, until);
        }
    }

    private Candidate candidateOf(final String model) {

        if (model.equals(policy.embedding().id())) {

            return new Candidate(policy.embedding(), AiKind.EMBEDDING);
        }

        final ModelLimits known = policy.limitsOf(model);

        if (known != null) {

            return new Candidate(known, AiKind.COMPLETION);
        }

        return new Candidate(new ModelLimits(model, 1, 1, 0, true, true, false), AiKind.COMPLETION);
    }

    private Instant blockEnd(
        final Instant now, final Instant resetsAt, final int run, final boolean limitWrong,
        final @Nullable Duration retryAfter) {

        if (limitWrong) {

            return resetsAt;
        }

        if (retryAfter != null) {

            return now.plus(retryAfter);
        }

        final long factor = 1L << Math.min(run - 1, MAX_DOUBLINGS);

        return now.plus(policy.backoff().multipliedBy(factor));
    }

    Mono<Void> settle(final Instant now, final String model, final int estimated, final int actual) {

        if (actual <= 0 || actual == estimated) {

            return Mono.empty();
        }

        final long delta = (long) actual - estimated;

        if (delta > 0) {

            gates.of(model).addTokens(now, delta);
        }

        return ledger.adjustTokens(model, ResetCalendar.dayOf(now, policy.resetZone()), delta);
    }
}
