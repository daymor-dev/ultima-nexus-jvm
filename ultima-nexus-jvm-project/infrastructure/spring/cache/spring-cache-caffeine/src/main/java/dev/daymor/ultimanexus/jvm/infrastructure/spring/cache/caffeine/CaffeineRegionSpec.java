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

import org.jspecify.annotations.Nullable;

/**
 * Immutable spec for a single Caffeine cache region — the TTL and
 * maximum-size policy the
 * {@link CaffeineCacheCustomizer} applies when registering the
 * region's underlying Caffeine instance.
 *
 * <p>
 * Both knobs are nullable so a spec can opt out of either dimension:
 * </p>
 * <ul>
 * <li>{@code ttl == null} means no time-based expiry; entries live
 * until evicted by capacity or explicit invalidation.</li>
 * <li>{@code maximumSize == null} means no size cap; entries live
 * until evicted by TTL or explicit invalidation.</li>
 * </ul>
 *
 * <p>
 * Setting both to {@code null} is a degenerate "infinite cache"
 * spec — accepted at this layer, but the auto-config layer's
 * defaults always populate at least one knob so unbounded
 * production caches are not the framework default.
 * </p>
 *
 * <p>
 * The {@code ttl} corresponds to Caffeine's
 * {@code Caffeine#expireAfterWrite(Duration)} — entries expire a
 * fixed duration after their last write. Use {@code expireAfterAccess}
 * via a custom customizer when that's preferred; the framework
 * defaults to write-based expiry because it matches the typical
 * "DB cache" usage where stale-data risk is what the TTL is
 * bounding.
 * </p>
 *
 * @param  ttl         the write-based time-to-live, or {@code null}
 *                     for no expiry. When non-null, MUST be strictly
 *                     positive.
 * @param  maximumSize the maximum number of entries the region
 *                     holds before Caffeine evicts the
 *                     least-recently-accessed one, or {@code null}
 *                     for no size cap. When non-null, MUST be
 *                     strictly positive.
 * @author             Malcolm Rozé
 * @see                CaffeineCacheCustomizer
 * @since              0.9.0
 */
public record CaffeineRegionSpec(@Nullable Duration ttl, @Nullable Long maximumSize) {

    /**
     * Canonical constructor enforcing strictly-positive values
     * when either knob is supplied.
     *
     * @param ttl         see record components.
     * @param maximumSize see record components.
     */
    public CaffeineRegionSpec {

        if (ttl != null && (ttl.isZero() || ttl.isNegative())) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }

        if (maximumSize != null && maximumSize <= 0L) {

            throw new IllegalArgumentException("maximumSize must be strictly positive");
        }
    }
}
