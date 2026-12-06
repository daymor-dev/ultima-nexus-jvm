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
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link RateLimitVerdict}, the numbers every enforcement point puts
 * on the response.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitVerdictTest {

    /** The steady rate of the fixture policy. */
    private static final long RATE = 10L;

    /** The burst allowance of the fixture policy. */
    private static final long BURST = 5L;

    /** Tokens left in the fixture bucket after a spend. */
    private static final long REMAINING = 3L;

    /** A wait of several whole seconds. */
    private static final long WAIT_SECONDS = 7L;

    /** A wait shorter than one second. */
    private static final long SUB_SECOND_NANOS = TimeUnit.MILLISECONDS.toNanos(300);

    /** Ten requests a minute, with a burst of five. */
    private static final RateLimitPolicy POLICY
        = new RateLimitPolicy(RATE, RATE + BURST, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT);

    @Test
    void shouldAllowWithNothingToWaitWhenTokenIsSpent() {

        // Arrange
        final ConsumptionProbe probe = ConsumptionProbe.consumed(REMAINING, 0L);

        // Act
        final RateLimitVerdict verdict = RateLimitVerdict.of(POLICY, probe);

        // Assert
        assertThat(verdict.allowed()).isTrue();
        assertThat(verdict.limit()).isEqualTo(RATE + BURST);
        assertThat(verdict.remaining()).isEqualTo(REMAINING);
        assertThat(verdict.resetSeconds()).isZero();
        assertThat(verdict.retryAfterSeconds()).isEqualTo(1L);
    }

    @Test
    void shouldReportWholeSecondsToWaitWhenRefused() {

        // Arrange
        final ConsumptionProbe probe
            = ConsumptionProbe.rejected(0L, TimeUnit.SECONDS.toNanos(WAIT_SECONDS), TimeUnit.MINUTES.toNanos(1));

        // Act
        final RateLimitVerdict verdict = RateLimitVerdict.of(POLICY, probe);

        // Assert
        assertThat(verdict.allowed()).isFalse();
        assertThat(verdict.remaining()).isZero();
        assertThat(verdict.resetSeconds()).isEqualTo(WAIT_SECONDS);
        assertThat(verdict.retryAfterSeconds()).isEqualTo(WAIT_SECONDS);
    }

    @Test
    void shouldReportOneSecondWhenWaitIsShorter() {

        // Arrange
        final ConsumptionProbe probe = ConsumptionProbe.rejected(0L, SUB_SECOND_NANOS, SUB_SECOND_NANOS);

        // Act
        final RateLimitVerdict verdict = RateLimitVerdict.of(POLICY, probe);

        // Assert
        assertThat(verdict.resetSeconds()).as("a caller told to wait was told zero").isEqualTo(1L);
        assertThat(verdict.retryAfterSeconds()).isEqualTo(1L);
    }

    @Test
    void shouldNeverReportNegativeRemainingTokens() {

        // Arrange
        final ConsumptionProbe probe = ConsumptionProbe.rejected(-2L, SUB_SECOND_NANOS, SUB_SECOND_NANOS);

        // Act
        final RateLimitVerdict verdict = RateLimitVerdict.of(POLICY, probe);

        // Assert
        assertThat(verdict.remaining()).isZero();
    }
}
