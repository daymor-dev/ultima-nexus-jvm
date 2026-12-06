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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Verifies the no-op {@link HybridCacheMetrics} default: every
 * record call is a swallowed no-op (no exception, no side
 * effect) and {@link HybridCacheMetrics#noop()} returns the
 * same singleton on every call so wiring it from multiple bean
 * factories does not allocate redundant instances.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NoopHybridCacheMetricsTest {

    /** Cache region name shared across every test. */
    private static final String REGION = "company";

    @Test
    void shouldReturnSameSingletonOnRepeatedNoopCalls() {

        assertThat(HybridCacheMetrics.noop()).isSameAs(HybridCacheMetrics.noop());
    }

    @Test
    void shouldSwallowEveryRecordCallWithoutThrowing() {

        final HybridCacheMetrics noop = HybridCacheMetrics.noop();

        assertThatCode(() -> {

            noop.recordNearHit(REGION);
            noop.recordNearMiss(REGION);
            noop.recordFarHit(REGION);
            noop.recordFarMiss(REGION);
            noop.recordInvalidationPublished(REGION);
            noop.recordInvalidationReceived(REGION);
        }).doesNotThrowAnyException();
    }
}
