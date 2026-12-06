/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JobRetryPolicy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobRetryPolicyTest {

    /** The instant every decision is made at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The attempt budget of the policy under test. */
    private static final int MAX_ATTEMPTS = 4;

    /** The wait after the first failure. */
    private static final Duration INITIAL = Duration.ofSeconds(10);

    /** The ceiling on a wait. */
    private static final Duration CEILING = Duration.ofSeconds(35);

    /** The growth factor between waits. */
    private static final double DOUBLING = 2.0;

    /** The attempt count whose wait passes the ceiling. */
    private static final int THIRD_ATTEMPT = 3;

    /** A multiplier that would shrink each wait. */
    private static final double SHRINKING = 0.5;

    /** The wait after the second failure: ten seconds doubled. */
    private static final Duration SECOND_WAIT = Duration.ofSeconds(20);

    /** An attempt count far enough past the budget to overflow a naive computation. */
    private static final int HUGE_ATTEMPTS = 10_000;

    /** The reason every failure carries. */
    private static final String REASON = "store unavailable";

    /** The policy under test. */
    private final JobRetryPolicy policy = new JobRetryPolicy(MAX_ATTEMPTS, INITIAL, DOUBLING, CEILING);

    @Test
    void shouldWaitTheInitialDelayWhenTheFirstAttemptFailed() {

        assertThat(policy.backoffFor(1)).isEqualTo(INITIAL);
    }

    @Test
    void shouldDoubleTheWaitWhenTheSecondAttemptFailed() {

        assertThat(policy.backoffFor(2)).isEqualTo(SECOND_WAIT);
    }

    @Test
    void shouldCapTheWaitWhenTheGrowthPassesTheCeiling() {

        assertThat(policy.backoffFor(THIRD_ATTEMPT)).isEqualTo(CEILING);
    }

    @Test
    void shouldCapTheWaitWhenTheGrowthWouldOverflow() {

        assertThat(policy.backoffFor(HUGE_ATTEMPTS)).isEqualTo(CEILING);
    }

    @Test
    void shouldScheduleTheNextAttemptWhenAttemptsRemain() {

        assertThat(policy.nextAttemptAt(2, new IllegalStateException(REASON), NOW)).contains(NOW.plus(SECOND_WAIT));
    }

    @Test
    void shouldGiveUpWhenTheAttemptsAreSpent() {

        assertThat(policy.nextAttemptAt(MAX_ATTEMPTS, new IllegalStateException(REASON), NOW)).isEmpty();
    }

    @Test
    void shouldRetryAtTheRequestedInstantWhenTheHandlerAsksForOne() {

        final Instant resetsAt = NOW.plus(Duration.ofHours(7));

        assertThat(policy.nextAttemptAt(1, new JobRetryAtException(REASON, resetsAt), NOW)).contains(resetsAt);
    }

    @Test
    void shouldRetryAtTheRequestedInstantWhenItIsWrapped() {

        final Instant resetsAt = NOW.plus(Duration.ofHours(7));

        assertThat(policy.nextAttemptAt(1, new IllegalStateException(new JobRetryAtException(REASON, resetsAt)), NOW))
            .contains(resetsAt);
    }

    @Test
    void shouldGiveUpWhenTheRequestedRetryExceedsTheAttempts() {

        assertThat(policy.nextAttemptAt(MAX_ATTEMPTS, new JobRetryAtException(REASON, NOW.plusSeconds(1)), NOW))
            .isEmpty();
    }

    @Test
    void shouldGiveUpAtOnceWhenTheFailureIsNotRetryable() {

        assertThat(policy.nextAttemptAt(1, new NonRetryableJobException(REASON), NOW)).isEmpty();
    }

    @Test
    void shouldLowerOnlyTheBudgetWhenAdjustingMaxAttempts() {

        assertThat(policy.withMaxAttempts(1)).isEqualTo(new JobRetryPolicy(1, INITIAL, DOUBLING, CEILING));
    }

    @Test
    void shouldRefuseTheScheduleWhenNoAttemptIsAllowed() {

        assertThatThrownBy(() -> new JobRetryPolicy(0, INITIAL, DOUBLING, CEILING))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseTheScheduleWhenTheMultiplierShrinksTheWait() {

        assertThatThrownBy(() -> new JobRetryPolicy(MAX_ATTEMPTS, INITIAL, SHRINKING, CEILING))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
