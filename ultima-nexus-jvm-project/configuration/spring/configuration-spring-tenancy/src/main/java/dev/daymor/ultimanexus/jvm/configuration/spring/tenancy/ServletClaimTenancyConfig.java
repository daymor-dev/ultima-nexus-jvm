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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.Map;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ClaimTenantFilter;

/**
 * Binds the tenant of the caller's validated token on a servlet application, inside Spring Security's filter chain.
 *
 * <p>
 * The tenant is read from the principal the chain authenticated, so the {@link ClaimTenantFilter} is a filter of
 * the chain itself, placed right after its {@link AnonymousAuthenticationFilter}: every authentication filter has
 * run by then (a bearer token, a session, HTTP Basic), and the authorization filter, the exception translation and
 * the controller all run inside it, under the bound tenant. It is contributed as a {@code Customizer<HttpSecurity>}
 * bean, which Spring Security applies to every chain built from its {@link HttpSecurity} bean: the framework's own
 * chain and any chain the application declares. It is never registered with the servlet container: a filter
 * ordered there relative to Spring Security depends on the order Spring Boot's security module gives the chain,
 * and without that module the chain runs last and the tenant filter sees nobody.
 * </p>
 *
 * <p>
 * The application refuses to start when the tenant could not be bound: without Spring Security's configuration
 * module, without a {@link SecurityContextAccessor} exposing the caller, without any {@link SecurityFilterChain},
 * or with a chain built without the {@link HttpSecurity} bean, which therefore lacks the filter.
 * </p>
 *
 * {@snippet :
 *
 * // Registered through TenancyAutoConfig's @Import when ultima-nexus.tenancy.resolver=CLAIM;
 * // every SecurityFilterChain built from the HttpSecurity bean gets the filter:
 * @Bean
 * SecurityFilterChain api(HttpSecurity http) throws Exception {
 *
 *     return http.oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults())).build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ClaimTenantFilter
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "ultima-nexus.tenancy", name = "resolver", havingValue = "CLAIM")
public class ServletClaimTenancyConfig {

    /** How a refusal to start under claim resolution begins. */
    private static final String REFUSAL
        = "ultima-nexus.tenancy.resolver=CLAIM reads the tenant from the authenticated caller's token, but ";

    /**
     * Places the claim tenant filter in every chain built from Spring Security's {@link HttpSecurity} bean.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(HttpSecurity.class)
    static class ChainConfig {

        /**
         * Contributes the claim tenant filter to every chain built from the {@link HttpSecurity} bean, right after
         * the anonymous-authentication filter.
         *
         * @param  tenantContext           the tenant holder the token's tenant is bound into.
         * @param  loggingContext          the logging context the tenant id is bound onto.
         * @param  securityContextAccessor the source of the authenticated caller's claims.
         * @param  properties              the bound tenancy configuration.
         * @return                         the chain customizer.
         */
        @Bean
        @ConditionalOnMissingBean(name = "ultimaNexusClaimTenantSecurityCustomizer")
        Customizer<HttpSecurity> ultimaNexusClaimTenantSecurityCustomizer(
            final TenantContext tenantContext, final LoggingContext loggingContext,
            final ObjectProvider<SecurityContextAccessor> securityContextAccessor, final TenancyProperties properties) {

            final SecurityContextAccessor accessor = securityContextAccessor.getIfAvailable();

            if (accessor == null) {

                throw new IllegalStateException(REFUSAL
                    + "no SecurityContextAccessor bean exposes the caller: add the "
                    + "framework's security module and a token-authenticating Spring Security filter chain, or "
                    + "resolve the tenant from a header");
            }
            final ClaimTenantFilter filter = new ClaimTenantFilter(tenantContext, loggingContext, accessor,
                properties.claimName(), properties.headerName());
            return http -> http.addFilterAfter(filter, AnonymousAuthenticationFilter.class);
        }

        /**
         * Refuses to start when no Spring Security filter chain carries the claim tenant filter: every request
         * would then run without a tenant.
         *
         * @param  beanFactory the factory the application's Spring Security filter chains are read from.
         * @return             the startup check.
         */
        @Bean
        SmartInitializingSingleton ultimaNexusClaimTenantChainCheck(final ListableBeanFactory beanFactory) {

            return () -> verify(beanFactory.getBeansOfType(SecurityFilterChain.class));
        }

        private static void verify(final Map<String, SecurityFilterChain> chains) {

            if (chains.isEmpty()) {

                throw new IllegalStateException(REFUSAL
                    + "no Spring Security filter chain authenticates the caller: "
                    + "add the framework's security filter chain or declare a SecurityFilterChain built from the "
                    + "HttpSecurity bean, or resolve the tenant from a header");
            }

            for (final Map.Entry<String, SecurityFilterChain> chain: chains.entrySet()) {

                if (chain.getValue().getFilters().stream().noneMatch(ClaimTenantFilter.class::isInstance)) {

                    throw new IllegalStateException("ultima-nexus.tenancy.resolver=CLAIM binds the tenant inside "
                        + "every Spring Security filter chain, but the chain '"
                        + chain.getKey()
                        + "' was not built from the "
                        + "HttpSecurity bean and carries no claim tenant filter: build it from the HttpSecurity bean");
                }
            }
        }
    }

    /**
     * Refuses to start a servlet application whose tenant is read from the caller's token when Spring Security's
     * configuration module is absent: no chain could authenticate the caller, and every request would run without
     * a tenant.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingClass("org.springframework.security.config.annotation.web.builders.HttpSecurity")
    static class WithoutSecurityConfig {

        /**
         * Fails the startup with the reason.
         *
         * @return never returns.
         */
        @Bean
        ClaimTenantFilter ultimaNexusClaimTenantSecurityCustomizer() {

            throw new IllegalStateException(REFUSAL
                + "Spring Security's configuration module is not on the classpath "
                + "to authenticate the caller: add the framework's security filter chain, or resolve the tenant "
                + "from a header");
        }
    }
}
