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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The contract of the claim on an {@link IdempotencyStore}, which every store passes: the claim is atomic, so exactly
 * one of several concurrent claims of a key wins; it holds until it is released or lapses; and keys are apart.
 */
abstract class AbstractIdempotencyStoreClaimTest {

    /** How long the stores under test remember a response. */
    static final Duration RESPONSE_TTL = Duration.ofMinutes(10);

    /** The claim timeout of the stores the short-lived tests build. */
    private static final Duration SHORT_TIMEOUT = Duration.ofMillis(300);

    /** The claim timeout of the stores the other tests build: far longer than any test. */
    private static final Duration LONG_TIMEOUT = Duration.ofMinutes(5);

    /** A pause longer than {@link #SHORT_TIMEOUT}. */
    private static final long PAST_SHORT_TIMEOUT_MILLIS = 700L;

    /** The number of requests racing for one key. */
    private static final int RACERS = 8;

    /** The longest the race waits. */
    private static final long WAIT_SECONDS = 20L;

    /**
     * Builds a fresh store over its own backing state.
     *
     * @param  claimTimeout how long a claim holds its key before it lapses.
     * @return              the store under test.
     */
    abstract IdempotencyStore newStore(Duration claimTimeout);

    @Test
    void shouldGrantFirstClaimAndRefuseSecondUntilReleased() {

        final IdempotencyStore store = newStore(LONG_TIMEOUT);
        final String key = key();

        assertThat(store.claim(key)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(store.claim(key)).isEqualTo(InFlightKeys.Outcome.DUPLICATE);

        store.release(key);

        assertThat(store.claim(key)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldKeepDifferentKeysApart() {

        final IdempotencyStore store = newStore(LONG_TIMEOUT);

        assertThat(store.claim(key())).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(store.claim(key())).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLapseClaimThatWasNeverReleased() throws InterruptedException {

        final IdempotencyStore store = newStore(SHORT_TIMEOUT);
        final String key = key();
        store.claim(key);

        Thread.sleep(PAST_SHORT_TIMEOUT_MILLIS);

        assertThat(store.claim(key)).as("the request that died no longer blocks its key")
            .isEqualTo(InFlightKeys.Outcome.ACQUIRED);
    }

    @Test
    void shouldLetExactlyOneOfManyConcurrentClaimsWin() throws Exception {

        final IdempotencyStore store = newStore(LONG_TIMEOUT);
        final String key = key();
        final CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            final List<Future<InFlightKeys.Outcome>> racers = new ArrayList<>();

            for (int racer = 0; racer < RACERS; racer++) {

                racers.add(executor.submit(() -> {

                    start.await(WAIT_SECONDS, TimeUnit.SECONDS);
                    return store.claim(key);
                }));
            }
            start.countDown();
            final List<InFlightKeys.Outcome> outcomes = new ArrayList<>();

            for (final Future<InFlightKeys.Outcome> racer: racers) {

                outcomes.add(racer.get(WAIT_SECONDS, TimeUnit.SECONDS));
            }

            assertThat(outcomes).filteredOn(outcome -> outcome == InFlightKeys.Outcome.ACQUIRED).hasSize(1);
            assertThat(outcomes).filteredOn(outcome -> outcome == InFlightKeys.Outcome.DUPLICATE).hasSize(RACERS - 1);
        }
    }

    @Test
    void shouldNotMakeClaimLookLikeStoredResponse() {

        final IdempotencyStore store = newStore(LONG_TIMEOUT);
        final String key = key();

        store.claim(key);

        assertThat(store.lookup(key)).isEmpty();
    }

    private static String key() {

        return UUID.randomUUID().toString();
    }
}
