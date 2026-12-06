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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

/**
 * {@link CacheStatisticsProvider} that reads Caffeine's native
 * {@link CacheStats} from every region a Spring {@link CacheManager}
 * (typically a {@code CaffeineCacheManager}, possibly wrapped in a
 * {@code TransactionAwareCacheManagerProxy}) currently owns.
 *
 * <p>
 * The framework's {@link CaffeineCacheCustomizer} unconditionally
 * calls {@link com.github.benmanes.caffeine.cache.Caffeine#recordStats()}
 * on every registered region, so this provider always observes
 * non-empty counters for regions configured through
 * {@code ultima-nexus.cache.regions.*}. Regions added directly to
 * the manager outside the framework (or via Spring Boot's default
 * builder) may or may not have stats recording enabled — when they
 * do not, Caffeine returns a stats object with all-zero counters
 * and this provider returns {@link CacheStatistics#empty()} for
 * those regions.
 * </p>
 *
 * <p>
 * Thread-safe; suitable for actuator polling.
 * </p>
 *
 * {@snippet :
 *
 * CaffeineCacheManager cacheManager = ...; // Spring Boot wires this
 *
 * CaffeineCacheStatisticsProvider provider = new CaffeineCacheStatisticsProvider(cacheManager);
 *
 * provider.regionNames().forEach(region -> {
 *
 *     CacheStatistics stats = provider.statisticsFor(region).orElse(CacheStatistics.empty());
 *     System.out.printf("%s: ratio=%.2f, size=%d%n", region, stats.hitRatio(), stats.size());
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    CaffeineCacheCustomizer
 * @see    CacheStatisticsProvider
 * @since  0.9.0
 */
public final class CaffeineCacheStatisticsProvider implements CacheStatisticsProvider {

    /** Short identifier this provider declares for {@link #backend()}. */
    public static final String BACKEND_NAME = "caffeine";

    /** The Spring cache manager whose regions this provider reports on. */
    private final CacheManager cacheManager;

    /**
     * Creates a Caffeine statistics provider over the given manager.
     *
     * @param cacheManager the manager whose regions this provider
     *                     reports on, never {@code null}.
     */
    public CaffeineCacheStatisticsProvider(final CacheManager cacheManager) {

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

        if (!(cacheManager.getCache(region) instanceof final CaffeineCache caffeineCache)) {

            return Optional.empty();
        }
        return Optional.of(toStatistics(caffeineCache.getNativeCache()));
    }

    private static CacheStatistics toStatistics(final Cache<Object, Object> nativeCache) {

        final CacheStats stats = nativeCache.stats();
        return new CacheStatistics(stats.hitCount(), stats.missCount(), stats.evictionCount(),
            nativeCache.estimatedSize());
    }
}
