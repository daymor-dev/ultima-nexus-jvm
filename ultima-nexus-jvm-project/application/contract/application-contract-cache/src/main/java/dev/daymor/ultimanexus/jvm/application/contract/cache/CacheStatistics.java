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

/**
 * Point-in-time hit / miss / eviction / size counters exposed by an
 * {@link EntityCache} for observability and by
 * {@link CacheStatisticsProvider} for the framework actuator endpoint.
 *
 * <p>
 * Counters are monotonically increasing snapshots: a caller
 * computes a hit ratio by sampling two
 * {@link CacheStatistics} instances and taking the delta. The
 * record reflects the underlying provider's own counters when the
 * provider exposes them (Caffeine, Hazelcast, JCache); providers
 * that do not track statistics return {@link #empty()}.
 * </p>
 *
 * <p>
 * Counter semantics:
 * </p>
 * <ul>
 * <li>{@link #hits()} — number of {@code get} calls that returned a
 * cached value.</li>
 * <li>{@link #misses()} — number of {@code get} calls that did not
 * find the key.</li>
 * <li>{@link #evictions()} — number of entries the provider evicted
 * (size limit, TTL expiry, explicit
 * {@link EntityCache#evict(String)}).</li>
 * <li>{@link #size()} — current number of entries the provider
 * holds for this region. Returns {@code -1L} when the provider
 * does not cheaply expose a size (Redis estimates would require a
 * full {@code SCAN}).</li>
 * </ul>
 *
 * <p>
 * Counts are {@code long} to accommodate long-running JVMs without
 * wrap-around (a 1 GHz cache for 100 years still fits in 63 bits).
 * {@link #hits()}, {@link #misses()}, {@link #evictions()} MUST
 * never be negative; {@link #size()} MAY be {@code -1L} as a
 * sentinel meaning "unknown / not cheaply available".
 * </p>
 *
 * {@snippet :
 *
 * CacheStatistics stats = cache.statistics();
 *
 * double hitRatio = stats.hitRatio();
 * }
 *
 * @param  hits      the number of successful lookups since the
 *                   cache was created or last reset.
 * @param  misses    the number of unsuccessful lookups since the
 *                   cache was created or last reset.
 * @param  evictions the number of entries the provider evicted
 *                   since the cache was created or last reset.
 * @param  size      the current entry count, or {@code -1L} when
 *                   the provider does not cheaply expose it.
 * @author           Malcolm Rozé
 * @see              EntityCache#statistics()
 * @see              CacheStatisticsProvider
 * @since            0.9.0
 */
public record CacheStatistics(long hits, long misses, long evictions, long size) {

    /** Sentinel returned by {@link #size()} when the provider does not cheaply expose a size. */
    public static final long UNKNOWN_SIZE = -1L;

    /** Zero-observation marker for {@link #hitRatio()} guarding against division by zero. */
    private static final long NO_OBSERVATIONS = 0L;

    /** Shared empty instance — providers that do not track statistics return this. */
    private static final CacheStatistics EMPTY = new CacheStatistics(0L, 0L, 0L, UNKNOWN_SIZE);

    /**
     * Canonical constructor enforcing non-negative counts on
     * hits / misses / evictions, and {@code -1L}-or-above on size.
     *
     * @param hits      see record components.
     * @param misses    see record components.
     * @param evictions see record components.
     * @param size      see record components.
     */
    public CacheStatistics {

        if (hits < 0L || misses < 0L || evictions < 0L) {

            throw new IllegalArgumentException("Cache statistics counts must be non-negative");
        }

        if (size < UNKNOWN_SIZE) {

            throw new IllegalArgumentException("Cache size must be -1 (unknown) or non-negative");
        }
    }

    /**
     * Returns the shared empty statistics instance used by providers
     * that do not track cache events. Has {@code size = -1L}
     * (unknown) — empty does not mean "size zero" because the
     * provider may simply not be measuring.
     *
     * @return the empty statistics.
     */
    public static CacheStatistics empty() {

        return EMPTY;
    }

    /**
     * Returns the hit ratio derived from {@link #hits()} and
     * {@link #misses()}: {@code hits / (hits + misses)}.
     *
     * <p>
     * Returns {@code 0.0d} when both {@link #hits()} and
     * {@link #misses()} are zero (no observations yet). The result
     * is always in {@code [0.0, 1.0]}.
     * </p>
     *
     * @return the hit ratio in {@code [0.0, 1.0]}; {@code 0.0d}
     *         when there have been no observations.
     */
    public double hitRatio() {

        final long total = hits + misses;

        if (total == NO_OBSERVATIONS) {

            return 0.0d;
        }
        return (double) hits / total;
    }
}
