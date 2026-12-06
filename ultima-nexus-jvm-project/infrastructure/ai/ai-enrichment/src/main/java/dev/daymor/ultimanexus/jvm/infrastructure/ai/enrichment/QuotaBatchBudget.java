/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

/**
 * A budget read from the quota governor: the requests left on the available chat models, minus a reserve kept for
 * interactive use.
 *
 * {@snippet :
 *
 * BatchBudget budget = new QuotaBatchBudget(governor, 10);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class QuotaBatchBudget implements BatchBudget {

    /** Reads the status of the governor. */
    private final Supplier<Mono<QuotaStatus>> statusReader;

    /** The requests never given to a sweep. */
    private final int reserve;

    /**
     * Creates the budget.
     *
     * @param quotaGovernor   the governor.
     * @param reserveRequests the requests kept for interactive use, not negative.
     */
    public QuotaBatchBudget(final AiQuotaGovernor quotaGovernor, final int reserveRequests) {

        this(Objects.requireNonNull(quotaGovernor, "governor")::status, reserveRequests);
    }

    QuotaBatchBudget(final Supplier<Mono<QuotaStatus>> reader, final int reserveRequests) {

        if (reserveRequests < 0) {

            throw new IllegalArgumentException("reserveRequests must not be negative");
        }
        this.statusReader = reader;
        this.reserve = reserveRequests;
    }

    @Override
    public Mono<Allowance> allowance() {

        return statusReader.get().map(this::of);
    }

    private Allowance of(final QuotaStatus status) {

        final long remaining
            = status.chat().stream().filter(ModelQuota::available).mapToLong(ModelQuota::remaining).sum();
        final long usable = Math.min(Integer.MAX_VALUE, Math.max(0, remaining - reserve));

        if (usable > 0) {

            return new Allowance((int) usable, null);
        }
        return Allowance.none(resumeOf(status));
    }

    private static Instant resumeOf(final QuotaStatus status) {

        final Instant known = status.resumeAt();

        if (known != null) {

            return known;
        }
        return status.chat()
            .stream()
            .map(ModelQuota::resetsAt)
            .min(Comparable::compareTo)
            .orElseThrow(() -> new IllegalStateException("the quota chain is empty"));
    }
}
