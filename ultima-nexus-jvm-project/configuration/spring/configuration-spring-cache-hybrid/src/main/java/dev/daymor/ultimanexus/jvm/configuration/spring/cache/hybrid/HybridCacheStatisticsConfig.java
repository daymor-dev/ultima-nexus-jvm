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

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheManager;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheStatisticsProvider;

/**
 * Configuration registering the {@link HybridCacheStatisticsProvider}
 * bean that combines the near (Caffeine) and far (Redis) tier
 * statistics into a single {@code hybrid} backend report. Extracted
 * from {@link HybridCacheAutoConfig} to keep the parent class
 * under PMD's {@code ExcessiveImports} threshold.
 *
 * <p>
 * Imported by {@link HybridCacheAutoConfig} so the registration
 * happens only when hybrid mode is opted into. The two parameters
 * are the framework-private near + far cache managers the parent
 * config registers as separate beans.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    HybridCacheAutoConfig
 * @see    HybridCacheStatisticsProvider
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class HybridCacheStatisticsConfig {

    /**
     * Registers the combined {@link HybridCacheStatisticsProvider}
     * composing fresh per-tier providers built from the framework's
     * dedicated near + far cache managers.
     *
     * @param  nearCacheManager the framework's dedicated near-cache
     *                          manager.
     * @param  farCacheManager  the framework's dedicated far-cache
     *                          manager.
     * @return                  the combined hybrid provider.
     */
    @Bean
    @ConditionalOnBean({
        CaffeineCacheManager.class, RedisCacheManager.class
    })
    @ConditionalOnMissingBean(HybridCacheStatisticsProvider.class)
    public CacheStatisticsProvider ultimaNexusHybridCacheStatisticsProvider(
        final CaffeineCacheManager nearCacheManager, final RedisCacheManager farCacheManager) {

        return new HybridCacheStatisticsProvider(new CaffeineCacheStatisticsProvider(nearCacheManager),
            new RedisCacheStatisticsProvider(farCacheManager));
    }
}
