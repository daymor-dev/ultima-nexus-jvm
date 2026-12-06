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

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default behaviour of
 * {@link CacheStatisticsProvider}, exercised through a minimal
 * inline implementation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheStatisticsProviderTest {

    /** Region name used in the provider tests. */
    private static final String REGION_A = "company";

    /** Region name used in the provider tests. */
    private static final String REGION_B = "tag";

    /** Backend short name used in the provider tests. */
    private static final String BACKEND = "stub";

    /** Sample hit count for {@code REGION_A}. */
    private static final long REGION_A_HITS = 10L;

    /** Sample size for {@code REGION_A}. */
    private static final long REGION_A_SIZE = 3L;

    @Test
    void shouldExposeBackendName() {

        final CacheStatisticsProvider provider = stubProvider(Map.of());

        assertThat(provider.backend()).isEqualTo(BACKEND);
    }

    @Test
    void shouldReturnEmptyForUnknownRegion() {

        final CacheStatisticsProvider provider = stubProvider(Map.of(REGION_A, sampleStats()));

        assertThat(provider.statisticsFor("missing")).isEmpty();
    }

    @Test
    void shouldEnumerateRegionsAndStatistics() {

        final CacheStatistics expected = sampleStats();
        final CacheStatisticsProvider provider = stubProvider(Map.of(REGION_A, expected));

        assertThat(provider.regionNames()).containsExactly(REGION_A);
        assertThat(provider.statisticsFor(REGION_A)).contains(expected);
    }

    @Test
    void shouldProduceSnapshotForEveryKnownRegion() {

        final CacheStatistics statsA = sampleStats();
        final CacheStatistics statsB = CacheStatistics.empty();
        final CacheStatisticsProvider provider = stubProvider(Map.of(REGION_A, statsA, REGION_B, statsB));

        final Map<String, CacheStatistics> snapshot = provider.snapshot();

        assertThat(snapshot).containsEntry(REGION_A, statsA).containsEntry(REGION_B, statsB).hasSize(2);
    }

    private static CacheStatistics sampleStats() {

        return new CacheStatistics(REGION_A_HITS, 0L, 0L, REGION_A_SIZE);
    }

    private static CacheStatisticsProvider stubProvider(final Map<String, CacheStatistics> regions) {

        return new CacheStatisticsProvider() {

            @Override
            public String backend() {

                return BACKEND;
            }

            @Override
            public Set<String> regionNames() {

                return regions.keySet();
            }

            @Override
            public Optional<CacheStatistics> statisticsFor(final String region) {

                return Optional.ofNullable(regions.get(region));
            }
        };
    }
}
