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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;

/**
 * Spring Boot
 * {@link RedisCacheManagerBuilderCustomizer} that applies the
 * framework's per-region {@link RedisRegionSpec} TTL policy to a
 * Redis {@code RedisCacheManager.RedisCacheManagerBuilder} at
 * startup.
 *
 * <p>
 * For each region in the supplied per-region map, calls
 * {@code RedisCacheManager.RedisCacheManagerBuilder#withCacheConfiguration(String, RedisCacheConfiguration)}
 * with a {@link RedisCacheConfiguration} derived from the region's
 * spec — overriding the builder's default configuration for that
 * specific region. Regions not in the per-region map fall through
 * to the builder's default configuration (which the auto-config
 * layer or Spring Boot configures independently).
 * </p>
 *
 * <p>
 * When a region spec sets {@code ttl == null} the registered
 * configuration does not call {@code entryTtl}, inheriting the
 * default configuration's TTL.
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
 * Map<String, RedisRegionSpec> perRegion = Map.of("company", new RedisRegionSpec(Duration.ofMinutes(30)),
 *     "company-all", new RedisRegionSpec(Duration.ofMinutes(5)));
 *
 * RedisCacheCustomizer customizer = new RedisCacheCustomizer(perRegion);
 * // Spring Boot invokes customizer.customize(redisCacheManagerBuilder) at startup.
 * }
 *
 * @author Malcolm Rozé
 * @see    RedisRegionSpec
 * @since  0.9.0
 */
public final class RedisCacheCustomizer implements RedisCacheManagerBuilderCustomizer {

    /** Per-region specs, insertion-ordered, never modified after construction. */
    private final Map<String, RedisRegionSpec> perRegion;

    /**
     * Creates a Redis customizer applying the supplied
     * per-region specs.
     *
     * @param perRegion the per-region specs, keyed by cache region
     *                  name; may be empty (no per-region overrides
     *                  applied). The map is defensively copied to
     *                  guarantee immutability and stable iteration
     *                  order.
     */
    public RedisCacheCustomizer(final Map<String, RedisRegionSpec> perRegion) {

        Objects.requireNonNull(perRegion, "perRegion");
        this.perRegion = Collections.unmodifiableMap(new LinkedHashMap<>(perRegion));
    }

    @Override
    public void customize(final RedisCacheManager.RedisCacheManagerBuilder builder) {

        Objects.requireNonNull(builder, "builder");
        builder.enableStatistics();

        for (final Map.Entry<String, RedisRegionSpec> entry: perRegion.entrySet()) {

            builder.withCacheConfiguration(entry.getKey(), buildConfiguration(entry.getValue()));
        }
    }

    private static RedisCacheConfiguration buildConfiguration(final RedisRegionSpec spec) {

        RedisCacheConfiguration configuration = RedisCacheConfiguration.defaultCacheConfig();
        final Duration ttl = spec.ttl();

        if (ttl != null) {

            configuration = configuration.entryTtl(ttl);
        }
        return configuration;
    }
}
