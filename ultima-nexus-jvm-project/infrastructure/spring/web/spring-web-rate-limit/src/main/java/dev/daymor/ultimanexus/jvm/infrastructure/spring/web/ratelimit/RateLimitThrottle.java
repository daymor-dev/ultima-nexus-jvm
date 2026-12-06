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
import java.util.Objects;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;

/**
 * How long a request limited with {@link RateLimitPolicy.ExceedAction#THROTTLE} may wait for a token before it is
 * refused.
 *
 * <p>
 * A throttled request that finds its bucket empty waits for the refill the bucket reports, then proceeds. The wait
 * is capped here for every enforcement point at once: when the refill lies further away than {@link #maxWait()},
 * the request is refused with {@code 429 Too Many Requests} exactly as a {@code REJECT} policy refuses it. The cap is
 * what keeps a flood of throttled callers from holding request capacity without limit, which is why it is one
 * deployment-wide setting rather than a per-endpoint one.
 * </p>
 *
 * <p>
 * The servlet stack waits through {@link #spend(Bucket, RateLimitPolicy)}, which reserves the next token with
 * Bucket4j's blocking API and parks the request thread until it refills — cheap on virtual threads, and bounded on a
 * platform pool by the cap. The reactive stack never blocks: it asks {@link #waitsFor(RateLimitPolicy,
 * ConsumptionProbe, long)} whether a refused attempt may wait, delays the exchange by the reported refill, and spends
 * again.
 * </p>
 *
 * {@snippet :
 *
 * final RateLimitThrottle throttle = new RateLimitThrottle(Duration.ofSeconds(2));
 *
 * final RateLimitVerdict verdict = throttle.spend(bucket, policy);
 * }
 *
 * @param  maxWait The longest a throttled request waits for a token; {@link Duration#ZERO} makes a throttled policy
 *                 refuse at once, like {@code REJECT}.
 * @author         Malcolm Rozé
 * @see            RateLimitPolicy.ExceedAction#THROTTLE
 * @since          0.9.0
 */
public record RateLimitThrottle(Duration maxWait) {

    /** The cap applied when none is configured: long enough to absorb a short burst, short enough to fail fast. */
    public static final Duration DEFAULT_MAX_WAIT = Duration.ofSeconds(5);

    /** Tokens one request spends. */
    private static final long ONE_TOKEN = 1L;

    /**
     * Validates the cap.
     *
     * @param maxWait The longest a throttled request waits; never negative.
     */
    public RateLimitThrottle {

        Objects.requireNonNull(maxWait, "maxWait");

        if (maxWait.isNegative()) {

            throw new IllegalArgumentException("The throttle's maximum wait must not be negative, got " + maxWait);
        }
    }

    /**
     * The throttle with the {@link #DEFAULT_MAX_WAIT default cap}.
     *
     * @return The default throttle.
     */
    public static RateLimitThrottle defaults() {

        return new RateLimitThrottle(DEFAULT_MAX_WAIT);
    }

    /**
     * Whether a refused attempt may wait for its refill instead of being refused.
     *
     * @param  policy      The policy in force.
     * @param  probe       What the bucket answered.
     * @param  budgetNanos How much of the cap is left for this request, in nanoseconds.
     * @return             Whether the policy throttles and the refill lies within the budget.
     */
    public boolean waitsFor(final RateLimitPolicy policy, final ConsumptionProbe probe, final long budgetNanos) {

        final long refill = probe.getNanosToWaitForRefill();

        return policy.onExceed() == RateLimitPolicy.ExceedAction.THROTTLE
            && !probe.isConsumed()
            && refill > 0
            && refill <= budgetNanos;
    }

    /**
     * Spends a token on the servlet stack, waiting for the refill when the policy throttles.
     *
     * <p>
     * The wait reserves the next token rather than retrying: concurrent waiters are served in arrival order, and a
     * reservation that would end beyond the cap is declined at once without spending anything.
     * </p>
     *
     * @param  bucket The bucket the request counts against.
     * @param  policy The policy in force.
     * @return        The verdict; allowed when a token was spent at once or after the wait.
     */
    public RateLimitVerdict spend(final Bucket bucket, final RateLimitPolicy policy) {

        final ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(ONE_TOKEN);
        final RateLimitVerdict verdict = RateLimitVerdict.of(policy, probe);

        if (waitsFor(policy, probe, maxWait.toNanos()) && awaitToken(bucket)) {

            return verdict.admittedAfterWait();
        }
        return verdict;
    }

    /**
     * Reserves the next token and parks the thread until it refills.
     *
     * @param  bucket The bucket.
     * @return        Whether the token was spent within the cap; {@code false} when the thread was interrupted, which
     *                is refused like any other request that cannot be served in time.
     */
    private boolean awaitToken(final Bucket bucket) {

        try {

            return bucket.asBlocking().tryConsume(ONE_TOKEN, maxWait);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
            return false;
        }
    }
}
