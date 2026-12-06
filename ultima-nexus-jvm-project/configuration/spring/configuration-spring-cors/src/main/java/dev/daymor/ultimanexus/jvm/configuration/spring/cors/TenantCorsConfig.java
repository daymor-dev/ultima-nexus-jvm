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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Wires per-tenant CORS when multi-tenancy is on the classpath, a
 * {@link TenantContext} bean is present, and
 * {@code ultima-nexus.cors.tenant.enabled = true}.
 *
 * <p>
 * Isolated behind {@code @ConditionalOnClass(TenantContext.class)} so
 * {@link CorsAutoConfig} never forces a dependency on the tenancy
 * module: an application that uses CORS without multi-tenancy still
 * starts with the single application-wide policy. When all three gates
 * pass, this registers a {@code @Primary}
 * {@link TenantAwareCorsConfigurationSource} — which the CORS filter
 * picks up by type ahead of the base source — plus the built-in
 * properties-backed {@link TenantCorsOriginResolver} (wrapped in a
 * cache) unless the application supplies its own resolver.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantAwareCorsConfigurationSource
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CorsTenantProperties.class)
@ConditionalOnClass(TenantContext.class)
@ConditionalOnBean(TenantContext.class)
@ConditionalOnProperty(prefix = "ultima-nexus.cors.tenant", name = "enabled", havingValue = "true")
// Servlet-only, like the source it overrides: CorsConfigurationSource declares a method taking
// HttpServletRequest, so on a reactive-only classpath the type cannot be loaded and any bean definition
// naming it fails the whole context — before any other condition gets to exclude it.
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class TenantCorsConfig {

    /**
     * Registers the built-in properties-backed tenant-origin resolver,
     * memoised by a cache, unless the application supplies its own.
     *
     * @param  tenantProperties the bound per-tenant CORS configuration.
     * @return                  the cached tenant-origin resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantCorsOriginResolver ultimaNexusTenantCorsOriginResolver(final CorsTenantProperties tenantProperties) {

        final TenantCorsOriginResolver source = new PropertiesTenantCorsOriginResolver(tenantProperties.origins());
        return new CachingTenantCorsOriginResolver(source);
    }

    /**
     * Registers the {@code @Primary} per-tenant CORS source, resolving
     * each request's allowed origins from the current tenant and falling
     * back to the application-wide policy.
     *
     * @param  properties     the bound CORS configuration.
     * @param  tenantContext  the per-thread tenant holder.
     * @param  originResolver the tenant-origin resolver.
     * @return                the tenant-aware CORS source.
     */
    @Bean
    @Primary
    @ConditionalOnMissingBean(name = "ultimaNexusTenantAwareCorsConfigurationSource")
    public CorsConfigurationSource ultimaNexusTenantAwareCorsConfigurationSource(
        final CorsProperties properties, final TenantContext tenantContext,
        final TenantCorsOriginResolver originResolver) {

        final CorsConfiguration base = CorsPolicy.from(properties);
        return new TenantAwareCorsConfigurationSource(base, tenantContext, originResolver);
    }
}
