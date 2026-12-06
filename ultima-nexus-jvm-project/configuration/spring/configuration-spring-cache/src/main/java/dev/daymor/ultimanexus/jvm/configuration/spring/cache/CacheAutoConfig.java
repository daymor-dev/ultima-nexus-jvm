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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.io.Serializable;
import java.util.List;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.CacheRegionResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.EntityCacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.TenantAwareCacheKeyGenerator;

/**
 * Framework cache auto-configuration: registers the default
 * {@link CacheKeyGenerator} and {@link CacheRegionResolver} beans
 * and exposes the bound {@link CacheProperties}.
 *
 * <p>
 * Both bean methods back off via
 * {@link ConditionalOnMissingBean} so an application can supply
 * its own implementations — typical reasons being a
 * tenant-prefixing key generator or a region resolver
 * that consults a centrally-managed naming registry.
 * </p>
 *
 * <p>
 * The auto-config does NOT register a {@code CacheManager}.
 * Spring Boot's own cache auto-configure (in
 * {@code spring-boot-cache}) already does that, selecting the
 * provider from the classpath (Caffeine, Redis, ...) or from
 * {@code spring.cache.type}. This module's responsibility is the
 * framework-specific helpers around that selection.
 * </p>
 *
 * <p>
 * Backs off completely when
 * {@code ultima-nexus.cache.enabled=false} so the framework's
 * cache layer can be disabled at runtime without removing any
 * starter from the classpath.
 * </p>
 *
 * {@snippet :
 * // application.properties
 * // ultima-nexus.cache.enabled = true (default)
 * // spring.cache.type = caffeine (or auto-detected)
 * }
 *
 * @author Malcolm Rozé
 * @see    CacheProperties
 * @see    CacheKeyGenerator
 * @see    CacheRegionResolver
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "ultima-nexus.cache", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(CacheProperties.class)
@EnableCaching
public class CacheAutoConfig {

    /**
     * Registers the framework default
     * {@link EntityCacheKeyGenerator} as the application's
     * {@link CacheKeyGenerator} bean when none is present.
     *
     * @param  <I> the entity's identifier type.
     * @return     the default key generator.
     */
    @Bean
    @ConditionalOnMissingBean
    public <I extends Comparable<? super I> & Serializable> CacheKeyGenerator<I> ultimaNexusCacheKeyGenerator() {

        return new EntityCacheKeyGenerator<>();
    }

    /**
     * Registers the {@link CacheRegionResolver} the rest of the
     * runtime consults to compute cache region names that agree
     * with the codegen weave's emitted literals.
     *
     * @return the region resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public CacheRegionResolver ultimaNexusCacheRegionResolver() {

        return new CacheRegionResolver();
    }

    /**
     * Registers the {@link TenantAwareCacheKeyGenerator} decorator
     * as the {@link Primary @Primary} {@link CacheKeyGenerator} so
     * every key it builds gets a {@code "tenant:<id>:"} prefix
     * resolved from the {@link TenantContextAccessor}. It serves code
     * that uses the {@code EntityCache} port; the generated
     * {@code @Cached} service caches do not use it and are refused
     * for a {@code @TenantScoped} entity.
     *
     * <p>
     * Triple-gated: the framework cache layer is enabled
     * ({@code ultima-nexus.cache.enabled}, default {@code true}),
     * the tenant-aware path is opted into
     * ({@code ultima-nexus.cache.tenant.enabled}, default
     * {@code false} — the application must opt in for multi-tenant
     * deployments), and a {@link TenantContextAccessor} bean is on
     * the context (the tenancy runtime publishes one, or the
     * application supplies one reading the tenant from a header, JWT
     * claim, sub-domain, or thread-local). When any gate is
     * absent the framework's no-tenant
     * {@link EntityCacheKeyGenerator} remains in place and behaves
     * exactly as a single-tenant cache.
     * </p>
     *
     * @param  <I>            the entity's identifier type.
     * @param  delegate       the framework default key generator
     *                        registered above, which produces the
     *                        entity-level key the tenant prefix
     *                        wraps.
     * @param  tenantAccessor the application-supplied tenant context
     *                        accessor.
     * @return                the tenant-aware decorator marked
     *                        {@code @Primary}.
     */
    @Bean
    @Primary
    @ConditionalOnBean(TenantContextAccessor.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.cache.tenant", name = "enabled", havingValue = "true")
    public <
        I extends Comparable<? super I> & Serializable> CacheKeyGenerator<I> ultimaNexusTenantAwareCacheKeyGenerator(
            final CacheKeyGenerator<I> delegate, final TenantContextAccessor tenantAccessor) {

        return new TenantAwareCacheKeyGenerator<>(delegate, tenantAccessor);
    }

    /**
     * Registers a {@link BeanPostProcessor} that wraps every
     * {@code CacheManager} bean in
     * {@code TransactionAwareCacheManagerProxy} so cache writes /
     * evictions performed inside a {@code @Transactional} method
     * are deferred until the surrounding transaction commits.
     *
     * <p>
     * Gated on {@code ultima-nexus.cache.transaction-aware} (default
     * {@code true}); set to {@code false} to disable the wrap when
     * cache operations never run inside a transaction or when the
     * application supplies its own pre-wrapped {@code CacheManager}.
     * Returned as {@code static} so the post-processor is
     * instantiated early enough to see every {@code CacheManager}
     * created by Spring Boot's downstream auto-configs (Caffeine,
     * Redis, the framework's hybrid composite).
     * </p>
     *
     * @return the transaction-aware cache manager post-processor.
     */
    @Bean
    @ConditionalOnMissingBean(TransactionAwareCacheManagerPostProcessor.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.cache", name = "transaction-aware", matchIfMissing = true)
    public static BeanPostProcessor ultimaNexusTransactionAwareCacheManagerPostProcessor() {

        return new TransactionAwareCacheManagerPostProcessor();
    }

    /**
     * Nested configuration registering the
     * {@link CacheStatsEndpoint} actuator endpoint when Spring Boot
     * Actuator is on the classpath. Nested so the outer
     * {@link CacheAutoConfig} does not trigger a
     * {@code MergedAnnotation} introspection warning when actuator
     * is absent (the typical case for a plain web application
     * without ops tooling).
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Endpoint.class)
    public static class CacheStatsEndpointConfig {

        /**
         * Registers the {@link CacheStatsEndpoint} bean aggregating
         * every {@link CacheStatisticsProvider} on the context.
         *
         * @param  providers the providers, never {@code null};
         *                   possibly empty (the endpoint returns an
         *                   empty body in that case).
         * @return           the actuator endpoint.
         */
        @Bean
        @ConditionalOnMissingBean(CacheStatsEndpoint.class)
        public CacheStatsEndpoint ultimaNexusCacheStatsEndpoint(final List<CacheStatisticsProvider> providers) {

            return new CacheStatsEndpoint(providers);
        }
    }
}
