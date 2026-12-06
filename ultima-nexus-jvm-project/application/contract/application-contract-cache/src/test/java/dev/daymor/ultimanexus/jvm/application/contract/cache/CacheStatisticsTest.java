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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Unit tests for {@link CacheStatistics}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheStatisticsTest {

    /** Sample hit count. */
    private static final long SAMPLE_HITS = 42L;

    /** Sample miss count. */
    private static final long SAMPLE_MISSES = 7L;

    /** Sample eviction count. */
    private static final long SAMPLE_EVICTIONS = 3L;

    /** Sample size count. */
    private static final long SAMPLE_SIZE = 100L;

    /** Floating-point delta tolerance used for {@link CacheStatistics#hitRatio()} assertions. */
    private static final double RATIO_DELTA = 0.0001d;

    /** Size value below the {@link CacheStatistics#UNKNOWN_SIZE} sentinel — used to assert the validation guard. */
    private static final long INVALID_SIZE = -2L;

    @Nested
    class EmptyTests {

        @Test
        void shouldReturnSharedEmptyInstance() {

            assertThat(CacheStatistics.empty()).isSameAs(CacheStatistics.empty());
        }

        @Test
        void shouldExposeZeroCountsOnEmpty() {

            final CacheStatistics empty = CacheStatistics.empty();

            assertThat(empty.hits()).isZero();
            assertThat(empty.misses()).isZero();
            assertThat(empty.evictions()).isZero();
        }

        @Test
        void shouldExposeUnknownSizeOnEmpty() {

            assertThat(CacheStatistics.empty().size()).isEqualTo(CacheStatistics.UNKNOWN_SIZE);
        }

        @Test
        void shouldReturnZeroHitRatioOnEmpty() {

            assertThat(CacheStatistics.empty().hitRatio()).isZero();
        }
    }

    @Nested
    class ComponentTests {

        @Test
        void shouldExposeProvidedCounts() {

            final CacheStatistics stats
                = new CacheStatistics(SAMPLE_HITS, SAMPLE_MISSES, SAMPLE_EVICTIONS, SAMPLE_SIZE);

            assertThat(stats.hits()).isEqualTo(SAMPLE_HITS);
            assertThat(stats.misses()).isEqualTo(SAMPLE_MISSES);
            assertThat(stats.evictions()).isEqualTo(SAMPLE_EVICTIONS);
            assertThat(stats.size()).isEqualTo(SAMPLE_SIZE);
        }

        @Test
        void shouldAllowUnknownSizeSentinel() {

            final CacheStatistics stats
                = new CacheStatistics(SAMPLE_HITS, SAMPLE_MISSES, SAMPLE_EVICTIONS, CacheStatistics.UNKNOWN_SIZE);

            assertThat(stats.size()).isEqualTo(CacheStatistics.UNKNOWN_SIZE);
        }
    }

    @Nested
    class ValidationTests {

        @Test
        void shouldRejectNegativeHits() {

            assertThatThrownBy(() -> new CacheStatistics(-1L, 0L, 0L, 0L)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldRejectNegativeMisses() {

            assertThatThrownBy(() -> new CacheStatistics(0L, -1L, 0L, 0L)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldRejectNegativeEvictions() {

            assertThatThrownBy(() -> new CacheStatistics(0L, 0L, -1L, 0L)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldRejectSizeBelowUnknownSentinel() {

            assertThatThrownBy(() -> new CacheStatistics(0L, 0L, 0L, INVALID_SIZE))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class HitRatioTests {

        @Test
        void shouldComputeHitRatioFromHitsAndMisses() {

            final CacheStatistics stats = new CacheStatistics(SAMPLE_HITS, SAMPLE_MISSES, 0L, 0L);

            final double expected = (double) SAMPLE_HITS / (SAMPLE_HITS + SAMPLE_MISSES);
            assertThat(stats.hitRatio()).isCloseTo(expected, within(RATIO_DELTA));
        }

        @Test
        void shouldReturnOneWhenAllRequestsHit() {

            assertThat(new CacheStatistics(SAMPLE_HITS, 0L, 0L, 0L).hitRatio()).isEqualTo(1.0d);
        }

        @Test
        void shouldReturnZeroWhenAllRequestsMiss() {

            assertThat(new CacheStatistics(0L, SAMPLE_MISSES, 0L, 0L).hitRatio()).isZero();
        }
    }
}
