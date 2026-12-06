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
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The rules the governor enforces.
 *
 * <p>
 * The chain is tried in order, so the best free model goes first and the
 * largest daily budget goes last. Embeddings have no chain: vectors of
 * different models are never comparable, so one model serves them all.
 * </p>
 *
 * {@snippet :
 *
 * QuotaPolicy policy = new QuotaPolicy(chain, embeddingLimits, 0.9, Duration.ofSeconds(15), Duration.ofMinutes(1),
 *     ZoneId.of("America/Los_Angeles"));
 * }
 *
 * @param  chain        the chat models, best first; never empty.
 * @param  embedding    the single embedding model and its limits.
 * @param  safetyMargin the fraction of each limit the governor spends, in {@code (0, 1]}.
 * @param  maxWait      the longest a call waits for a request slot of one model before the chain moves on.
 * @param  backoff      the first block after a minute-level 429 without a retry hint, doubled for each repeat.
 * @param  resetZone    the zone whose midnight resets the daily counts.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record QuotaPolicy(
    List<ModelLimits> chain, ModelLimits embedding, double safetyMargin, Duration maxWait, Duration backoff,
    ZoneId resetZone) {

    /** Rejects an empty chain or a margin outside {@code (0, 1]}. */
    public QuotaPolicy {

        chain = List.copyOf(chain);
        Objects.requireNonNull(embedding, "embedding");
        Objects.requireNonNull(maxWait, "maxWait");
        Objects.requireNonNull(backoff, "backoff");
        Objects.requireNonNull(resetZone, "resetZone");

        if (chain.isEmpty() || safetyMargin <= 0 || safetyMargin > 1) {

            throw new IllegalArgumentException("a policy needs a non-empty chain and a safety margin in (0, 1]");
        }
    }

    /**
     * Finds a chat model of the chain.
     *
     * {@snippet :
     *
     * ModelLimits limits = policy.limitsOf("gemma-4-31b-it");
     * }
     *
     * @param  model the model id.
     * @return       its limits, or {@code null} when the model is not in the chain.
     */
    public @Nullable ModelLimits limitsOf(final String model) {

        for (final ModelLimits candidate: chain) {

            if (candidate.id().equals(model)) {

                return candidate;
            }
        }

        return null;
    }
}
