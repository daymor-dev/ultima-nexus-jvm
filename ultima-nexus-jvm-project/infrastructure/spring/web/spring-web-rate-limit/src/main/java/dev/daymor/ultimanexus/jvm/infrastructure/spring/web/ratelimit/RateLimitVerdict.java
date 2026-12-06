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

import java.util.concurrent.TimeUnit;

import io.github.bucket4j.ConsumptionProbe;

/**
 * What one attempt to spend a token decided, in the units the response headers
 * carry.
 *
 * <p>
 * Every enforcement point — the handler interceptor, the reactive filter and
 * both route filters — answers with the same IETF {@code RateLimit-Limit},
 * {@code RateLimit-Remaining} and {@code RateLimit-Reset} headers and, on a
 * refusal, the same {@code Retry-After}. Computing those numbers in one place
 * is what keeps a caller from being able to tell which one refused it.
 * </p>
 *
 * {@snippet :
 *
 * final ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
 * final RateLimitVerdict verdict = RateLimitVerdict.of(policy, probe);
 *
 * response.setHeader(RateLimitVerdict.LIMIT_HEADER, Long.toString(verdict.limit()));
 * }
 *
 * @param  allowed           Whether the token was spent and the request may
 *                           proceed.
 * @param  limit             The bucket capacity the policy grants.
 * @param  remaining         The tokens left after this attempt; never negative.
 * @param  resetSeconds      Seconds until a token is available again; {@code 0}
 *                           when one already is, otherwise at least {@code 1}.
 * @param  retryAfterSeconds The wait a refused caller is told to honour; at
 *                           least {@code 1}.
 * @author                   Malcolm Rozé
 * @see                      RateLimitPolicy
 * @since                    0.9.0
 */
public record RateLimitVerdict(boolean allowed, long limit, long remaining, long resetSeconds, long retryAfterSeconds) {

    /** IETF draft header advertising the bucket capacity. */
    public static final String LIMIT_HEADER = "RateLimit-Limit";

    /** IETF draft header advertising the remaining tokens. */
    public static final String REMAINING_HEADER = "RateLimit-Remaining";

    /** IETF draft header advertising seconds until a token is available again. */
    public static final String RESET_HEADER = "RateLimit-Reset";

    /** {@code Retry-After} is expressed in whole seconds; a sub-second wait is reported as one. */
    private static final long MIN_WAIT_SECONDS = 1L;

    /**
     * The verdict for a policy and the bucket's answer.
     *
     * @param  policy The policy in force.
     * @param  probe  What the bucket answered.
     * @return        The verdict.
     */
    public static RateLimitVerdict of(final RateLimitPolicy policy, final ConsumptionProbe probe) {

        final long reset = resetSeconds(probe.getNanosToWaitForRefill());

        return new RateLimitVerdict(probe.isConsumed(), policy.capacity(), Math.max(0L, probe.getRemainingTokens()),
            reset, Math.max(MIN_WAIT_SECONDS, reset));
    }

    /**
     * This refusal turned into an admission once a throttled request waited for its token.
     *
     * <p>
     * The waiting request spent the token that refilled, so none remains; the reset keeps the refill interval the
     * bucket reported, which is also how long the next token takes.
     * </p>
     *
     * @return The verdict of the admitted request.
     */
    public RateLimitVerdict admittedAfterWait() {

        return new RateLimitVerdict(true, limit, 0L, resetSeconds, retryAfterSeconds);
    }

    /**
     * Whole seconds until a token is available, reporting a wait shorter than a
     * second as one so a client told to wait is never told zero.
     *
     * @param  nanos The wait the bucket reported.
     * @return       The wait, in seconds.
     */
    private static long resetSeconds(final long nanos) {

        if (nanos <= 0) {

            return 0;
        }
        return Math.max(MIN_WAIT_SECONDS, TimeUnit.NANOSECONDS.toSeconds(nanos));
    }
}
