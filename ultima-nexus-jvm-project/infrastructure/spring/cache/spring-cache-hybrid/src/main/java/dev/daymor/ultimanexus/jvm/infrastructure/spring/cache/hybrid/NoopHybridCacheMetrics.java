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

/**
 * Default no-op {@link HybridCacheMetrics} used when no Micrometer
 * {@code MeterRegistry} is on the context. Each record call is a
 * statically-empty method body so JIT inlines the call to nothing,
 * preserving the framework's zero-overhead default for users who
 * opt out of metrics or run without the Micrometer dependency.
 *
 * @author Malcolm Rozé
 * @see    HybridCacheMetrics#noop()
 * @since  0.9.0
 */
final class NoopHybridCacheMetrics implements HybridCacheMetrics {

    /** Shared singleton — stateless. */
    static final NoopHybridCacheMetrics INSTANCE = new NoopHybridCacheMetrics();

    private NoopHybridCacheMetrics() {

        // Singleton via INSTANCE
    }

    @Override
    public void recordNearHit(final String region) {

        // no-op
    }

    @Override
    public void recordNearMiss(final String region) {

        // no-op
    }

    @Override
    public void recordFarHit(final String region) {

        // no-op
    }

    @Override
    public void recordFarMiss(final String region) {

        // no-op
    }

    @Override
    public void recordInvalidationPublished(final String region) {

        // no-op
    }

    @Override
    public void recordInvalidationReceived(final String region) {

        // no-op
    }
}
