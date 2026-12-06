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
import java.util.concurrent.TimeUnit;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class RateLimitThrottleTest {

    /** The cap applied when none is configured, in seconds. */
    private static final long DEFAULT_WAIT_SECONDS = 5L;

    /** Tokens a second the fast policy refills: an exhausted bucket refills in a tenth of a second. */
    private static final long FAST_RATE = 10L;

    /** A refill a tenth of a second away, in nanoseconds. */
    private static final long TENTH_OF_A_SECOND = TimeUnit.MILLISECONDS.toNanos(100);

    /** A throttled policy refilling ten tokens a second. */
    private static final RateLimitPolicy FAST_THROTTLED
        = new RateLimitPolicy(FAST_RATE, FAST_RATE, RateLimitWindow.SECOND, RateLimitPolicy.ExceedAction.THROTTLE);

    /** A throttled policy refilling one token a minute — far beyond any sensible wait. */
    private static final RateLimitPolicy SLOW_THROTTLED
        = new RateLimitPolicy(1L, 1L, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.THROTTLE);

    /** The same fast rate, refusing instead of waiting. */
    private static final RateLimitPolicy FAST_REJECTING
        = new RateLimitPolicy(FAST_RATE, FAST_RATE, RateLimitWindow.SECOND, RateLimitPolicy.ExceedAction.REJECT);

    @Test
    @DisplayName("Should cap the wait at five seconds by default")
    void shouldCapWaitAtFiveSecondsByDefault() {

        assertThat(RateLimitThrottle.defaults().maxWait()).isEqualTo(Duration.ofSeconds(DEFAULT_WAIT_SECONDS));
    }

    @Test
    @DisplayName("Should refuse a negative maximum wait")
    void shouldRefuseNegativeMaximumWait() {

        assertThatIllegalArgumentException().isThrownBy(() -> new RateLimitThrottle(Duration.ofSeconds(-1)));
    }

    @Test
    @DisplayName("Should wait for a refill within the budget under a throttled policy")
    void shouldWaitForRefillWithinBudget() {

        final ConsumptionProbe refused = ConsumptionProbe.rejected(0L, TENTH_OF_A_SECOND, TENTH_OF_A_SECOND);

        assertThat(RateLimitThrottle.defaults().waitsFor(FAST_THROTTLED, refused, TENTH_OF_A_SECOND)).isTrue();
    }

    @Test
    @DisplayName("Should not wait for a refill beyond the budget")
    void shouldNotWaitForRefillBeyondBudget() {

        final ConsumptionProbe refused = ConsumptionProbe.rejected(0L, TENTH_OF_A_SECOND, TENTH_OF_A_SECOND);

        assertThat(RateLimitThrottle.defaults().waitsFor(FAST_THROTTLED, refused, TENTH_OF_A_SECOND - 1)).isFalse();
    }

    @Test
    @DisplayName("Should never wait under a rejecting policy")
    void shouldNeverWaitUnderRejectingPolicy() {

        final ConsumptionProbe refused = ConsumptionProbe.rejected(0L, TENTH_OF_A_SECOND, TENTH_OF_A_SECOND);

        assertThat(RateLimitThrottle.defaults().waitsFor(FAST_REJECTING, refused, Long.MAX_VALUE)).isFalse();
    }

    @Test
    @DisplayName("Should not wait when the token was spent")
    void shouldNotWaitWhenTokenWasSpent() {

        final ConsumptionProbe spent = ConsumptionProbe.consumed(0L, TENTH_OF_A_SECOND);

        assertThat(RateLimitThrottle.defaults().waitsFor(FAST_THROTTLED, spent, Long.MAX_VALUE)).isFalse();
    }

    @Test
    @DisplayName("Should admit a throttled request once its token refills")
    void shouldAdmitThrottledRequestOnceTokenRefills() {

        final Bucket bucket = exhausted(FAST_THROTTLED);

        final RateLimitVerdict verdict = RateLimitThrottle.defaults().spend(bucket, FAST_THROTTLED);

        assertThat(verdict.allowed()).isTrue();
        assertThat(verdict.remaining()).isZero();
    }

    @Test
    @DisplayName("Should refuse a throttled request whose refill lies beyond the maximum wait")
    void shouldRefuseThrottledRequestBeyondMaximumWait() {

        final Bucket bucket = exhausted(SLOW_THROTTLED);

        final RateLimitVerdict verdict = RateLimitThrottle.defaults().spend(bucket, SLOW_THROTTLED);

        assertThat(verdict.allowed()).isFalse();
        assertThat(verdict.retryAfterSeconds()).isPositive();
    }

    @Test
    @DisplayName("Should refuse at once under a zero maximum wait")
    void shouldRefuseAtOnceUnderZeroMaximumWait() {

        final Bucket bucket = exhausted(FAST_THROTTLED);

        final RateLimitVerdict verdict = new RateLimitThrottle(Duration.ZERO).spend(bucket, FAST_THROTTLED);

        assertThat(verdict.allowed()).isFalse();
    }

    @Test
    @DisplayName("Should refuse and keep the interrupt when the waiting thread is interrupted")
    void shouldRefuseAndKeepInterruptWhenInterrupted() {

        final Bucket bucket = exhausted(FAST_THROTTLED);
        Thread.currentThread().interrupt();

        final RateLimitVerdict verdict = RateLimitThrottle.defaults().spend(bucket, FAST_THROTTLED);

        assertThat(verdict.allowed()).isFalse();
        assertThat(Thread.interrupted()).isTrue();
    }

    private static Bucket exhausted(final RateLimitPolicy policy) {

        final Bucket bucket
            = Bucket.builder().addLimit(BucketProvider.configurationFor(policy).getBandwidths()[0]).build();
        bucket.tryConsume(policy.capacity());
        return bucket;
    }
}
