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
import reactor.core.publisher.Mono;

/**
 * Admits one request on one model: token window, request slot, then the ledger's atomic count.
 */
final class ModelAdmission {

    /** Milliseconds in a minute. */
    private static final long MINUTE_MILLIS = 60_000L;

    /** A minute. */
    private static final Duration MINUTE = Duration.ofMinutes(1);

    /** The rules. */
    private final QuotaPolicy rules;

    /** The counters. */
    private final AiUsageLedger ledger;

    /** The in-memory pace of each model. */
    private final RateGates gates;

    ModelAdmission(final QuotaPolicy quotaPolicy, final AiUsageLedger usageLedger, final RateGates paces) {

        this.rules = quotaPolicy;
        this.ledger = usageLedger;
        this.gates = paces;
    }

    Mono<Outcome> attempt(final Candidate candidate, final int tokens, final Instant now) {

        final RateGate gate = gates.of(candidate.model());
        final long tokenCap = (long) Math.floor(candidate.limits().tpm() * rules.safetyMargin());

        if (candidate.kind() == AiKind.COMPLETION && !gate.reserveTokens(now, tokens, tokenCap)) {

            return Mono.just(Outcome.refused(now.plus(MINUTE)));
        }

        final Duration interval
            = Duration.ofMillis(Math.max(1L, MINUTE_MILLIS / Math.max(1, candidate.limits().rpm())));
        final RateGate.Claim claim = gate.claim(now, interval, rules.maxWait());
        final Duration delay = claim.delay();

        if (delay == null) {

            return Mono.just(Outcome.refused(claim.opensAt()));
        }

        final String model = candidate.model();
        final LocalDate day = ResetCalendar.dayOf(now, rules.resetZone());

        return ledger
            .reserve(model, day, candidate.kind(), tokens, candidate.requestCap(rules.safetyMargin()), Long.MAX_VALUE,
                now)
            .flatMap(counted -> {

                if (counted) {

                    return Mono.just(Outcome.admitted(new Admission(delay, model)));
                }

                return ledger.usage(model, day).map(usage -> Outcome.refused(refusalEnd(usage.blockedUntil(), now)));
            });
    }

    private Instant refusalEnd(final @Nullable Instant blockedUntil, final Instant now) {

        // The statement says no without saying why: a block ends sooner than the day, so look before choosing.
        if (blockedUntil != null && blockedUntil.isAfter(now)) {

            return blockedUntil;
        }

        return ResetCalendar.nextMidnight(now, rules.resetZone());
    }

    /**
     * The outcome of an attempt.
     *
     * @param admission the permission, or {@code null} when the model refused.
     * @param opensAt   when the model may admit again, when it refused.
     */
    record Outcome(@Nullable Admission admission, Instant opensAt) {

        static Outcome admitted(final Admission admission) {

            return new Outcome(admission, Instant.MIN);
        }

        static Outcome refused(final Instant opensAt) {

            return new Outcome(null, opensAt);
        }
    }
}
