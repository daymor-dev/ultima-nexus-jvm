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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link EntityCache} port contract, exercised
 * through an in-memory {@link ConcurrentHashMap}-backed double.
 *
 * <p>
 * Covers the documented invariants of every contract method:
 * {@link EntityCache#get(String)}, {@link EntityCache#put(String, Identifiable)},
 * {@link EntityCache#evict(String)}, {@link EntityCache#evictAll()},
 * {@link EntityCache#getOrLoad(String, Supplier)},
 * {@link EntityCache#region()} and {@link EntityCache#statistics()}.
 * Also pins down the cache-stampede guarantee that a concurrent
 * {@code getOrLoad} for the same key MUST invoke the loader exactly
 * once.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityCacheTest {

    /** Region name used by every fixture cache. */
    private static final String REGION = "company";

    /** Sample key used by single-entry tests. */
    private static final String KEY_A = "key-a";

    /** Second sample key used by multi-entry tests. */
    private static final String KEY_B = "key-b";

    /** Stable fixture identifier for entity A. */
    private static final UUID ID_A = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    /** Stable fixture identifier for entity B. */
    private static final UUID ID_B = UUID.fromString("00000000-0000-0000-0000-0000000000bb");

    /** Replacement-entity identifier — used to verify put replaces a prior value. */
    private static final UUID ID_REPLACEMENT = UUID.fromString("00000000-0000-0000-0000-0000000000cc");

    /** Number of concurrent worker threads contending for the same key. */
    private static final int CONCURRENT_LOADERS = 16;

    /** Maximum time to wait for concurrent workers to settle. */
    private static final long AWAIT_TIMEOUT_SECONDS = 5L;

    /** Loader-failure message asserted by the propagation test. */
    private static final String LOADER_FAILURE_MESSAGE = "loader exploded";

    @Test
    void shouldReturnEmptyOptionalWhenKeyIsAbsent() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);

        assertThat(cache.get(KEY_A)).isEmpty();
    }

    @Test
    void shouldReturnCachedValueWhenKeyIsPresent() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        final Company company = new Company(ID_A);
        cache.put(KEY_A, company);

        assertThat(cache.get(KEY_A)).contains(company);
    }

    @Test
    void shouldReplacePriorValueWhenPuttingSameKeyTwice() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        cache.put(KEY_A, new Company(ID_A));

        final Company replacement = new Company(ID_REPLACEMENT);
        cache.put(KEY_A, replacement);

        assertThat(cache.get(KEY_A)).contains(replacement);
    }

    @Test
    void shouldRemoveEntryWhenEvictingKnownKey() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        cache.put(KEY_A, new Company(ID_A));

        cache.evict(KEY_A);

        assertThat(cache.get(KEY_A)).isEmpty();
    }

    @Test
    void shouldBeNoOpWhenEvictingUnknownKey() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);

        cache.evict(KEY_A);

        assertThat(cache.get(KEY_A)).isEmpty();
    }

    @Test
    void shouldRemoveEveryEntryWhenEvictingAll() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        cache.put(KEY_A, new Company(ID_A));
        cache.put(KEY_B, new Company(ID_B));

        cache.evictAll();

        assertThat(cache.get(KEY_A)).isEmpty();
        assertThat(cache.get(KEY_B)).isEmpty();
    }

    @Test
    void shouldReturnCachedValueWithoutInvokingLoaderOnHit() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        final Company existing = new Company(ID_A);
        cache.put(KEY_A, existing);
        final AtomicInteger loaderCalls = new AtomicInteger();

        final Company result = cache.getOrLoad(KEY_A, () -> {

            loaderCalls.incrementAndGet();
            return new Company(ID_B);
        });

        assertThat(result).isSameAs(existing);
        assertThat(loaderCalls).hasValue(0);
    }

    @Test
    void shouldInvokeLoaderOnceAndCacheResultOnMiss() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        final Company loaded = new Company(ID_A);
        final AtomicInteger loaderCalls = new AtomicInteger();

        final Company first = cache.getOrLoad(KEY_A, () -> {

            loaderCalls.incrementAndGet();
            return loaded;
        });
        final Company second = cache.getOrLoad(KEY_A, () -> {

            loaderCalls.incrementAndGet();
            return new Company(ID_B);
        });

        assertThat(first).isSameAs(loaded);
        assertThat(second).isSameAs(loaded);
        assertThat(loaderCalls).hasValue(1);
    }

    @Test
    void shouldPropagateLoaderExceptionAndNotCacheFailure() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);

        assertThatThrownBy(() -> cache.getOrLoad(KEY_A, () -> {

            throw new IllegalStateException(LOADER_FAILURE_MESSAGE);
        })).isInstanceOf(IllegalStateException.class).hasMessage(LOADER_FAILURE_MESSAGE);
        assertThat(cache.get(KEY_A)).isEmpty();
    }

    @Test
    void shouldInvokeLoaderExactlyOnceUnderConcurrentGetOrLoad()
        throws InterruptedException, ExecutionException, TimeoutException {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        final AtomicInteger loaderCalls = new AtomicInteger();
        final CountDownLatch startLatch = new CountDownLatch(1);
        final CountDownLatch readyLatch = new CountDownLatch(CONCURRENT_LOADERS);
        final Company loaded = new Company(ID_A);

        try (ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_LOADERS)) {

            final List<Future<Company>> futures = new ArrayList<>(CONCURRENT_LOADERS);

            for (int i = 0; i < CONCURRENT_LOADERS; i++) {

                futures.add(executor.submit(() -> {

                    readyLatch.countDown();
                    startLatch.await();
                    return cache.getOrLoad(KEY_A, () -> {

                        loaderCalls.incrementAndGet();
                        return loaded;
                    });
                }));
            }
            assertThat(readyLatch.await(AWAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            for (final Future<Company> future: futures) {

                assertThat(future.get(AWAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)).isSameAs(loaded);
            }
            assertThat(loaderCalls).hasValue(1);
        }
    }

    @Test
    void shouldExposeRegionName() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);

        assertThat(cache.region()).isEqualTo(REGION);
    }

    @Test
    void shouldExposeStatisticsSnapshot() {

        final InMemoryEntityCache<UUID, Company> cache = new InMemoryEntityCache<>(REGION);
        cache.put(KEY_A, new Company(ID_A));
        cache.get(KEY_A);
        cache.get(KEY_B);
        cache.evict(KEY_A);

        final CacheStatistics stats = cache.statistics();

        assertThat(stats.hits()).isEqualTo(1L);
        assertThat(stats.misses()).isEqualTo(1L);
        assertThat(stats.evictions()).isEqualTo(1L);
        assertThat(stats.size()).isZero();
    }

    /**
     * Minimal {@link ConcurrentHashMap}-backed {@link EntityCache}
     * test double. Provides stampede protection by delegating loader
     * invocation to {@link ConcurrentMap#computeIfAbsent} — the JDK
     * guarantees at most one mapping function execution per absent
     * key under contention.
     *
     * @param <I> the identifier type.
     * @param <M> the entity type.
     */
    private static final class InMemoryEntityCache<I extends Comparable<? super I> & Serializable,
        M extends Identifiable<I>> implements EntityCache<I, M> {

        /** Region this cache fronts. */
        private final String regionName;

        /** Underlying thread-safe store; key absence implies a miss. */
        private final ConcurrentMap<String, M> store = new ConcurrentHashMap<>();

        /** Successful-lookup counter. */
        private final AtomicLong hits = new AtomicLong();

        /** Unsuccessful-lookup counter. */
        private final AtomicLong misses = new AtomicLong();

        /** Eviction counter (explicit removes + clears). */
        private final AtomicLong evictions = new AtomicLong();

        InMemoryEntityCache(final String regionName) {

            this.regionName = regionName;
        }

        @Override
        public String region() {

            return regionName;
        }

        @Override
        public Optional<M> get(final String key) {

            final M value = store.get(key);

            if (value == null) {

                misses.incrementAndGet();
                return Optional.empty();
            }
            hits.incrementAndGet();
            return Optional.of(value);
        }

        @Override
        public M getOrLoad(final String key, final Supplier<? extends M> loader) {

            return store.computeIfAbsent(key, ignored -> loader.get());
        }

        @Override
        public void put(final String key, final M value) {

            store.put(key, value);
        }

        @Override
        public void evict(final String key) {

            if (store.remove(key) != null) {

                evictions.incrementAndGet();
            }
        }

        @Override
        public void evictAll() {

            evictions.addAndGet(store.size());
            store.clear();
        }

        @Override
        public CacheStatistics statistics() {

            return new CacheStatistics(hits.get(), misses.get(), evictions.get(), store.size());
        }
    }

    /**
     * Minimal {@link Identifiable} test double — exists only to
     * satisfy the generic upper bound on {@link EntityCache}.
     *
     * @param id the stable identifier.
     */
    private record Company(@Nullable UUID id) implements Identifiable<UUID> {

        @Override
        @Nullable
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
        }
    }
}
