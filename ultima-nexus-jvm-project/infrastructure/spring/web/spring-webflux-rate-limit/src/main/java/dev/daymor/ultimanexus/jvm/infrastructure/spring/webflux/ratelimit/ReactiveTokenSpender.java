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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import java.time.Duration;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;

/**
 * Spends a token for a reactive exchange, waiting for the refill without holding a thread when the policy throttles.
 *
 * <p>
 * A refused attempt under a {@code THROTTLE} policy is delayed by the refill the bucket reported and spent again,
 * until a token is spent or the {@link RateLimitThrottle} cap is used up. Retrying rather than reserving keeps this
 * working over any {@link BucketProvider}, through its non-blocking {@code tryConsume}; each retry spends the wait
 * it served out of the budget, so the loop always ends within the cap.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveTokenSpender {

    private ReactiveTokenSpender() {

        // Not instantiable
    }

    /**
     * Spends a token, waiting for its refill when the policy throttles.
     *
     * @param  buckets   The bucket backend.
     * @param  bucketKey The bucket the request counts against.
     * @param  policy    The policy in force.
     * @param  throttle  Caps how long the request may wait.
     * @return           The verdict of the last attempt, once the backend has answered.
     */
    static Mono<RateLimitVerdict> spend(
        final BucketProvider buckets, final String bucketKey, final RateLimitPolicy policy,
        final RateLimitThrottle throttle) {

        return attempt(buckets, new Attempt(bucketKey, policy, throttle), throttle.maxWait().toNanos());
    }

    /**
     * One attempt, followed by a delayed retry while the budget allows.
     *
     * @param  buckets     The bucket backend.
     * @param  attempt     What is being spent.
     * @param  budgetNanos How much of the cap is left.
     * @return             The verdict of the last attempt.
     */
    private static
        Mono<RateLimitVerdict> attempt(final BucketProvider buckets, final Attempt attempt, final long budgetNanos) {

        return Mono.fromCompletionStage(() -> buckets.tryConsume(attempt.bucketKey(), attempt.policy()))
            .flatMap(probe -> {

                if (!attempt.throttle().waitsFor(attempt.policy(), probe, budgetNanos)) {

                    return Mono.just(RateLimitVerdict.of(attempt.policy(), probe));
                }
                final long refill = probe.getNanosToWaitForRefill();

                return Mono.delay(Duration.ofNanos(refill))
                    .then(Mono.defer(() -> attempt(buckets, attempt, budgetNanos - refill)));
            });
    }

    /**
     * What one request is spending, carried unchanged across its retries.
     *
     * @param bucketKey The bucket the request counts against.
     * @param policy    The policy in force.
     * @param throttle  Caps how long the request may wait.
     */
    private record Attempt(String bucketKey, RateLimitPolicy policy, RateLimitThrottle throttle) {}
}
