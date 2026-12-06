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

import java.util.Optional;
import java.util.Set;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.repository.core.support.RepositoryFactoryBeanSupport;

import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventTenantProvider;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.HeaderTenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.RepositoryBootstrapTenantScope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantContextIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantTaskDecorator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ThreadLocalTenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.ReactiveTenantFilter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context test proving the tenancy auto-config backs off by
 * default, wires the full runtime when enabled, selects the resolver by
 * property, exposes the cache accessor, registers the Hibernate
 * resolver, and backs off on user beans.
 *
 * @author Malcolm Rozé
 */
class TenancyAutoConfigTest {

    /** Property enabling the tenancy auto-config. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** Bean name of the servlet tenant-filter registration, absent on the reactive stack. */
    private static final String SERVLET_FILTER_BEAN = "ultimaNexusTenantFilterRegistration";

    /** The order the header tenant filter keeps, ahead of CORS and security. */
    private static final int HEADER_FILTER_ORDER = -110;

    /** Boot-context runner pre-loaded with the tenancy auto-config and its collaborators. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(CollaboratorConfig.class);

    /** Reactive-stack runner, for the peer binding a WebFlux application gets instead. */
    private final ReactiveWebApplicationContextRunner reactiveRunner
        = new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(CollaboratorConfig.class);

    @Test
    void shouldBackOffWhenDisabled() {

        runner.run(context -> assertThat(context).doesNotHaveBean(TenantContext.class)
            .doesNotHaveBean(TenantIdentifierResolver.class));
    }

    @Test
    void shouldWireFullRuntimeWhenEnabled() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(TenantContext.class)
                .hasSingleBean(TenantIdentifierResolver.class)
                .hasSingleBean(TenantContextAccessor.class)
                .hasBean(SERVLET_FILTER_BEAN));
    }

    @Test
    void shouldWireEventTenantPropagationBeansWhenEventContractPresent() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(TenantTaskDecorator.class)
                .hasSingleBean(EventTenantProvider.class)
                .hasSingleBean(InboundTenantBinder.class));
    }

    @Test
    void shouldUseHeaderResolverByDefault() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context.getBean(TenantIdentifierResolver.class))
                .isInstanceOf(HeaderTenantIdentifierResolver.class));
    }

    @Test
    void shouldKeepHeaderFilterAheadOfSecurityWhenHeaderConfigured() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context.getBean(SERVLET_FILTER_BEAN, FilterRegistrationBean.class).getOrder())
                .isEqualTo(HEADER_FILTER_ORDER));
    }

    @Test
    void shouldRegisterHibernateResolverWhenHibernatePresent() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(TenantContextIdentifierResolver.class));
    }

    @Test
    void shouldRefuseSessionWithNoTenantWhenHibernatePresent() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThatThrownBy(hibernateResolver(context)::resolveCurrentTenantIdentifier)
                .isInstanceOf(TenantRequiredException.class));
    }

    @Test
    void shouldOpenSessionUnderSystemTenantInsideSystemWork() {

        runner.withPropertyValues(ENABLED).run(context -> {

            final CurrentTenantIdentifierResolver<?> resolver = hibernateResolver(context);

            try (SystemWorkScope.Scope _ = context.getBean(SystemWorkScope.class).enter()) {

                assertThat(resolver.resolveCurrentTenantIdentifier())
                    .isEqualTo(TenantContextIdentifierResolver.SYSTEM_TENANT);
            }
            assertThatThrownBy(resolver::resolveCurrentTenantIdentifier).isInstanceOf(TenantRequiredException.class);
        });
    }

    @Test
    void shouldOpenRepositoryBootstrapScopeWhenSpringDataPresent() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(RepositoryBootstrapTenantScope.class));
    }

    @Test
    void shouldStillRefuseSessionWithNoTenantWithoutSpringData() {

        runner.withPropertyValues(ENABLED)
            .withClassLoader(new FilteredClassLoader(RepositoryFactoryBeanSupport.class))
            .run(context -> {

                assertThat(context).doesNotHaveBean(RepositoryBootstrapTenantScope.class);
                assertThatThrownBy(hibernateResolver(context)::resolveCurrentTenantIdentifier)
                    .isInstanceOf(TenantRequiredException.class);
            });
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnTenantContext() {

        runner.withPropertyValues(ENABLED)
            .withUserConfiguration(CustomTenantContextConfig.class)
            .run(context -> assertThat(context).hasSingleBean(TenantContext.class).hasBean("customTenantContext"));
    }

    @Test
    void shouldBindTheTenantReactivelyWhenTheStackIsReactive() {

        // A WebFlux request owns no thread, so the servlet filter cannot confine a tenant to one —
        // without the reactive peer a multi-tenant reactive application resolves no tenant at all.
        reactiveRunner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(ReactiveTenantFilter.class)
                .doesNotHaveBean(SERVLET_FILTER_BEAN));
    }

    @Test
    void shouldNotBindReactivelyWhenTheStackIsServlet() {

        // The two bindings are mutually exclusive: a servlet application confines the tenant to its
        // request thread, and registering both would bind it twice.
        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveTenantFilter.class));
    }

    // Hibernate reaches the resolver through its SPI, so the tests do too.
    private static CurrentTenantIdentifierResolver<?> hibernateResolver(final ApplicationContext context) {

        return context.getBean(CurrentTenantIdentifierResolver.class);
    }

    @Configuration
    static class CollaboratorConfig {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }

        @Bean
        SecurityContextAccessor securityContextAccessor() {

            return new EmptySecurityContextAccessor();
        }
    }

    @Configuration
    static class CustomTenantContextConfig {

        @Bean
        TenantContext customTenantContext() {

            return new ThreadLocalTenantContext();
        }
    }

    private static final class EmptySecurityContextAccessor implements SecurityContextAccessor {

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.empty();
        }

        @Override
        public boolean hasRole(final String role) {

            return false;
        }

        @Override
        public Set<String> currentRoles() {

            return Set.of();
        }
    }
}
