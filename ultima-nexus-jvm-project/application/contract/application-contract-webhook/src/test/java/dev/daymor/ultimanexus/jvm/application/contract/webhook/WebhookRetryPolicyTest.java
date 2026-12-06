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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WebhookRetryPolicy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookRetryPolicyTest {

    /** The default policy's wait before the second attempt. */
    private static final Duration INITIAL_DELAY = Duration.ofSeconds(30);

    /** The default policy's wait after two failures, tripled once. */
    private static final Duration SECOND_DELAY = Duration.ofSeconds(90);

    /** The default policy's wait after three failures, tripled twice. */
    private static final Duration THIRD_DELAY = Duration.ofSeconds(270);

    /** The ceiling the default policy's growth is capped at. */
    private static final Duration MAX_DELAY = Duration.ofHours(2);

    /** The default policy's attempt budget. */
    private static final int MAX_ATTEMPTS = 6;

    /** An attempt count below the budget. */
    private static final int ATTEMPTS_REMAINING = 5;

    /** An attempt count whose uncapped delay would far exceed the ceiling. */
    private static final int ATTEMPTS_BEYOND_CAP = 20;

    /** A multiplier that would shrink rather than grow the delay. */
    private static final double SHRINKING_MULTIPLIER = 0.5;

    /** A valid multiplier for the rejection cases that vary another knob. */
    private static final double VALID_MULTIPLIER = 3.0;

    /** A valid attempt budget for the rejection case that varies the multiplier. */
    private static final int VALID_ATTEMPTS = 3;

    /** The policy under test. */
    private final WebhookRetryPolicy policy = WebhookRetryPolicy.defaultPolicy();

    @Test
    void shouldWaitTheInitialDelayWhenTheFirstAttemptFailed() {

        assertThat(policy.backoffFor(1)).isEqualTo(INITIAL_DELAY);
    }

    @Test
    void shouldGrowTheDelayGeometricallyWhenAttemptsAccumulate() {

        assertThat(policy.backoffFor(2)).isEqualTo(SECOND_DELAY);
        assertThat(policy.backoffFor(VALID_ATTEMPTS)).isEqualTo(THIRD_DELAY);
    }

    @Test
    void shouldCapTheDelayWhenTheGrowthExceedsTheMaximum() {

        // Without the cap the delay keeps doubling into days, and an event that is still useful never arrives.
        assertThat(policy.backoffFor(ATTEMPTS_BEYOND_CAP)).isEqualTo(MAX_DELAY);
    }

    @Test
    void shouldNotProduceTheNegativeDelayWhenTheGrowthOverflows() {

        // A large attempt count overflows the millisecond conversion; a negative duration would make the delivery
        // due immediately and spin the retry loop instead of backing off.
        assertThat(policy.backoffFor(Integer.MAX_VALUE).isNegative()).isFalse();
    }

    @Test
    void shouldNotBeExhaustedWhenAttemptsRemain() {

        assertThat(policy.exhausted(ATTEMPTS_REMAINING)).isFalse();
    }

    @Test
    void shouldBeExhaustedWhenTheBudgetIsReached() {

        assertThat(policy.exhausted(MAX_ATTEMPTS)).isTrue();
    }

    @Test
    void shouldRejectThePolicyWhenTheAttemptBudgetIsBelowOne() {

        assertThatThrownBy(() -> new WebhookRetryPolicy(0, INITIAL_DELAY, VALID_MULTIPLIER, MAX_DELAY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxAttempts");
    }

    @Test
    void shouldRejectThePolicyWhenTheMultiplierShrinksTheDelay() {

        assertThatThrownBy(() -> new WebhookRetryPolicy(VALID_ATTEMPTS, INITIAL_DELAY, SHRINKING_MULTIPLIER, MAX_DELAY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("multiplier");
    }
}
