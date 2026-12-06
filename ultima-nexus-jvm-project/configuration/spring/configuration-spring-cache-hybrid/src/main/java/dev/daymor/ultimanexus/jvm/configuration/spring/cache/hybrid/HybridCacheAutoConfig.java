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

import java.util.UUID;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.caffeine.CaffeineCacheAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.redis.RedisCacheAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCacheMetrics;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationListener;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager;

/**
 * Auto-configuration wiring the framework's hybrid two-tier
 * cache: a {@link TwoTierCacheManager} composing a dedicated
 * {@link CaffeineCacheManager} (near) and a dedicated
 * {@link RedisCacheManager} (far), with a Redis pub/sub
 * listener that evicts the local near-cache entry on every
 * write committed by any other JVM in the cluster.
 *
 * <p>
 * Gated on Caffeine + Spring Data Redis on the classpath
 * AND opt-in via {@code ultima-nexus.cache.hybrid.enabled=true}.
 * The opt-in is required because the hybrid wires a
 * {@code @Primary} {@link org.springframework.cache.CacheManager} that overrides whatever
 * single-tier choice Spring Boot's cache cascade would have
 * picked — making it the default would surprise users who
 * pulled in the hybrid jar to evaluate it.
 * </p>
 *
 * <p>
 * The hybrid's near and far {@code CacheManager}s are framework-
 * private — the framework deliberately does NOT mark them
 * {@code @Primary} so user code that injects a raw
 * {@code CacheManager} bean gets the {@link TwoTierCacheManager}
 * composite (the only writable surface that fires invalidation).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TwoTierCacheManager
 * @see    HybridCacheProperties
 * @since  0.9.0
 */
