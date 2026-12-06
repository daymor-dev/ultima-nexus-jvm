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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

/**
 * {@link CacheStatisticsProvider} that combines an operator's view
 * of the near (Caffeine) and far (Redis) tier statistics into a
 * single {@code hybrid} backend report, summing per-region counters
 * across both tiers.
 *
 * <p>
 * The hybrid backend is composed of two underlying
 * {@link CacheStatisticsProvider}s (typically the framework's
 * {@code CaffeineCacheStatisticsProvider} and
 * {@code RedisCacheStatisticsProvider}). For each region this
 * provider returns the sum of {@code hits}, {@code misses} and
 * {@code evictions} across both tiers; {@code size} returns the
 * near-tier size when known, falling back to
 * {@link CacheStatistics#UNKNOWN_SIZE}.
 * </p>
 *
 * <p>
 * Per-tier breakdown is still available — the actuator endpoint
 * aggregates every {@link CacheStatisticsProvider} bean on the
 * context, so the near + far providers register alongside this
 * hybrid one and the actuator response carries three sections.
 * </p>
 *
 * <p>
 * The framework's hybrid auto-config registers this provider as a
 * separate bean from the two tier providers, so an operator can
 * see both the combined hybrid view and the per-tier breakdown in
 * a single {@code /actuator/cachestats} call without losing detail.
 * </p>
 *
 * <p>
 * Thread-safe; suitable for actuator polling.
 * </p>
 *
 * {@snippet :
 *
 * HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(nearProvider, farProvider);
 *
 * CacheStatistics combined = provider.statisticsFor("company").orElseThrow();
 * System.out.printf("hybrid ratio=%.2f, near size=%d%n", combined.hitRatio(), combined.size());
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheStatisticsProvider
 * @since  0.9.0
 */
public final class HybridCacheStatisticsProvider implements CacheStatisticsProvider {

    /** Short identifier this provider declares for {@link #backend()}. */
    public static final String BACKEND_NAME = "hybrid";

    /** Provider for the near (typically Caffeine) tier. */
    private final CacheStatisticsProvider nearProvider;

    /** Provider for the far (typically Redis) tier. */
    private final CacheStatisticsProvider farProvider;

    /**
     * Creates a hybrid statistics provider composing the supplied
     * near and far tier providers.
     *
     * @param nearProvider the near-tier provider, never
     *                     {@code null}.
     * @param farProvider  the far-tier provider, never
     *                     {@code null}.
     */
    public HybridCacheStatisticsProvider(
        final CacheStatisticsProvider nearProvider, final CacheStatisticsProvider farProvider) {

        this.nearProvider = Objects.requireNonNull(nearProvider, "nearProvider");
        this.farProvider = Objects.requireNonNull(farProvider, "farProvider");
    }

    @Override
    public String backend() {

        return BACKEND_NAME;
    }

    @Override
    public Set<String> regionNames() {

        final Set<String> merged = new LinkedHashSet<>(nearProvider.regionNames());
        merged.addAll(farProvider.regionNames());
        return merged;
    }

    @Override
    public Optional<CacheStatistics> statisticsFor(final String region) {

        Objects.requireNonNull(region, "region");
        final Optional<CacheStatistics> nearStats = nearProvider.statisticsFor(region);
        final Optional<CacheStatistics> farStats = farProvider.statisticsFor(region);

        if (nearStats.isEmpty() && farStats.isEmpty()) {

            return Optional.empty();
        }
        final CacheStatistics near = nearStats.orElseGet(CacheStatistics::empty);
        final CacheStatistics far = farStats.orElseGet(CacheStatistics::empty);
        return Optional.of(combine(near, far));
    }

    private static CacheStatistics combine(final CacheStatistics near, final CacheStatistics far) {

        return new CacheStatistics(near.hits() + far.hits(), near.misses() + far.misses(),
            near.evictions() + far.evictions(), near.size());
    }
}
