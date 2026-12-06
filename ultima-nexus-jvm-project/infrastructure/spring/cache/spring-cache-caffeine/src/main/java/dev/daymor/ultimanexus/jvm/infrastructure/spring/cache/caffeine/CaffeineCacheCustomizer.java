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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.cache.autoconfigure.CacheManagerCustomizer;
import org.springframework.cache.caffeine.CaffeineCacheManager;

/**
 * Spring Boot {@link CacheManagerCustomizer} that applies the
 * framework's per-region {@link CaffeineRegionSpec} TTL /
 * maximum-size policy to a {@link CaffeineCacheManager} at startup.
 *
 * <p>
 * For each region in the supplied per-region map, calls
 * {@link CaffeineCacheManager#registerCustomCache(String,
 * com.github.benmanes.caffeine.cache.Cache)} with a Caffeine
 * instance configured from the region's spec — overriding the
 * cache manager's global Caffeine builder for that specific region.
 * Regions not in the per-region map fall through to the manager's
 * global builder (which the manager's downstream consumers
 * configure independently).
 * </p>
 *
 * <p>
 * When a region spec sets neither {@code ttl} nor {@code maximumSize}
 * the registered cache has neither expiry nor a size cap — a
 * deliberately permissive shape so the auto-config layer can opt
 * out of overriding the manager's defaults for individual regions.
 * </p>
 *
 * <p>
 * Iteration order over the supplied map is preserved (the carrier
 * defensively copies into a {@link LinkedHashMap}) so the
 * customizer's effect is deterministic across startups — useful
 * when the application orders cache registrations to control which
 * region wins under name collisions.
 * </p>
 *
 * <p>
 * Thread-safe; {@code customize} is intended to run once at
 * application startup before the manager is published, but the
 * customizer itself is stateless after construction.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, CaffeineRegionSpec> perRegion = Map.of("company", new CaffeineRegionSpec(Duration.ofMinutes(30), 5_000L),
 *     "company-all", new CaffeineRegionSpec(Duration.ofMinutes(5), 100L));
 *
 * CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(perRegion);
 * // Spring Boot invokes customizer.customize(caffeineCacheManager) at startup.
 * }
 *
 * @author Malcolm Rozé
 * @see    CaffeineRegionSpec
 * @since  0.9.0
 */
public final class CaffeineCacheCustomizer implements CacheManagerCustomizer<CaffeineCacheManager> {

    /** Per-region specs, insertion-ordered, never modified after construction. */
    private final Map<String, CaffeineRegionSpec> perRegion;

    /**
     * Creates a Caffeine customizer applying the supplied
     * per-region specs.
     *
     * @param perRegion the per-region specs, keyed by cache region
     *                  name; may be empty (no per-region overrides
     *                  applied). The map is defensively copied to
     *                  guarantee immutability and stable iteration
     *                  order.
     */
    public CaffeineCacheCustomizer(final Map<String, CaffeineRegionSpec> perRegion) {

        Objects.requireNonNull(perRegion, "perRegion");
        this.perRegion = Collections.unmodifiableMap(new LinkedHashMap<>(perRegion));
    }

    @Override
    public void customize(final CaffeineCacheManager cacheManager) {

        Objects.requireNonNull(cacheManager, "cacheManager");

        for (final Map.Entry<String, CaffeineRegionSpec> entry: perRegion.entrySet()) {

            cacheManager.registerCustomCache(entry.getKey(), buildCaffeine(entry.getValue()).build());
        }
    }

    private static Caffeine<Object, Object> buildCaffeine(final CaffeineRegionSpec spec) {

        final Caffeine<Object, Object> builder = Caffeine.newBuilder().recordStats();
        final Duration ttl = spec.ttl();

        if (ttl != null) {

            builder.expireAfterWrite(ttl);
        }
        final Long maximumSize = spec.maximumSize();

        if (maximumSize != null) {

            builder.maximumSize(maximumSize);
        }
        return builder;
    }
}