@AutoConfiguration
@AutoConfigureAfter({
    CacheAutoConfig.class, CaffeineCacheAutoConfig.class, RedisCacheAutoConfig.class
})
@ConditionalOnClass({
    Caffeine.class, RedisCacheManager.class, RedisConnectionFactory.class
})
@ConditionalOnProperty(prefix = "ultima-nexus.cache.hybrid", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(HybridCacheProperties.class)
@Import(HybridCacheStatisticsConfig.class)
public class HybridCacheAutoConfig {

    /**
     * Registers this JVM's stable instance identifier (a fresh
     * {@link UUID} generated at startup) used to tag every
     * published invalidation message so the matching listener
     * can drop self-published messages.
     *
     * @return a fresh UUID generated at startup.
     */
    @Bean
    @ConditionalOnMissingBean(name = "ultimaNexusCacheInvalidationOrigin")
    public UUID ultimaNexusCacheInvalidationOrigin() {

        return UUID.randomUUID();
    }

    /**
     * The framework's dedicated near-cache manager, distinct
     * from any other {@code CaffeineCacheManager} the user might
     * register, so the hybrid's pub/sub listener has a stable
     * reference to evict against without affecting unrelated
     * cache wiring.
     *
     * @return a fresh {@link CaffeineCacheManager}.
     */
    @Bean
    @ConditionalOnMissingBean(name = "ultimaNexusHybridNearCacheManager")
    public CaffeineCacheManager ultimaNexusHybridNearCacheManager() {

        return new CaffeineCacheManager();
    }

    /**
     * The framework's dedicated far-cache manager built from the
     * application's {@link RedisConnectionFactory}.
     *
     * @param  connectionFactory the Spring Data Redis connection
     *                           factory.
     * @return                   a fresh {@link RedisCacheManager}.
     */
    @Bean
    @ConditionalOnMissingBean(name = "ultimaNexusHybridFarCacheManager")
    public RedisCacheManager ultimaNexusHybridFarCacheManager(final RedisConnectionFactory connectionFactory) {

        return RedisCacheManager.builder(connectionFactory).build();
    }

    /**
     * Registers the no-op {@link HybridCacheMetrics} fallback when
     * neither Micrometer nor a {@code MeterRegistry} is on the
     * context. The Micrometer-backed implementation lives in the
     * nested {@link HybridCacheMicrometerMetricsConfig} and wins
     * via {@link Primary @Primary} when active.
     *
     * @return the no-op metrics recorder.
     */
    @Bean
    @ConditionalOnMissingBean
    public HybridCacheMetrics ultimaNexusHybridCacheMetrics() {

        return HybridCacheMetrics.noop();
    }

    /**
     * Registers the cross-node near-invalidation publisher.
     *
     * @param  redisTemplate the Spring Data Redis template.
     * @param  properties    the hybrid cache properties (channel
     *                       name).
     * @param  origin        this JVM's instance identifier.
     * @param  metrics       the per-tier metrics recorder.
     * @return               the publisher bean.
     */
    @Bean
    @ConditionalOnMissingBean
    public NearCacheInvalidationPublisher ultimaNexusNearCacheInvalidationPublisher(
        final StringRedisTemplate redisTemplate, final HybridCacheProperties properties, final UUID origin,
        final HybridCacheMetrics metrics) {

        return new NearCacheInvalidationPublisher(redisTemplate, properties.invalidationChannel(), origin, metrics);
    }

    /**
     * Registers the cross-node near-invalidation listener.
     *
     * @param  nearCacheManager the framework's dedicated
     *                          near-cache manager.
     * @param  origin           this JVM's instance identifier.
     * @param  metrics          the per-tier metrics recorder.
     * @return                  the listener bean.
     */
    @Bean
    @ConditionalOnMissingBean
    public NearCacheInvalidationListener ultimaNexusNearCacheInvalidationListener(
        final CaffeineCacheManager nearCacheManager, final UUID origin, final HybridCacheMetrics metrics) {

        return new NearCacheInvalidationListener(nearCacheManager, origin, metrics);
    }

    /**
     * Registers the Redis message-listener container that
     * subscribes the listener to the configured pub/sub channel.
     *
     * @param  connectionFactory the Spring Data Redis connection
     *                           factory.
     * @param  listener          the near-invalidation listener.
     * @param  properties        the hybrid cache properties
     *                           (channel name).
     * @return                   the message-listener container.
     */
    @Bean
    @ConditionalOnMissingBean
    public RedisMessageListenerContainer ultimaNexusHybridListenerContainer(
        final RedisConnectionFactory connectionFactory, final NearCacheInvalidationListener listener,
        final HybridCacheProperties properties) {

        final RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(listener, new PatternTopic(properties.invalidationChannel()));
        return container;
    }

    /**
     * Registers the {@link TwoTierCacheManager} composing the
     * near and far managers, marked {@link Primary} so Spring
     * Cache's {@code @Cacheable} interceptor resolves against
     * the hybrid manager rather than either underlying tier.
     *
     * @param  nearCacheManager the framework's dedicated
     *                          near-cache manager.
     * @param  farCacheManager  the framework's dedicated
     *                          far-cache manager.
     * @param  publisher        the cross-node invalidation
     *                          publisher.
     * @param  metrics          the per-tier metrics recorder
     *                          threaded into every constructed
     *                          {@code HybridCache} instance.
     * @return                  the composite cache manager.
     */
    @Bean
    @Primary
    @ConditionalOnMissingBean(TwoTierCacheManager.class)
    public TwoTierCacheManager ultimaNexusHybridCacheManager(
        final CaffeineCacheManager nearCacheManager, final RedisCacheManager farCacheManager,
        final NearCacheInvalidationPublisher publisher, final HybridCacheMetrics metrics) {

        return new TwoTierCacheManager(nearCacheManager, farCacheManager, publisher, metrics);
    }

    /**
     * Nested configuration that registers the Micrometer-backed
     * {@link HybridCacheMetrics} when both {@link MeterRegistry}
     * is on the classpath and a registry bean is on the context.
     *
     * <p>
     * Marked {@link Primary @Primary} so it wins over the no-op
     * fallback registered on the outer auto-config. Hoisted to a
     * nested class so the {@link MeterRegistry} reference in the
     * bean method's signature is loaded only after the
     * {@code @ConditionalOnClass} guard passes — without this
     * indirection Spring's {@code MergedAnnotation} introspection
     * would emit a {@code WARN} on bare {@code @ConditionalOnBean}
     * for the missing class.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MeterRegistry.class)
    @ConditionalOnBean(MeterRegistry.class)
    public static class HybridCacheMicrometerMetricsConfig {

        /**
         * Registers the Micrometer-backed metrics recorder bound
         * to the application's {@link MeterRegistry}.
         *
         * @param  registry the application's meter registry.
         * @return          the Micrometer-backed metrics recorder.
         */
        @Bean
        @Primary
        @ConditionalOnMissingBean(MicrometerHybridCacheMetrics.class)
        public MicrometerHybridCacheMetrics ultimaNexusMicrometerHybridCacheMetrics(final MeterRegistry registry) {

            return new MicrometerHybridCacheMetrics(registry);
        }
    }
}
