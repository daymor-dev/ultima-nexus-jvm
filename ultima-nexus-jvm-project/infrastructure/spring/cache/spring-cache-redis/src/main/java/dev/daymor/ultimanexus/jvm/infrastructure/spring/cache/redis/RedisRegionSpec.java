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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis;

import java.time.Duration;

import org.jspecify.annotations.Nullable;

/**
 * Immutable spec for a single Redis cache region — the TTL policy
 * the {@link RedisCacheCustomizer} applies when registering the
 * region's {@code RedisCacheConfiguration} on the
 * {@code RedisCacheManagerBuilder}.
 *
 * <p>
 * The TTL knob is nullable so a spec can opt out of expiry: a
 * {@code null} TTL maps to {@code RedisCacheConfiguration#entryTtl}
 * not being called, and the region inherits Spring Data Redis's
 * default of "no expiry". The auto-config layer's defaults always
 * populate a TTL so unbounded production caches are not the
 * framework default.
 * </p>
 *
 * <p>
 * Redis has no per-region size cap — eviction is governed by the
 * Redis server's {@code maxmemory-policy} configuration, not by
 * the client. The spec deliberately omits a size knob; letting
 * applications mistakenly believe the framework can enforce one
 * would be a footgun.
 * </p>
 *
 * <p>
 * Null-value caching is left at Spring's default (enabled). The
 * framework's per-entity {@code @Cached(cacheNulls = false)} is
 * enforced at the codegen layer via
 * {@code @Cacheable(unless = "#result == null")} on the generated
 * service method, so the Redis configuration does not need to
 * duplicate the gate.
 * </p>
 *
 * @param  ttl the entry TTL, or {@code null} for no expiry (region
 *             inherits Spring's default). When non-null, MUST be
 *             strictly positive.
 * @author     Malcolm Rozé
 * @see        RedisCacheCustomizer
 * @since      0.9.0
 */
public record RedisRegionSpec(@Nullable Duration ttl) {

    /**
     * Canonical constructor enforcing a strictly-positive TTL
     * when supplied.
     *
     * @param ttl see record components.
     */
    public RedisRegionSpec {

        if (ttl != null && (ttl.isZero() || ttl.isNegative())) {

            throw new IllegalArgumentException("ttl must be strictly positive");
        }
    }
}
