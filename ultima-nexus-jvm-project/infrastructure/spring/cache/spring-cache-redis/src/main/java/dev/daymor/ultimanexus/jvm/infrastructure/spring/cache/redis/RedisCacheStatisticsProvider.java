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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheManager;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

/**
 * {@link CacheStatisticsProvider} that reads Spring Data Redis'
 * native cache statistics from every region a
 * {@link RedisCacheManager} currently owns.
 *
 * <p>
 * The framework's {@link RedisCacheCustomizer} unconditionally
 * calls {@code RedisCacheManagerBuilder.enableStatistics()} so every
 * cache created through the framework's auto-config has stats
 * collection wired into its underlying
 * {@code RedisCacheWriter}. Caches created by application code
 * against a builder without statistics enabled will still answer
 * {@link RedisCache#getStatistics()} but with all-zero counters.
 * </p>
 *
 * <p>
 * {@link CacheStatistics#size()} returns
 * {@link CacheStatistics#UNKNOWN_SIZE} for every Redis region — a
 * Redis cache size requires either {@code DBSIZE} (whole DB only)
 * or a full {@code SCAN} (O(N)), neither of which is acceptable on
 * a hot actuator path. Operators wanting per-region key counts
 * SHOULD query Redis directly via {@code SCAN MATCH region::*}.
 * </p>
 *
 * <p>
 * Thread-safe; suitable for actuator polling.
 * </p>
 *
 * {@snippet :
 *
 * RedisCacheManager cacheManager = ...; // Spring Boot wires this
 *
 * RedisCacheStatisticsProvider provider = new RedisCacheStatisticsProvider(cacheManager);
 *
 * provider.regionNames().forEach(region -> {
 *
 *     CacheStatistics stats = provider.statisticsFor(region).orElse(CacheStatistics.empty());
 *     System.out.printf("%s: ratio=%.2f%n", region, stats.hitRatio());
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    RedisCacheCustomizer
 * @see    CacheStatisticsProvider
 * @since  0.9.0
 */
public final class RedisCacheStatisticsProvider implements CacheStatisticsProvider {

    /** Short identifier this provider declares for {@link #backend()}. */
    public static final String BACKEND_NAME = "redis";

    /** The Spring cache manager whose regions this provider reports on. */
    private final CacheManager cacheManager;

    /**
     * Creates a Redis statistics provider over the given manager.
     *
     * @param cacheManager the manager whose regions this provider
     *                     reports on, never {@code null}.
     */
    public RedisCacheStatisticsProvider(final CacheManager cacheManager) {

        this.cacheManager = Objects.requireNonNull(cacheManager, "cacheManager");
    }

    @Override
    public String backend() {

        return BACKEND_NAME;
    }

    @Override
    public Set<String> regionNames() {

        return new LinkedHashSet<>(cacheManager.getCacheNames());
    }

    @Override
    public Optional<CacheStatistics> statisticsFor(final String region) {

        Objects.requireNonNull(region, "region");

        if (!cacheManager.getCacheNames().contains(region)) {

            return Optional.empty();
        }
        final Cache springCache = cacheManager.getCache(region);

        if (!(springCache instanceof final RedisCache redisCache)) {

            return Optional.empty();
        }
        return Optional.of(toStatistics(redisCache));
    }

    private static CacheStatistics toStatistics(final RedisCache redisCache) {

        final org.springframework.data.redis.cache.CacheStatistics stats = redisCache.getStatistics();
        return new CacheStatistics(stats.getHits(), stats.getMisses(), stats.getDeletes(),
            CacheStatistics.UNKNOWN_SIZE);
    }
}
