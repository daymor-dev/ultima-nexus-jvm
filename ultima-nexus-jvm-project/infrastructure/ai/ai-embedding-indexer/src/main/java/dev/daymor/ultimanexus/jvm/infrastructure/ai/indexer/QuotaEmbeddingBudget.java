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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

/**
 * Reads the allowance from the quota governor's embedding model: the requests left minus a reserve kept for the
 * searches users type.
 *
 * <p>
 * Reading the status spends nothing. One batch is one embedding request, so the allowance is a number of batches. When
 * none is left, it says when the model's quota opens again.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingBudget budget = new QuotaEmbeddingBudget(governor, 20);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class QuotaEmbeddingBudget implements EmbeddingBudget {

    /** Reads the quota status. */
    private final Supplier<Mono<QuotaStatus>> statusReader;

    /** The requests kept for interactive use. */
    private final int reserve;

    /**
     * Creates the budget over the governor.
     *
     * @param quotaGovernor   the governor.
     * @param reserveRequests the embedding requests a sweep leaves for interactive use, not negative.
     */
    public QuotaEmbeddingBudget(final AiQuotaGovernor quotaGovernor, final int reserveRequests) {

        this(Objects.requireNonNull(quotaGovernor, "governor")::status, reserveRequests);
    }

    /**
     * Creates the budget over a status reader.
     *
     * @param reader          reads the quota status.
     * @param reserveRequests the requests kept for interactive use.
     */
    QuotaEmbeddingBudget(final Supplier<Mono<QuotaStatus>> reader, final int reserveRequests) {

        if (reserveRequests < 0) {

            throw new IllegalArgumentException("reserveRequests must not be negative");
        }
        this.statusReader = reader;
        this.reserve = reserveRequests;
    }

    @Override
    public Mono<IndexAllowance> allowance() {

        return Mono.defer(statusReader).map(status -> of(status.embedding()));
    }

    private IndexAllowance of(final ModelQuota quota) {

        final long usable = Math.max(0, (long) quota.remaining() - reserve);

        if (quota.available() && usable > 0) {

            return new IndexAllowance((int) Math.min(Integer.MAX_VALUE, usable), null);
        }
        return IndexAllowance.none(opensAt(quota));
    }

    private Instant opensAt(final ModelQuota quota) {

        final Instant blocked = quota.blockedUntil();

        if (blocked != null && quota.remaining() > reserve && blocked.isBefore(quota.resetsAt())) {

            return blocked;
        }
        return quota.resetsAt();
    }
}
