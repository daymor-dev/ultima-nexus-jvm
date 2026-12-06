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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy.ExceedAction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateLimitPolicyTest {

    /** Default {@code onExceed} token used across the parse cases. */
    private static final String REJECT = "REJECT";

    /** Steady-rate expression of 100 tokens per minute. */
    private static final String HUNDRED_PER_MINUTE = "100/minute";

    /** Steady-rate expression of 10 tokens per second. */
    private static final String TEN_PER_SECOND = "10/second";

    /** Steady-rate expression of 1 token per hour. */
    private static final String ONE_PER_HOUR = "1/hour";

    /** Expected token count for {@link #HUNDRED_PER_MINUTE}. */
    private static final long HUNDRED = 100L;

    /** Expected token count for {@link #TEN_PER_SECOND}. */
    private static final long TEN = 10L;

    /** Expected capacity when ten tokens carry a five-token burst. */
    private static final long FIFTEEN = 15L;

    /** Burst allowance shared by the burst cases. */
    private static final int BURST_FIVE = 5;

    @Test
    void shouldParseSteadyRateWhenExpressionIsWellFormed() {

        final RateLimitPolicy policy = RateLimitPolicy.parse(HUNDRED_PER_MINUTE, 0, REJECT);

        assertThat(policy).isNotNull();
        assertThat(policy.refillTokens()).isEqualTo(HUNDRED);
        assertThat(policy.capacity()).isEqualTo(HUNDRED);
        assertThat(policy.window()).isEqualTo(RateLimitWindow.MINUTE);
        assertThat(policy.windowDuration()).isEqualTo(Duration.ofMinutes(1));
        assertThat(policy.onExceed()).isEqualTo(ExceedAction.REJECT);
    }

    @Test
    void shouldAddBurstToCapacityWhenBurstIsPositive() {

        final RateLimitPolicy policy = RateLimitPolicy.parse(TEN_PER_SECOND, BURST_FIVE, REJECT);

        assertThat(policy).isNotNull();
        assertThat(policy.refillTokens()).isEqualTo(TEN);
        assertThat(policy.capacity()).isEqualTo(FIFTEEN);
    }

    @Test
    void shouldClampNegativeBurstToZeroWhenBurstIsNegative() {

        final RateLimitPolicy policy = RateLimitPolicy.parse(TEN_PER_SECOND, -BURST_FIVE, REJECT);

        assertThat(policy).isNotNull();
        assertThat(policy.capacity()).isEqualTo(TEN);
    }

    @Test
    void shouldReturnNullWhenExpressionIsBlank() {

        assertThat(RateLimitPolicy.parse("  ", 0, REJECT)).isNull();
        assertThat(RateLimitPolicy.parse(null, 0, REJECT)).isNull();
    }

    @Test
    void shouldReturnNullWhenSeparatorIsMissing() {

        assertThat(RateLimitPolicy.parse("100minute", 0, REJECT)).isNull();
    }

    @Test
    void shouldReturnNullWhenWindowIsUnknown() {

        assertThat(RateLimitPolicy.parse("100/fortnight", 0, REJECT)).isNull();
    }

    @Test
    void shouldReturnNullWhenCountIsNotPositive() {

        assertThat(RateLimitPolicy.parse("0/minute", 0, REJECT)).isNull();
        assertThat(RateLimitPolicy.parse("-5/minute", 0, REJECT)).isNull();
        assertThat(RateLimitPolicy.parse("abc/minute", 0, REJECT)).isNull();
    }

    @Test
    void shouldDefaultToRejectWhenExceedActionIsUnknown() {

        final RateLimitPolicy policy = RateLimitPolicy.parse(ONE_PER_HOUR, 0, "bogus");

        assertThat(policy).isNotNull();
        assertThat(policy.onExceed()).isEqualTo(ExceedAction.REJECT);
    }

    @Test
    void shouldResolveThrottleWhenExceedActionIsThrottle() {

        final RateLimitPolicy policy = RateLimitPolicy.parse(ONE_PER_HOUR, 0, "throttle");

        assertThat(policy).isNotNull();
        assertThat(policy.onExceed()).isEqualTo(ExceedAction.THROTTLE);
    }

    @Test
    void shouldRejectConstructionWhenRefillTokensBelowOne() {

        assertThatThrownBy(() -> new RateLimitPolicy(0, TEN, RateLimitWindow.MINUTE, ExceedAction.REJECT))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectConstructionWhenCapacityBelowRefill() {

        assertThatThrownBy(() -> new RateLimitPolicy(TEN, BURST_FIVE, RateLimitWindow.MINUTE, ExceedAction.REJECT))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
