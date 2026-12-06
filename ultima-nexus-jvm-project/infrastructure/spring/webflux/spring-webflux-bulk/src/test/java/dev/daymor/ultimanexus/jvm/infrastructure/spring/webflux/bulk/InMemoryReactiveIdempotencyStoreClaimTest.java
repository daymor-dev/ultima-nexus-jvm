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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The claim contract of {@link InMemoryReactiveIdempotencyStore}: exactly one of several concurrent claims of a key
 * wins, a claim holds until released or lapsed, and keys are apart.
 */
class InMemoryReactiveIdempotencyStoreClaimTest {

    /** A key. */
    private static final String KEY = "key-1";

    /** The claim timeout under test. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** The number of requests racing for one key. */
    private static final int RACERS = 16;

    /** The response TTL of the store. */
    private static final Duration RESPONSE_TTL = Duration.ofMinutes(10);

    /** The entry bound of the store. */
    private static final int MAX = 100;

    @Test
    void shouldGrantTheFirstClaimAndRefuseTheSecondUntilReleased() {

        final InMemoryReactiveIdempotencyStore store = store(new MutableClock());

        assertThat(store.claim(KEY).block()).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(store.claim(KEY).block()).isEqualTo(InFlightKeys.Outcome.DUPLICATE);

        store.release(KEY).block();

        assertThat(store.claim(KEY).block()).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLapseTheClaimThatWasNeverReleased() {

        final MutableClock clock = new MutableClock();
        final InMemoryReactiveIdempotencyStore store = store(clock);
        store.claim(KEY).block();

        clock.advance(TIMEOUT.plusSeconds(1));

        assertThat(store.claim(KEY).block()).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLetExactlyOneOfManyConcurrentClaimsWin() {

        final InMemoryReactiveIdempotencyStore store = store(new MutableClock());

        final List<InFlightKeys.Outcome> outcomes = Flux.range(0, RACERS)
            .flatMap(racer -> store.claim(KEY).subscribeOn(Schedulers.parallel()), RACERS)
            .collectList()
            .block();

        assertThat(outcomes).filteredOn(outcome -> outcome == InFlightKeys.Outcome.ACQUIRED).hasSize(1);
        assertThat(outcomes).filteredOn(outcome -> outcome == InFlightKeys.Outcome.DUPLICATE).hasSize(RACERS - 1);
    }

    private static InMemoryReactiveIdempotencyStore store(final Clock clock) {

        return new InMemoryReactiveIdempotencyStore(RESPONSE_TTL, MAX, TIMEOUT, clock);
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
