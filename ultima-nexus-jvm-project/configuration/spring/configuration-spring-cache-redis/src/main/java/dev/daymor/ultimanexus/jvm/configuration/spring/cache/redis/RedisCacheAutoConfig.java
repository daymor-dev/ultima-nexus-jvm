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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.redis;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisRegionSpec;

/**
 * Redis-specific auto-configuration that registers a
 * {@link RedisCacheCustomizer} bean derived from the framework's
 * {@link CacheProperties}.
 *
 * <p>
 * Spring Boot's own
 * {@code org.springframework.boot.cache.autoconfigure.RedisCacheConfiguration}
 * picks up the customizer and applies it to the
 * {@code RedisCacheManager} bean it constructs for the application,
 * so each region listed under
 * {@code ultima-nexus.cache.regions.*} ends up with its configured
 * TTL policy.
 * </p>
 *
 * <p>
 * Gated on Spring Data Redis on the classpath
 * ({@code @ConditionalOnClass({RedisCacheManager.class, RedisConnectionFactory.class})})
 * and on the framework cache master toggle
 * ({@code ultima-nexus.cache.enabled} defaulting to {@code true}).
 * Backs off the customizer bean via
 * {@link ConditionalOnMissingBean} so an application can supply a
 * fully custom {@code RedisCacheCustomizer} when needed.
 * </p>
 *
 * <p>
 * The size knob on {@link CacheProperties.RegionProperties#maxSize()}
 * is ignored at this layer — Redis has no per-region size cap and
 * enforcing one client-side would require a parallel write tracker
 * that the framework deliberately does not own. Per-region eviction
 * is governed by the Redis server's {@code maxmemory-policy}
 * configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CacheAutoConfig
 * @see    CacheProperties
 * @see    RedisCacheCustomizer
 * @since  0.9.0
 */
@AutoConfiguration
@AutoConfigureAfter({
    CacheAutoConfig.class, CacheAutoConfiguration.class
})
@ConditionalOnClass({
    RedisCacheManager.class, RedisConnectionFactory.class
})
@ConditionalOnProperty(prefix = "ultima-nexus.cache", name = "enabled", matchIfMissing = true)
public class RedisCacheAutoConfig {

    /**
     * Registers the {@link RedisCacheCustomizer} bean with the
     * per-region specs resolved from {@link CacheProperties}.
     *
     * @param  properties the bound cache properties.
     * @return            the configured customizer.
     */
    @Bean
    @ConditionalOnMissingBean
    public RedisCacheCustomizer ultimaNexusRedisCacheCustomizer(final CacheProperties properties) {

        return new RedisCacheCustomizer(toRegionSpecs(properties));
    }

    /**
     * Registers the {@link RedisCacheStatisticsProvider} bean that
     * reads Spring Data Redis' native stats from every region of the
     * provided {@code RedisCacheManager}.
     *
     * @param  cacheManager the Spring Boot-managed Redis cache
     *                      manager.
     * @return              the statistics provider.
     */
    @Bean
    @ConditionalOnBean(RedisCacheManager.class)
    @ConditionalOnMissingBean(RedisCacheStatisticsProvider.class)
    public CacheStatisticsProvider ultimaNexusRedisCacheStatisticsProvider(final CacheManager cacheManager) {

        return new RedisCacheStatisticsProvider(cacheManager);
    }

    private static Map<String, RedisRegionSpec> toRegionSpecs(final CacheProperties properties) {

        final Map<String, RedisRegionSpec> specs = new LinkedHashMap<>(properties.regions().size());

        for (final Map.Entry<String, CacheProperties.RegionProperties> entry: properties.regions().entrySet()) {

            specs.put(entry.getKey(), toSpec(entry.getValue(), properties.defaultTtl()));
        }
        return specs;
    }

    private static RedisRegionSpec toSpec(final CacheProperties.RegionProperties region, final Duration defaultTtl) {

        return new RedisRegionSpec(resolveTtl(region.ttl(), defaultTtl));
    }

    private static Duration resolveTtl(final Duration override, final Duration fallback) {

        final Duration candidate;

        if (override != null) {

            candidate = override;
        } else {

            candidate = fallback;
        }

        if (candidate == null || candidate.isZero() || candidate.isNegative()) {

            return null;
        }
        return candidate;
    }
}
