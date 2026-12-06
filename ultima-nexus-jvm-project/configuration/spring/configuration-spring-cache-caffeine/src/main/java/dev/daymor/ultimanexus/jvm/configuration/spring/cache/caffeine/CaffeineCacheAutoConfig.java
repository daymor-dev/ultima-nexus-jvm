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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.caffeine;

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
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineRegionSpec;

/**
 * Caffeine-specific auto-configuration that registers a
 * {@link CaffeineCacheCustomizer} bean derived from the framework's
 * {@link CacheProperties}.
 *
 * <p>
 * Spring Boot's own
 * {@code org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration}
 * picks up the customizer and applies it to the
 * {@code CaffeineCacheManager} bean it constructs for the
 * application, so each region listed under
 * {@code ultima-nexus.cache.regions.*} ends up with its configured
 * TTL and maximum-size policy.
 * </p>
 *
 * <p>
 * Gated on Caffeine on the classpath
 * ({@code @ConditionalOnClass(CaffeineCacheManager.class)}) and on
 * the framework cache master toggle
 * ({@code ultima-nexus.cache.enabled} defaulting to {@code true}).
 * Backs off the customizer bean via
 * {@link ConditionalOnMissingBean} so an application can supply a
 * fully custom {@code CaffeineCacheCustomizer} when needed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CacheAutoConfig
 * @see    CacheProperties
 * @see    CaffeineCacheCustomizer
 * @since  0.9.0
 */
@AutoConfiguration
@AutoConfigureAfter({
    CacheAutoConfig.class, CacheAutoConfiguration.class
})
@ConditionalOnClass(CaffeineCacheManager.class)
@ConditionalOnProperty(prefix = "ultima-nexus.cache", name = "enabled", matchIfMissing = true)
public class CaffeineCacheAutoConfig {

    /** Sentinel value meaning "no size cap" / "no TTL" on the framework's size + TTL knobs. */
    private static final long UNBOUNDED_SENTINEL = 0L;

    /**
     * Registers the {@link CaffeineCacheCustomizer} bean with the
     * per-region specs resolved from {@link CacheProperties}.
     *
     * @param  properties the bound cache properties.
     * @return            the configured customizer.
     */
    @Bean
    @ConditionalOnMissingBean
    public CaffeineCacheCustomizer ultimaNexusCaffeineCacheCustomizer(final CacheProperties properties) {

        return new CaffeineCacheCustomizer(toRegionSpecs(properties));
    }

    /**
     * Registers the {@link CaffeineCacheStatisticsProvider} bean
     * that reads Caffeine's native stats from every region of the
     * provided {@code CaffeineCacheManager}.
     *
     * @param  cacheManager the Spring Boot-managed Caffeine cache
     *                      manager.
     * @return              the statistics provider.
     */
    @Bean
    @ConditionalOnBean(CaffeineCacheManager.class)
    @ConditionalOnMissingBean(CaffeineCacheStatisticsProvider.class)
    public CacheStatisticsProvider ultimaNexusCaffeineCacheStatisticsProvider(final CacheManager cacheManager) {

        return new CaffeineCacheStatisticsProvider(cacheManager);
    }

    private static Map<String, CaffeineRegionSpec> toRegionSpecs(final CacheProperties properties) {

        final Map<String, CaffeineRegionSpec> specs = new LinkedHashMap<>(properties.regions().size());

        for (final Map.Entry<String, CacheProperties.RegionProperties> entry: properties.regions().entrySet()) {

            specs.put(entry.getKey(), toSpec(entry.getValue(), properties.defaultTtl(), properties.defaultMaxSize()));
        }
        return specs;
    }

    private static CaffeineRegionSpec toSpec(
        final CacheProperties.RegionProperties region, final Duration defaultTtl, final long defaultMaxSize) {

        final Duration ttl = resolveTtl(region.ttl(), defaultTtl);
        final Long maxSize = resolveMaxSize(region.maxSize(), defaultMaxSize);
        return new CaffeineRegionSpec(ttl, maxSize);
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

    private static Long resolveMaxSize(final Long override, final long fallback) {

        final long candidate;

        if (override != null) {

            candidate = override;
        } else {

            candidate = fallback;
        }

        if (candidate <= UNBOUNDED_SENTINEL) {

            return null;
        }
        return candidate;
    }
}
