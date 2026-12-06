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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Decision D3: a per-account exponential backoff, three free attempts, one second doubling, capped at fifteen minutes,
 * never permanent.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BackoffTest {

    /** The schedule under test. */
    private static final Backoff DEFAULTS = Backoff.defaults();

    /** The failures the schedule tolerates before any lock. */
    private static final int FREE = 3;

    /** The failures after which the schedule has reached its cap. */
    private static final int FAILURES_PAST_THE_CAP = 1_000_000;

    /** The failures the monotonicity check walks through. */
    private static final int WALK = 200;

    /** The longest lock. */
    private static final Duration CAP = Duration.ofMinutes(15);

    /** The first lock. */
    private static final Duration ONE_SECOND = Duration.ofSeconds(1);

    @Test
    void shouldLockNothingWithinTheFreeAttempts() {

        assertThat(DEFAULTS.lockAfter(0)).isEqualTo(Duration.ZERO);
        assertThat(DEFAULTS.lockAfter(FREE)).isEqualTo(Duration.ZERO);
    }

    @Test
    void lockDoublesAndCaps() {

        Duration expected = ONE_SECOND;

        for (int failures = FREE + 1; expected.compareTo(CAP) < 0; failures++) {

            assertThat(DEFAULTS.lockAfter(failures)).as("after %d failures", failures).isEqualTo(expected);
            expected = expected.multipliedBy(2);
        }
        assertThat(DEFAULTS.lockAfter(FREE + 1)).isEqualTo(ONE_SECOND);
        assertThat(DEFAULTS.lockAfter(FREE + 2)).isEqualTo(ONE_SECOND.multipliedBy(2));
        assertThat(DEFAULTS.lockAfter(FAILURES_PAST_THE_CAP)).isEqualTo(CAP);
    }

    @Test
    void shouldNeverShortenTheLockAsFailuresGrow() {

        Duration previous = Duration.ZERO;

        for (int failures = 0; failures <= WALK; failures++) {

            final Duration lock = DEFAULTS.lockAfter(failures);

            assertThat(lock).isGreaterThanOrEqualTo(previous).isLessThanOrEqualTo(CAP);
            previous = lock;
        }
    }

    @Test
    void shouldRefuseScheduleThatCapsBelowItsFirstLock() {

        assertThatIllegalArgumentException().isThrownBy(() -> new Backoff(FREE, CAP, ONE_SECOND));
    }

    @Test
    void shouldRefuseLockOfNoDuration() {

        assertThatIllegalArgumentException().isThrownBy(() -> new Backoff(FREE, Duration.ZERO, CAP));
    }
}
