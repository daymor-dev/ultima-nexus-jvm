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

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link CaffeineCacheStatisticsProvider}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CaffeineCacheStatisticsProviderTest {

    /** Region name used by the fixtures. */
    private static final String REGION = "company";

    /** Key seeded by the populate / hit-miss fixture helpers. */
    private static final String SEEDED_KEY = "k1";

    /** Value associated with {@link #SEEDED_KEY}. */
    private static final String SEEDED_VALUE = "v1";

    /** Key that is never populated — used to exercise the miss path. */
    private static final String MISSING_KEY = "k-missing";

    /** TTL applied to the region under test. */
    private static final Duration REGION_TTL = Duration.ofMinutes(10L);

    /** Maximum entry count applied to the region under test. */
    private static final Long REGION_MAX_SIZE = 100L;

    /** Spring Caffeine cache manager wired in {@link #setUp()}. */
    private CaffeineCacheManager cacheManager;

    /** Provider under test. */
    private CaffeineCacheStatisticsProvider provider;

    @BeforeEach
    void setUp() {

        cacheManager = new CaffeineCacheManager();
        new CaffeineCacheCustomizer(Map.of(REGION, new CaffeineRegionSpec(REGION_TTL, REGION_MAX_SIZE)))
            .customize(cacheManager);
        provider = new CaffeineCacheStatisticsProvider(cacheManager);
    }

    @Test
    void shouldExposeCaffeineAsBackendName() {

        assertThat(provider.backend()).isEqualTo(CaffeineCacheStatisticsProvider.BACKEND_NAME);
    }

    @Test
    void shouldRejectNullCacheManager() {

        assertThatNullPointerException().isThrownBy(() -> new CaffeineCacheStatisticsProvider(null));
    }

    @Test
    void shouldEnumerateRegisteredRegions() {

        assertThat(provider.regionNames()).containsExactly(REGION);
    }

    @Test
    void shouldReturnEmptyForUnknownRegion() {

        assertThat(provider.statisticsFor("missing")).isEmpty();
    }

    @Test
    void shouldReportHitsMissesAndSize() {

        final Cache cache = cacheManager.getCache(REGION);
        assertThat(cache).isNotNull();
        cache.put(SEEDED_KEY, SEEDED_VALUE);
        cache.get(SEEDED_KEY);
        cache.get(SEEDED_KEY);
        cache.get(MISSING_KEY);

        final Optional<CacheStatistics> stats = provider.statisticsFor(REGION);

        assertThat(stats).isPresent();
        final CacheStatistics actual = stats.orElseThrow();
        assertThat(actual.hits()).isEqualTo(2L);
        assertThat(actual.misses()).isEqualTo(1L);
        assertThat(actual.size()).isEqualTo(1L);
    }
}
