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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests {@link InFlightKeys}: one request holds a key at a time, a hold lapses after the timeout so a crashed request
 * cannot block its key, the table is bounded, and a released key can be taken again.
 */
class InFlightKeysTest {

    /** A store key. */
    private static final String KEY = "key-1";

    /** Another store key. */
    private static final String OTHER = "key-2";

    /** The timeout under test. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** The bound under test. */
    private static final int MAX = 2;

    @Test
    void shouldLetOneRequestTakeKeyAndTellSecondItIsDuplicate() {

        final InFlightKeys keys = new InFlightKeys(TIMEOUT, MAX);

        assertThat(keys.acquire(KEY)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(keys.acquire(KEY)).isEqualTo(InFlightKeys.Outcome.DUPLICATE);
    }

    @Test
    void shouldKeepDifferentKeysApart() {

        final InFlightKeys keys = new InFlightKeys(TIMEOUT, MAX);

        assertThat(keys.acquire(KEY)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(keys.acquire(OTHER)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLetTheKeyBeTakenAgainOnceReleased() {

        final InFlightKeys keys = new InFlightKeys(TIMEOUT, MAX);
        keys.acquire(KEY);

        keys.release(KEY);

        assertThat(keys.acquire(KEY)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLapseHoldOfRequestThatNeverReleased() {

        final MutableClock clock = new MutableClock();
        final InFlightKeys keys = new InFlightKeys(TIMEOUT, MAX, clock);
        keys.acquire(KEY);

        clock.advance(TIMEOUT.plusSeconds(1));

        assertThat(keys.acquire(KEY)).as("the crashed request no longer blocks its key")
            .isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldRefuseNewKeyWhileTableIsFullOfLiveHoldsAndMakeRoomWhenTheyLapse() {

        final MutableClock clock = new MutableClock();
        final InFlightKeys keys = new InFlightKeys(TIMEOUT, MAX, clock);
        keys.acquire("a");
        keys.acquire("b");

        assertThat(keys.acquire("c")).isEqualTo(InFlightKeys.Outcome.SATURATED);
        assertThat(keys.size()).isEqualTo(MAX);

        clock.advance(TIMEOUT.plusSeconds(1));

        assertThat(keys.acquire("c")).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldRefuseNonPositiveTimeoutOrBound() {

        assertThatThrownBy(() -> new InFlightKeys(Duration.ZERO, MAX)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new InFlightKeys(TIMEOUT, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    /** A clock the test moves by hand. */
    private static final class MutableClock extends Clock {

        /** The current instant. */
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(final Duration by) {

            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {

            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {

            return this;
        }

        @Override
        public Instant instant() {

            return now;
        }
    }
}
