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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Reads the quota state of every model from the ledger.
 */
final class QuotaReport {

    /** The rules. */
    private final QuotaPolicy policy;

    /** The counters. */
    private final AiUsageLedger ledger;

    /** The clock. */
    private final Clock clock;

    QuotaReport(final QuotaPolicy quotaPolicy, final AiUsageLedger usageLedger, final Clock timeSource) {

        this.policy = quotaPolicy;
        this.ledger = usageLedger;
        this.clock = timeSource;
    }

    Mono<QuotaStatus> status() {

        return Mono.defer(() -> {

            final Instant now = clock.instant();
            final LocalDate day = ResetCalendar.dayOf(now, policy.resetZone());
            final Instant resets = ResetCalendar.nextMidnight(now, policy.resetZone());
            final List<Candidate> all = new ArrayList<>();

            for (final ModelLimits model: policy.chain()) {

                all.add(new Candidate(model, AiKind.COMPLETION));
            }

            all.add(new Candidate(policy.embedding(), AiKind.EMBEDDING));

            return Flux.fromIterable(all)
                .concatMap(candidate -> ledger.usage(candidate.model(), day)
                    .map(usage -> quotaOf(candidate, usage, now, resets)))
                .collectList()
                .map(quotas -> QuotaStatus.of(quotas.subList(0, quotas.size() - 1), quotas.getLast(), now));
        });
    }

    private ModelQuota quotaOf(
        final Candidate candidate, final AiUsageLedger.Usage usage, final Instant now, final Instant resets) {

        final int used = candidate.usedBy(usage);
        final int cap = candidate.requestCap(policy.safetyMargin());

        return new ModelQuota(candidate.model(), used, Math.max(0, cap - used), cap, resets,
            activeBlock(now, usage.blockedUntil()));
    }

    private static @Nullable Instant activeBlock(final Instant now, final @Nullable Instant blockedUntil) {

        if (blockedUntil == null || !blockedUntil.isAfter(now)) {

            return null;
        }

        return blockedUntil;
    }
}
