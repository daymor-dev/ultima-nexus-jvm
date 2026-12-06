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
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link HybridCacheStatisticsProvider}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HybridCacheStatisticsProviderTest {

    /** Region only the near tier knows about. */
    private static final String NEAR_ONLY_REGION = "near-only";

    /** Region only the far tier knows about. */
    private static final String FAR_ONLY_REGION = "far-only";

    /** Region both tiers know about. */
    private static final String SHARED_REGION = "shared";

    /** Hits recorded for {@link #SHARED_REGION} in the near tier. */
    private static final long NEAR_SHARED_HITS = 5L;

    /** Misses recorded for {@link #SHARED_REGION} in the near tier. */
    private static final long NEAR_SHARED_MISSES = 2L;

    /** Eviction count recorded for {@link #SHARED_REGION} in the near tier. */
    private static final long NEAR_SHARED_EVICTIONS = 1L;

    /** Size of {@link #SHARED_REGION} in the near tier. */
    private static final long NEAR_SHARED_SIZE = 3L;

    /** Hits recorded for {@link #SHARED_REGION} in the far tier. */
    private static final long FAR_SHARED_HITS = 7L;

    /** Misses recorded for {@link #SHARED_REGION} in the far tier. */
    private static final long FAR_SHARED_MISSES = 4L;

    /** Eviction count recorded for {@link #SHARED_REGION} in the far tier. */
    private static final long FAR_SHARED_EVICTIONS = 2L;

    /** Backend label used by the near-tier stub provider. */
    private static final String NEAR_BACKEND = "near";

    /** Backend label used by the far-tier stub provider. */
    private static final String FAR_BACKEND = "far";

    @Test
    void shouldExposeHybridAsBackendName() {

        final HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(
            stubProvider(NEAR_BACKEND, Set.of()), stubProvider(FAR_BACKEND, Set.of()));

        assertThat(provider.backend()).isEqualTo(HybridCacheStatisticsProvider.BACKEND_NAME);
    }

    @Test
    void shouldRejectNullNearProvider() {

        assertThatNullPointerException()
            .isThrownBy(() -> new HybridCacheStatisticsProvider(null, stubProvider(FAR_BACKEND, Set.of())));
    }

    @Test
    void shouldRejectNullFarProvider() {

        assertThatNullPointerException()
            .isThrownBy(() -> new HybridCacheStatisticsProvider(stubProvider(NEAR_BACKEND, Set.of()), null));
    }

    @Test
    void shouldMergeRegionNamesAcrossTiersWithoutDuplication() {

        final HybridCacheStatisticsProvider provider
            = new HybridCacheStatisticsProvider(stubProvider(NEAR_BACKEND, Set.of(NEAR_ONLY_REGION, SHARED_REGION)),
                stubProvider(FAR_BACKEND, Set.of(FAR_ONLY_REGION, SHARED_REGION)));

        assertThat(provider.regionNames()).containsExactlyInAnyOrder(NEAR_ONLY_REGION, FAR_ONLY_REGION, SHARED_REGION);
    }

    @Test
    void shouldReturnEmptyWhenNeitherTierKnowsTheRegion() {

        final HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(
            stubProvider(NEAR_BACKEND, Set.of()), stubProvider(FAR_BACKEND, Set.of()));

        assertThat(provider.statisticsFor("missing")).isEmpty();
    }

    @Test
    void shouldSumCountersAcrossBothTiersForSharedRegion() {

        final CacheStatistics near
            = new CacheStatistics(NEAR_SHARED_HITS, NEAR_SHARED_MISSES, NEAR_SHARED_EVICTIONS, NEAR_SHARED_SIZE);
        final CacheStatistics far = new CacheStatistics(FAR_SHARED_HITS, FAR_SHARED_MISSES, FAR_SHARED_EVICTIONS,
            CacheStatistics.UNKNOWN_SIZE);
        final HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(
            stubProviderWithStats(SHARED_REGION, near), stubProviderWithStats(SHARED_REGION, far));

        final Optional<CacheStatistics> snapshot = provider.statisticsFor(SHARED_REGION);

        assertThat(snapshot).isPresent();
        final CacheStatistics combined = snapshot.orElseThrow();
        assertThat(combined.hits()).isEqualTo(NEAR_SHARED_HITS + FAR_SHARED_HITS);
        assertThat(combined.misses()).isEqualTo(NEAR_SHARED_MISSES + FAR_SHARED_MISSES);
        assertThat(combined.evictions()).isEqualTo(NEAR_SHARED_EVICTIONS + FAR_SHARED_EVICTIONS);
        assertThat(combined.size()).isEqualTo(NEAR_SHARED_SIZE);
    }

    @Test
    void shouldReportNearTierStatisticsWhenFarTierLacksRegion() {

        final CacheStatistics near
            = new CacheStatistics(NEAR_SHARED_HITS, NEAR_SHARED_MISSES, NEAR_SHARED_EVICTIONS, NEAR_SHARED_SIZE);
        final HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(
            stubProviderWithStats(NEAR_ONLY_REGION, near), stubProvider(FAR_BACKEND, Set.of()));

        final Optional<CacheStatistics> snapshot = provider.statisticsFor(NEAR_ONLY_REGION);

        assertThat(snapshot).isPresent();
        final CacheStatistics combined = snapshot.orElseThrow();
        assertThat(combined.hits()).isEqualTo(NEAR_SHARED_HITS);
        assertThat(combined.misses()).isEqualTo(NEAR_SHARED_MISSES);
        assertThat(combined.evictions()).isEqualTo(NEAR_SHARED_EVICTIONS);
        assertThat(combined.size()).isEqualTo(NEAR_SHARED_SIZE);
    }

    @Test
    void shouldReportFarTierStatisticsWhenNearTierLacksRegion() {

        final CacheStatistics far = new CacheStatistics(FAR_SHARED_HITS, FAR_SHARED_MISSES, FAR_SHARED_EVICTIONS,
            CacheStatistics.UNKNOWN_SIZE);
        final HybridCacheStatisticsProvider provider = new HybridCacheStatisticsProvider(
            stubProvider(NEAR_BACKEND, Set.of()), stubProviderWithStats(FAR_ONLY_REGION, far));

        final Optional<CacheStatistics> snapshot = provider.statisticsFor(FAR_ONLY_REGION);

        assertThat(snapshot).isPresent();
        final CacheStatistics combined = snapshot.orElseThrow();
        assertThat(combined.hits()).isEqualTo(FAR_SHARED_HITS);
        assertThat(combined.size()).isEqualTo(CacheStatistics.UNKNOWN_SIZE);
    }

    private static CacheStatisticsProvider stubProvider(final String backendName, final Set<String> regions) {

        return new CacheStatisticsProvider() {

            @Override
            public String backend() {

                return backendName;
            }

            @Override
            public Set<String> regionNames() {

                return new LinkedHashSet<>(regions);
            }

            @Override
            public Optional<CacheStatistics> statisticsFor(final String region) {

                return Optional.empty();
            }
        };
    }

    private static CacheStatisticsProvider stubProviderWithStats(final String region, final CacheStatistics stats) {

        return new CacheStatisticsProvider() {

            @Override
            public String backend() {

                return "tier";
            }

            @Override
            public Set<String> regionNames() {

                return Set.of(region);
            }

            @Override
            public Optional<CacheStatistics> statisticsFor(final String name) {

                if (region.equals(name)) {

                    return Optional.of(stats);
                }
                return Optional.empty();
            }
        };
    }
}
