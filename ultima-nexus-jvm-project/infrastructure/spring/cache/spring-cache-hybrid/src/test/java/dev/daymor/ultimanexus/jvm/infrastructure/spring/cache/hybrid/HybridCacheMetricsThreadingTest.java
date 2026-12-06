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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link HybridCache} dispatches the right
 * {@link HybridCacheMetrics} call on every read-path outcome
 * (near hit, near miss + far hit, near miss + far miss). The
 * Micrometer-backed recorder is tested separately in the
 * configuration module; this test only proves the threading.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class HybridCacheMetricsThreadingTest {

    /** Cache region name. */
    private static final String REGION = "company";

    /** Key used for read-path tests. */
    private static final String KEY = "key";

    /** Value populated into either tier in tests that exercise a hit. */
    private static final String VALUE = "value";

    /** Event label for a near-hit record call. */
    private static final String NEAR_HIT_EVENT = "nearHit:";

    /** Event label for a near-miss record call. */
    private static final String NEAR_MISS_EVENT = "nearMiss:";

    /** Event label for a far-hit record call. */
    private static final String FAR_HIT_EVENT = "farHit:";

    /** Event label for a far-miss record call. */
    private static final String FAR_MISS_EVENT = "farMiss:";

    /** Near-cache instance used in every test. */
    private Cache near;

    /** Far-cache instance used in every test. */
    private Cache far;

    /** Recording stand-in for the metrics recorder. */
    private RecordingMetrics metrics;

    /** Publisher is mocked — the threading test does not exercise the cross-node path. */
    @Mock
    private NearCacheInvalidationPublisher publisher;

    /** Hybrid cache under test. */
    private HybridCache hybrid;

    @BeforeEach
    void setUp() {

        near = new ConcurrentMapCache(REGION + "-near");
        far = new ConcurrentMapCache(REGION + "-far");
        metrics = new RecordingMetrics();
        hybrid = new HybridCache(REGION, near, far, publisher, metrics);
    }

    @Test
    void shouldRecordNearHitWhenNearHasEntry() {

        near.put(KEY, VALUE);

        hybrid.get(KEY);

        assertThat(metrics.events).containsExactly(NEAR_HIT_EVENT + REGION);
    }

    @Test
    void shouldRecordNearMissThenFarHitWhenOnlyFarHasEntry() {

        far.put(KEY, VALUE);

        hybrid.get(KEY);

        assertThat(metrics.events).containsExactly(NEAR_MISS_EVENT + REGION, FAR_HIT_EVENT + REGION);
    }

    @Test
    void shouldRecordNearMissThenFarMissWhenNeitherTierHasEntry() {

        hybrid.get(KEY);

        assertThat(metrics.events).containsExactly(NEAR_MISS_EVENT + REGION, FAR_MISS_EVENT + REGION);
    }

    /**
     * Records every recorder call in order so tests can assert
     * the exact dispatch sequence without coupling to Micrometer.
     */
    private static final class RecordingMetrics implements HybridCacheMetrics {

        /** Captured event log, populated in dispatch order. */
        private final List<String> events = new ArrayList<>();

        @Override
        public void recordNearHit(final String region) {

            events.add(NEAR_HIT_EVENT + region);
        }

        @Override
        public void recordNearMiss(final String region) {

            events.add(NEAR_MISS_EVENT + region);
        }

        @Override
        public void recordFarHit(final String region) {

            events.add(FAR_HIT_EVENT + region);
        }

        @Override
        public void recordFarMiss(final String region) {

            events.add(FAR_MISS_EVENT + region);
        }

        @Override
        public void recordInvalidationPublished(final String region) {

            events.add("publish:" + region);
        }

        @Override
        public void recordInvalidationReceived(final String region) {

            events.add("receive:" + region);
        }
    }
}
