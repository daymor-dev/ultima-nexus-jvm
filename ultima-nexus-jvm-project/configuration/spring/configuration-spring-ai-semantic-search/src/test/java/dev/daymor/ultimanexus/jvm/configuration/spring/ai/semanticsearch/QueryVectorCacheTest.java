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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the bounded query-vector cache.
 *
 * @author Malcolm Rozé
 */
class QueryVectorCacheTest {

    /** The model of the tests. */
    private static final String MODEL = "model-a";

    /** The words of the query. */
    private static final String SONGS = "sad songs";

    /** The text of the tests. */
    private static final String TEXT = SONGS;

    /** The capacity of the small cache. */
    private static final long CAPACITY = 2;

    /** The lifetime of an entry. */
    private static final Duration TTL = Duration.ofMinutes(10);

    /** Nanoseconds in a millisecond. */
    private static final long NANOS_PER_MILLI = 1_000_000L;

    /** How many times a query is repeated. */
    private static final int ROUNDS = 3;

    /** How many distinct queries overflow the cache. */
    private static final int FLOOD = 10;

    /** A tenant. */
    private static final String ACME = "acme";

    /** The embeddings of one text asked in two tenants and in none. */
    private static final int THREE_TENANTS = 3;

    /** The vector the tests embed to. */
    private static final float[] VECTOR = {
        1.0F, 0.0F
    };

    private static QueryVectorCache cache(final AtomicReference<Instant> now, final long capacity) {

        return new QueryVectorCache(capacity, TTL, () -> now.get().toEpochMilli() * NANOS_PER_MILLI);
    }

    @Test
    void shouldEmbedOnceWhenTheSameQueryComesAgain() {

        final AtomicInteger calls = new AtomicInteger();
        final QueryVectorCache cache = cache(new AtomicReference<>(Instant.EPOCH), CAPACITY);

        for (int round = 0; round < ROUNDS; round++) {

            StepVerifier.create(cache.vector(MODEL, null, TEXT, () -> {

                calls.incrementAndGet();
                return Mono.just(VECTOR);
            })).expectNext(VECTOR).verifyComplete();
        }

        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldKeepModelsApartWhenTheTextIsTheSame() {

        final AtomicInteger calls = new AtomicInteger();
        final QueryVectorCache cache = cache(new AtomicReference<>(Instant.EPOCH), CAPACITY);

        for (final String model: new String[] {
            MODEL, "model-b"
        }) {

            StepVerifier.create(cache.vector(model, null, TEXT, () -> {

                calls.incrementAndGet();
                return Mono.just(VECTOR);
            })).expectNext(VECTOR).verifyComplete();
        }

        assertThat(calls).hasValue(2);
    }

    @Test
    void shouldKeepTenantsApartWhenTheTextIsTheSame() {

        final AtomicInteger calls = new AtomicInteger();
        final QueryVectorCache cache = cache(new AtomicReference<>(Instant.EPOCH), CAPACITY);

        for (final String tenant: new String[] {
            ACME, "globex", ACME, null
        }) {

            StepVerifier.create(cache.vector(MODEL, tenant, TEXT, () -> {

                calls.incrementAndGet();
                return Mono.just(VECTOR);
            })).expectNext(VECTOR).verifyComplete();
        }

        assertThat(calls).hasValue(THREE_TENANTS);
    }

    @Test
    void shouldEmbedAgainWhenTheEntryExpired() {

        final AtomicInteger calls = new AtomicInteger();
        final AtomicReference<Instant> now = new AtomicReference<>(Instant.EPOCH);
        final QueryVectorCache cache = cache(now, CAPACITY);

        StepVerifier
            .create(cache.vector(MODEL, null, TEXT, () -> Mono.just(VECTOR).doOnNext(v -> calls.incrementAndGet())))
            .expectNext(VECTOR)
            .verifyComplete();
        now.set(Instant.EPOCH.plus(TTL).plusSeconds(1));
        StepVerifier
            .create(cache.vector(MODEL, null, TEXT, () -> Mono.just(VECTOR).doOnNext(v -> calls.incrementAndGet())))
            .expectNext(VECTOR)
            .verifyComplete();

        assertThat(calls).hasValue(2);
    }

    @Test
    void shouldNotCacheFailures() {

        final AtomicInteger calls = new AtomicInteger();
        final QueryVectorCache cache = cache(new AtomicReference<>(Instant.EPOCH), CAPACITY);

        StepVerifier.create(cache.vector(MODEL, null, TEXT, () -> {

            calls.incrementAndGet();
            return Mono.error(new IllegalStateException("provider down"));
        })).expectError(IllegalStateException.class).verify();
        StepVerifier.create(cache.vector(MODEL, null, TEXT, () -> {

            calls.incrementAndGet();
            return Mono.just(VECTOR);
        })).expectNext(VECTOR).verifyComplete();

        assertThat(calls).hasValue(2);
    }

    @Test
    void shouldStayWithinItsCapacity() {

        final QueryVectorCache cache = cache(new AtomicReference<>(Instant.EPOCH), CAPACITY);

        for (int query = 0; query < FLOOD; query++) {

            StepVerifier.create(cache.vector(MODEL, null, "query " + query, () -> Mono.just(VECTOR)))
                .expectNext(VECTOR)
                .verifyComplete();
        }

        assertThat(cache.size()).isLessThanOrEqualTo(CAPACITY);
    }

    @Test
    void shouldTreatSpacingAndCaseAsTheSameQuery() {

        assertThat(QueryVectorCache.normalise("  Sad   SONGS\t")).isEqualTo(TEXT);
        assertThat(QueryVectorCache.normalise("Ｓad songs")).isEqualTo(SONGS);
    }

    @Test
    void shouldRejectNonPositiveCapacityOrLifetime() {

        assertThatThrownBy(() -> new QueryVectorCache(0, TTL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QueryVectorCache(1, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }
}
