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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RetryPolicy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RetryPolicyTest {

    /** Sample backoff duration. */
    private static final Duration BACKOFF = Duration.ofMillis(100);

    /** A retryable attempt count (more than one). */
    private static final int RETRYING_ATTEMPTS = 3;

    /** A backoff multiplier below the permitted minimum. */
    private static final double BAD_MULTIPLIER = 0.5;

    @Test
    void shouldReportEnabledWhenMoreThanOneAttempt() {

        final RetryPolicy policy = new RetryPolicy(RETRYING_ATTEMPTS, BACKOFF, 2.0, Duration.ofSeconds(1), true);

        assertThat(policy.enabled()).isTrue();
    }

    @Test
    void shouldReportDisabledWhenSingleAttempt() {

        final RetryPolicy policy = new RetryPolicy(1, BACKOFF, 1.0, BACKOFF, false);

        assertThat(policy.enabled()).isFalse();
    }

    @Test
    void shouldReportDisabledForTheDisabledFactory() {

        assertThat(RetryPolicy.disabled().enabled()).isFalse();
    }

    @Test
    void shouldRejectMaxAttemptsBelowOne() {

        assertThatThrownBy(() -> new RetryPolicy(0, BACKOFF, 1.0, BACKOFF, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxAttempts");
    }

    @Test
    void shouldRejectMultiplierBelowOne() {

        assertThatThrownBy(() -> new RetryPolicy(RETRYING_ATTEMPTS, BACKOFF, BAD_MULTIPLIER, BACKOFF, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("multiplier");
    }

    @Test
    void shouldRejectNegativeBackoff() {

        assertThatThrownBy(() -> new RetryPolicy(RETRYING_ATTEMPTS, Duration.ofMillis(-1), 1.0, BACKOFF, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("negative");
    }
}
