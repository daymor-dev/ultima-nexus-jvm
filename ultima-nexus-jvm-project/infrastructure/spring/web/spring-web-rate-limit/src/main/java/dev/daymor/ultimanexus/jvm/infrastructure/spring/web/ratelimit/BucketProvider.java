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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;

/**
 * Service provider interface that supplies the {@link Bucket} for a
 * given bucket key under a resolved {@link RateLimitPolicy}.
 *
 * <p>
 * This is the backend abstraction: a local Caffeine-backed provider
 * for single-instance deployments and a Redis-backed provider (via
 * Bucket4j's compare-and-swap proxy manager) for clustered ones both
 * implement it. The framework ships the Caffeine provider as the
 * default and the Redis provider behind a property; applications can
 * register their own {@code @Bean BucketProvider} to plug in any
 * other Bucket4j distributed backend.
 * </p>
 *
 * <p>
 * Implementations MUST be thread-safe. The
 * {@link #resolveBucket(String, RateLimitPolicy)} method is invoked
 * on every rate-limited request and is expected to be cheap —
 * distributed providers proxy the bucket state rather than holding
 * it in heap.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitPolicy
 * @since  0.9.0
 */
public interface BucketProvider {

    /**
     * Returns the {@link Bucket} that holds the token state for the
     * given key under the given policy, creating it on first access.
     *
     * @param  bucketKey the fully-qualified bucket key (scope plus
     *                   client identifier); never {@code null} or
     *                   blank.
     * @param  policy    the resolved rate-limit policy whose
     *                   bandwidth the bucket is configured with;
     *                   never {@code null}.
     * @return           the bucket for that key; never {@code null}.
     */
    Bucket resolveBucket(String bucketKey, RateLimitPolicy policy);

    /**
     * Spends one token from the bucket for the key without blocking the calling thread — the path the reactive
     * filters take, since they run on an event loop.
     *
     * <p>
     * The default spends it at once from {@link #resolveBucket(String, RateLimitPolicy)}, which suits a bucket
     * held in heap. A provider whose bucket state lives across the network overrides it with its backend's
     * asynchronous proxy, so the round trip completes the stage instead of holding the thread.
     * </p>
     *
     * {@snippet :
     *
     * Mono<ConsumptionProbe> probe = Mono.fromCompletionStage(() -> buckets.tryConsume(key, policy));
     * }
     *
     * @param  bucketKey the fully-qualified bucket key.
     * @param  policy    the resolved rate-limit policy.
     * @return           the outcome, completed once the backend has answered.
     */
    default CompletionStage<ConsumptionProbe> tryConsume(final String bucketKey, final RateLimitPolicy policy) {

        return CompletableFuture.completedFuture(resolveBucket(bucketKey, policy).tryConsumeAndReturnRemaining(1L));
    }

    /**
     * Builds the Bucket4j {@link BucketConfiguration} for a policy —
     * a single greedy-refill bandwidth whose capacity is the policy
     * capacity (steady count plus burst) and whose refill is the
     * steady count per window. Shared by every provider so the
     * bandwidth semantics are identical across backends.
     *
     * @param  policy the resolved policy.
     * @return        the equivalent Bucket4j configuration.
     */
    static BucketConfiguration configurationFor(final RateLimitPolicy policy) {

        final Duration window = policy.windowDuration();
        final Bandwidth bandwidth
            = Bandwidth.builder().capacity(policy.capacity()).refillGreedy(policy.refillTokens(), window).build();
        return BucketConfiguration.builder().addLimit(bandwidth).build();
    }
}
