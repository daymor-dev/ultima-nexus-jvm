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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link CacheStatsEndpoint}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheStatsEndpointTest {

    /** Top-level response key wrapping the per-backend map. */
    private static final String BACKENDS_KEY = "backends";

    /** Backend identifier for the stub provider. */
    private static final String CAFFEINE = "caffeine";

    /** Backend identifier for the secondary stub provider. */
    private static final String REDIS = "redis";

    /** Region name used in the fixtures. */
    private static final String REGION = "company";

    /** Sample hit count exposed by the stub statistics. */
    private static final long HITS = 12L;

    /** Sample miss count exposed by the stub statistics. */
    private static final long MISSES = 3L;

    /** Sample eviction count exposed by the stub statistics. */
    private static final long EVICTIONS = 1L;

    /** Sample entry count exposed by the stub statistics. */
    private static final long SIZE = 5L;

    @Test
    void shouldRejectNullProvidersList() {

        assertThatNullPointerException().isThrownBy(() -> new CacheStatsEndpoint(null));
    }

    @Test
    void shouldReturnEmptyBackendsMapWhenNoProvidersRegistered() {

        final CacheStatsEndpoint endpoint = new CacheStatsEndpoint(List.of());

        final Map<String, Object> body = endpoint.statistics();

        assertThat(body).containsKey(BACKENDS_KEY);
        assertThat(backendsOf(body)).isEmpty();
    }

    @Test
    void shouldSerialiseProviderSnapshotWithEveryStatisticsField() {

        final CacheStatsEndpoint endpoint
            = new CacheStatsEndpoint(List.of(stubProvider(CAFFEINE, REGION, sampleStats())));

        final Map<String, Object> body = endpoint.statistics();

        @SuppressWarnings("unchecked")
        final Map<String, Object> regions = (Map<String, Object>) backendsOf(body).get(CAFFEINE);
        @SuppressWarnings("unchecked")
        final Map<String, Object> stats = (Map<String, Object>) regions.get(REGION);
        assertThat(stats).containsEntry("hits", HITS)
            .containsEntry("misses", MISSES)
            .containsEntry("evictions", EVICTIONS)
            .containsEntry("size", SIZE)
            .containsKey("hitRatio");
    }

    @Test
    void shouldGroupRegionsByBackendName() {

        final CacheStatsEndpoint endpoint = new CacheStatsEndpoint(
            List.of(stubProvider(CAFFEINE, REGION, sampleStats()), stubProvider(REDIS, REGION, sampleStats())));

        final Map<String, Object> body = endpoint.statistics();

        assertThat(backendsOf(body)).containsKeys(CAFFEINE, REDIS);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> backendsOf(final Map<String, Object> body) {

        return (Map<String, Object>) body.get(BACKENDS_KEY);
    }

    @Test
    void shouldNarrowResponseToSingleBackendWhenSelectorProvided() {

        final CacheStatsEndpoint endpoint = new CacheStatsEndpoint(
            List.of(stubProvider(CAFFEINE, REGION, sampleStats()), stubProvider(REDIS, REGION, sampleStats())));

        final Map<String, Map<String, Object>> body = endpoint.statisticsForBackend(REDIS);

        assertThat(body).containsKey(REGION);
    }

    @Test
    void shouldReturnEmptyMapWhenSelectorMatchesNoBackend() {

        final CacheStatsEndpoint endpoint
            = new CacheStatsEndpoint(List.of(stubProvider(CAFFEINE, REGION, sampleStats())));

        assertThat(endpoint.statisticsForBackend("nonexistent")).isEmpty();
    }

    private static CacheStatistics sampleStats() {

        return new CacheStatistics(HITS, MISSES, EVICTIONS, SIZE);
    }

    private static CacheStatisticsProvider stubProvider(
        final String backendName, final String region, final CacheStatistics stats) {

        return new CacheStatisticsProvider() {

            @Override
            public String backend() {

                return backendName;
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
