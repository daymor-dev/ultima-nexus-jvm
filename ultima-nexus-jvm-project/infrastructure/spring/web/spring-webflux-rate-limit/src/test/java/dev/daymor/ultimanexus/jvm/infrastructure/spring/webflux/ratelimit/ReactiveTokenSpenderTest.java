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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.local.LocalBucketBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitWindow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactiveTokenSpender}, the non-blocking wait behind a
 * {@code THROTTLE} policy on the reactive stack.
 *
 * <p>
 * The buckets refill on the wall clock, so the throttled cases use a rate of
 * ten tokens a second: the wait is a tenth of a second, short enough for a unit
 * test and long enough that an exhausted bucket is really empty.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveTokenSpenderTest {

    /** Tokens a second the fast policies refill. */
    private static final long FAST_RATE = 10L;

    /** The bucket every case spends from. */
    private static final String BUCKET_KEY = "spender-test";

    /** Longer than any wait a case may serve, so a hung retry fails the test instead of stalling it. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** The bucket backend. */
    private final LocalBucketProvider buckets = new LocalBucketProvider();

    @Test
    @DisplayName("Should spend at once while tokens remain")
    void shouldSpendAtOnceWhileTokensRemain() {

        // Act
        final RateLimitVerdict verdict = spend(policy(RateLimitPolicy.ExceedAction.THROTTLE, RateLimitWindow.SECOND),
            RateLimitThrottle.defaults());

        // Assert
        assertThat(verdict.allowed()).isTrue();
        assertThat(verdict.remaining()).isEqualTo(FAST_RATE - 1);
    }

    @Test
    @DisplayName("Should admit a throttled request once its token refills")
    void shouldAdmitThrottledRequestOnceTokenRefills() {

        // Arrange
        final RateLimitPolicy policy = policy(RateLimitPolicy.ExceedAction.THROTTLE, RateLimitWindow.SECOND);
        exhaust(policy);

        // Act
        final RateLimitVerdict verdict = spend(policy, RateLimitThrottle.defaults());

        // Assert
        assertThat(verdict.allowed()).as("a throttled caller was refused instead of waiting").isTrue();
        assertThat(verdict.remaining()).isZero();
    }

    @Test
    @DisplayName("Should refuse at once under a rejecting policy")
    void shouldRefuseAtOnceUnderRejectingPolicy() {

        // Arrange
        final RateLimitPolicy policy = policy(RateLimitPolicy.ExceedAction.REJECT, RateLimitWindow.SECOND);
        exhaust(policy);

        // Act
        final RateLimitVerdict verdict = spend(policy, RateLimitThrottle.defaults());

        // Assert
        assertThat(verdict.allowed()).isFalse();
    }

    @Test
    @DisplayName("Should refuse a throttled request whose refill lies beyond the maximum wait")
    void shouldRefuseThrottledRequestBeyondMaximumWait() {

        // Arrange — a token every six seconds, past a one-second cap
        final RateLimitPolicy policy = policy(RateLimitPolicy.ExceedAction.THROTTLE, RateLimitWindow.MINUTE);
        exhaust(policy);

        // Act
        final RateLimitVerdict verdict = spend(policy, new RateLimitThrottle(Duration.ofSeconds(1)));

        // Assert
        assertThat(verdict.allowed()).isFalse();
        assertThat(verdict.retryAfterSeconds()).isPositive();
    }

    private RateLimitVerdict spend(final RateLimitPolicy policy, final RateLimitThrottle throttle) {

        return ReactiveTokenSpender.spend(buckets, BUCKET_KEY, policy, throttle).block(TIMEOUT);
    }

    private void exhaust(final RateLimitPolicy policy) {

        buckets.resolveBucket(BUCKET_KEY, policy).tryConsume(policy.capacity());
    }

    private static RateLimitPolicy policy(final RateLimitPolicy.ExceedAction onExceed, final RateLimitWindow window) {

        return new RateLimitPolicy(FAST_RATE, FAST_RATE, window, onExceed);
    }

    /** An in-memory bucket backend, so the test needs no cache library. */
    private static final class LocalBucketProvider implements BucketProvider {

        /** The buckets handed out so far. */
        private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

        @Override
        public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

            return buckets.computeIfAbsent(bucketKey, key -> new LocalBucketBuilder().addLimit(
                limit -> limit.capacity(policy.capacity()).refillGreedy(policy.refillTokens(), policy.windowDuration()))
                .build());
        }
    }
}
