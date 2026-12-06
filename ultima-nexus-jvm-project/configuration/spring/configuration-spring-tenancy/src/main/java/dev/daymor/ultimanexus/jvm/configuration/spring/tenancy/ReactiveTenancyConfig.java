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

import java.time.Duration;
import java.util.Map;

import io.micrometer.context.ContextRegistry;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.CallerClaims;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.ReactiveClaimTenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.ReactiveTenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantThreadLocalAccessor;

/**
 * Binds the resolved tenant into the Reactor context for the whole
 * reactive request, and teaches Reactor to carry it across threads.
 *
 * <p>
 * The servlet {@code TenantFilter} {@link TenancyAutoConfig} registers has
 * no effect on a WebFlux application — there is no request thread to
 * confine a tenant to — so without this peer a reactive multi-tenant
 * application resolves no tenant at all and every tenant-scoped read
 * silently spans tenants. Registering it in tenancy's own module keeps the
 * module that owns the concept the one that decides how a tenant is bound,
 * rather than leaving the binding to whichever capability happens to want
 * it.
 * </p>
 *
 * <p>
 * Under {@code ultima-nexus.tenancy.resolver = CLAIM} the
 * {@link ReactiveClaimTenantFilter} binds the tenant of the caller's
 * validated token instead. It is a filter of Spring Security's web filter
 * chain itself, placed right after the anonymous-authentication filter, and
 * reads the caller from the security context the chain writes into the
 * Reactor context. It is never an application {@code WebFilter} bean: that
 * would run in the application's filter order, outside the chain.
 * </p>
 *
 * <p>
 * Registering the accessor and enabling automatic context propagation is
 * what lets a tenant bound at the edge survive the scheduler hops between
 * the filter and whatever reads it; both registrations are idempotent, so
 * a context restart re-applies them harmlessly.
 * </p>
 *
 * <p>
 * Isolated behind {@code @ConditionalOnClass} so {@link TenancyAutoConfig}
 * never references a reactive type directly: an application without the
 * reactive tenancy module on its classpath still starts, it simply gets
 * the servlet binding alone.
 * </p>
 *
 * {@snippet :
 * // Registered through TenancyAutoConfig's @Import — no application code
 * // is needed. Supply your own ReactiveTenantFilter bean to replace it.
 * }
 *
 * @author Malcolm Rozé
 * @see    TenancyAutoConfig
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(ReactiveTenantFilter.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
public class ReactiveTenancyConfig {

    /** How a refusal to start under claim resolution begins. */
    private static final String REFUSAL
        = "ultima-nexus.tenancy.resolver=CLAIM reads the tenant from the authenticated caller's token, but ";

    /** The property prefix of the tenancy runtime. */
    private static final String PREFIX = "ultima-nexus.tenancy";

    /** The property selecting where the tenant is read from. */
    private static final String RESOLVER_PROPERTY = "resolver";

    /**
     * Registers the reactive header tenant filter.
     *
     * @param  resolver      the tenant-identifier resolver.
     * @param  tenantContext the thread-confined tenant seam Reactor
     *                       restores around each hop.
     * @return               the reactive tenant filter.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveTenantFilter.class)
    @ConditionalOnProperty(prefix = PREFIX, name = RESOLVER_PROPERTY, havingValue = "HEADER", matchIfMissing = true)
    public ReactiveTenantFilter ultimaNexusReactiveTenantFilter(
        final TenantIdentifierResolver resolver, final TenantContext tenantContext) {

        propagate(tenantContext);
        return new ReactiveTenantFilter(resolver);
    }

    private static void propagate(final TenantContext tenantContext) {

        ContextRegistry.getInstance().registerThreadLocalAccessor(new TenantThreadLocalAccessor(tenantContext));
        Hooks.enableAutomaticContextPropagation();
    }

    /**
     * Binds the tenant of the caller's validated token on a reactive
     * application, inside the web filter chain Spring Security authenticates
     * the caller in.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        ServerHttpSecurity.class, AuthenticationPrincipals.class
    })
    @ConditionalOnProperty(prefix = PREFIX, name = RESOLVER_PROPERTY, havingValue = "CLAIM")
    static class ClaimTenancyConfig {

        /** The longest the startup check waits for a chain to list its filters. */
        private static final Duration LIST_FILTERS_TIMEOUT = Duration.ofSeconds(10);

        /**
         * Contributes the reactive claim tenant filter to every web filter
         * chain built from Spring Security's {@link ServerHttpSecurity} bean,
         * right after the anonymous-authentication filter, so every
         * authentication filter has run and authorization runs under the
         * bound tenant.
         *
         * @param  tenantContext the thread-confined tenant seam Reactor
         *                       restores around each hop.
         * @param  properties    the bound tenancy configuration.
         * @return               the chain customizer.
         */
        @Bean
        @ConditionalOnMissingBean(name = "ultimaNexusReactiveClaimTenantSecurityCustomizer")
        Customizer<ServerHttpSecurity> ultimaNexusReactiveClaimTenantSecurityCustomizer(
            final TenantContext tenantContext, final TenancyProperties properties) {

            propagate(tenantContext);
            final CallerClaims claims = () -> ReactiveSecurityContextHolder.getContext()
                .flatMap(context -> Mono.justOrEmpty(AuthenticationPrincipals.toPrincipal(context.getAuthentication())))
                .map(Principal::claims);
            final ReactiveClaimTenantFilter filter
                = new ReactiveClaimTenantFilter(claims, properties.claimName(), properties.headerName());
            return http -> http.addFilterAfter(filter, SecurityWebFiltersOrder.ANONYMOUS_AUTHENTICATION);
        }

        /**
         * Refuses to start when no Spring Security web filter chain carries
         * the claim tenant filter: every request would then run without a
         * tenant.
         *
         * @param  beanFactory the factory the application's web filter chains
         *                     are read from.
         * @return             the startup check.
         */
        @Bean
        SmartInitializingSingleton ultimaNexusReactiveClaimTenantChainCheck(final ListableBeanFactory beanFactory) {

            return () -> verify(beanFactory.getBeansOfType(SecurityWebFilterChain.class));
        }

        private static void verify(final Map<String, SecurityWebFilterChain> chains) {

            if (chains.isEmpty()) {

                throw new IllegalStateException(REFUSAL
                    + "no Spring Security web filter chain authenticates the "
                    + "caller: add the framework's security filter chain or declare a SecurityWebFilterChain built "
                    + "from the ServerHttpSecurity bean, or resolve the tenant from a header");
            }

            for (final Map.Entry<String, SecurityWebFilterChain> chain: chains.entrySet()) {

                final Boolean bound = chain.getValue()
                    .getWebFilters()
                    .any(ReactiveClaimTenantFilter.class::isInstance)
                    .block(LIST_FILTERS_TIMEOUT);

                if (!Boolean.TRUE.equals(bound)) {

                    throw new IllegalStateException("ultima-nexus.tenancy.resolver=CLAIM binds the tenant inside "
                        + "every Spring Security web filter chain, but the chain '"
                        + chain.getKey()
                        + "' was not "
                        + "built from the ServerHttpSecurity bean and carries no claim tenant filter: build it from "
                        + "the ServerHttpSecurity bean");
                }
            }
        }
    }

    /**
     * Refuses to start a reactive application whose tenant is read from the
     * caller's token when Spring Security's configuration module or the
     * framework's security module is absent: no chain could authenticate the
     * caller, and every request would run without a tenant.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @Conditional(ClaimSecurityAbsent.class)
    @ConditionalOnProperty(prefix = PREFIX, name = RESOLVER_PROPERTY, havingValue = "CLAIM")
    static class ClaimWithoutSecurityConfig {

        /**
         * Fails the startup with the reason.
         *
         * @return never returns.
         */
        @Bean
        ReactiveClaimTenantFilter ultimaNexusReactiveClaimTenantSecurityCustomizer() {

            throw new IllegalStateException(REFUSAL
                + "Spring Security's configuration module or the framework's "
                + "security module is not on the classpath to authenticate the caller: add them, or resolve the "
                + "tenant from a header");
        }
    }

    /**
     * Matches when either class the claim binding needs is absent; a plain
     * {@code @ConditionalOnMissingClass} with both would match only when both
     * are.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class ClaimSecurityAbsent extends AnyNestedCondition {

        ClaimSecurityAbsent() {

            super(ConfigurationPhase.REGISTER_BEAN);
        }

        /** Spring Security's reactive configuration module is absent. */
        @ConditionalOnMissingClass("org.springframework.security.config.web.server.ServerHttpSecurity")
        static final class ServerHttpSecurityAbsent {

            // Condition marker
        }

        /** The framework's security module is absent. */
        @ConditionalOnMissingClass("dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals")
        static final class AuthenticationPrincipalsAbsent {

            // Condition marker
        }
    }
}
