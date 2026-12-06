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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link MicrometerHybridCacheMetrics} verifying
 * per-tier counter registration, region-tag separation, repeated
 * record-call accumulation, and counter memoisation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MicrometerHybridCacheMetricsTest {

    /** Sample region used in single-region tests. */
    private static final String REGION = "company";

    /** Second region used in tag-separation tests. */
    private static final String OTHER_REGION = "country";

    /** Shared registry; reset before each test. */
    private MeterRegistry registry;

    /** Metrics recorder under test. */
    private MicrometerHybridCacheMetrics metrics;

    @BeforeEach
    void setUp() {

        registry = new SimpleMeterRegistry();
        metrics = new MicrometerHybridCacheMetrics(registry);
    }

    @Test
    void shouldRecordNearHitOnHitsMeterWithNearTier() {

        metrics.recordNearHit(REGION);

        assertThat(
            counterCount(MicrometerHybridCacheMetrics.HITS_METER, MicrometerHybridCacheMetrics.NEAR_TIER, REGION))
            .isEqualTo(1.0);
    }

    @Test
    void shouldRecordFarHitOnHitsMeterWithFarTier() {

        metrics.recordFarHit(REGION);

        assertThat(counterCount(MicrometerHybridCacheMetrics.HITS_METER, MicrometerHybridCacheMetrics.FAR_TIER, REGION))
            .isEqualTo(1.0);
    }

    @Test
    void shouldRecordNearMissOnMissesMeterWithNearTier() {

        metrics.recordNearMiss(REGION);

        assertThat(
            counterCount(MicrometerHybridCacheMetrics.MISSES_METER, MicrometerHybridCacheMetrics.NEAR_TIER, REGION))
            .isEqualTo(1.0);
    }

    @Test
    void shouldRecordFarMissOnMissesMeterWithFarTier() {

        metrics.recordFarMiss(REGION);

        assertThat(
            counterCount(MicrometerHybridCacheMetrics.MISSES_METER, MicrometerHybridCacheMetrics.FAR_TIER, REGION))
            .isEqualTo(1.0);
    }

    @Test
    void shouldSeparateCountersByRegion() {

        metrics.recordNearHit(REGION);
        metrics.recordNearHit(REGION);
        metrics.recordNearHit(OTHER_REGION);

        assertThat(
            counterCount(MicrometerHybridCacheMetrics.HITS_METER, MicrometerHybridCacheMetrics.NEAR_TIER, REGION))
            .isEqualTo(2.0);
        assertThat(
            counterCount(MicrometerHybridCacheMetrics.HITS_METER, MicrometerHybridCacheMetrics.NEAR_TIER, OTHER_REGION))
            .isEqualTo(1.0);
    }

    @Test
    void shouldAccumulateRepeatedRecordCalls() {

        final int callCount = 3;

        for (int i = 0; i < callCount; i++) {

            metrics.recordNearHit(REGION);
        }

        assertThat(
            counterCount(MicrometerHybridCacheMetrics.HITS_METER, MicrometerHybridCacheMetrics.NEAR_TIER, REGION))
            .isEqualTo((double) callCount);
    }

    @Test
    void shouldRecordInvalidationPublishedOnPublishedMeter() {

        metrics.recordInvalidationPublished(REGION);
        metrics.recordInvalidationPublished(REGION);

        assertThat(invalidationCounterCount(MicrometerHybridCacheMetrics.PUBLISHED_METER, REGION)).isEqualTo(2.0);
    }

    @Test
    void shouldRecordInvalidationReceivedOnReceivedMeter() {

        metrics.recordInvalidationReceived(REGION);

        assertThat(invalidationCounterCount(MicrometerHybridCacheMetrics.RECEIVED_METER, REGION)).isEqualTo(1.0);
    }

    @Test
    void shouldMemoiseCounterInstancePerRegionTierTuple() {

        metrics.recordNearHit(REGION);
        metrics.recordNearHit(REGION);

        final long meterCount = registry.find(MicrometerHybridCacheMetrics.HITS_METER)
            .tag(MicrometerHybridCacheMetrics.TIER_TAG, MicrometerHybridCacheMetrics.NEAR_TIER)
            .tag(MicrometerHybridCacheMetrics.REGION_TAG, REGION)
            .counters()
            .size();
        assertThat(meterCount).isEqualTo(1L);
    }

    @Test
    void shouldRejectNullRegistry() {

        assertThatNullPointerException().isThrownBy(() -> new MicrometerHybridCacheMetrics(null))
            .withMessageContaining("registry");
    }

    private double counterCount(final String name, final String tier, final String region) {

        final Counter counter = registry.find(name)
            .tag(MicrometerHybridCacheMetrics.TIER_TAG, tier)
            .tag(MicrometerHybridCacheMetrics.REGION_TAG, region)
            .counter();

        if (counter == null) {

            return 0.0;
        }
        return counter.count();
    }

    private double invalidationCounterCount(final String name, final String region) {

        final Counter counter = registry.find(name).tag(MicrometerHybridCacheMetrics.REGION_TAG, region).counter();

        if (counter == null) {

            return 0.0;
        }
        return counter.count();
    }
}
