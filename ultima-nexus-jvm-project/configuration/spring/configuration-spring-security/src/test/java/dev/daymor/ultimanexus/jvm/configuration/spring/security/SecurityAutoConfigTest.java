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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringInboundPrincipalBinder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the SPI beans are registered by
 * default, can be overridden by user beans, and stay on whatever the
 * HTTP-level switches say.
 *
 * @author Malcolm Rozé
 */
class SecurityAutoConfigTest {

    /** Bean name used for the user-provided accessor in the back-off test. */
    private static final String CUSTOM_ACCESSOR_BEAN = "customAccessor";

    /** Bean name used for the user-provided authorizer in the back-off test. */
    private static final String CUSTOM_AUTHORIZER_BEAN = "customAuthorizer";

    /** Bean name the auto-config registers for the default accessor. */
    private static final String AUTO_CONFIG_ACCESSOR_BEAN = "ultimaNexusSecurityContextAccessor";

    /** Bean name the auto-config registers for the default authorizer. */
    private static final String AUTO_CONFIG_AUTHORIZER_BEAN = "ultimaNexusFieldAuthorizer";

    /** Boot-context runner pre-loaded with the security auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(SecurityAutoConfig.class));

    @Test
    void shouldRegisterAccessorAndAuthorizerWhenAutoConfigEnabled() {

        runner.run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
            .hasSingleBean(FieldAuthorizer.class)
            .hasSingleBean(SecurityExceptionHandler.class)
            .hasBean(AUTO_CONFIG_ACCESSOR_BEAN)
            .hasBean(AUTO_CONFIG_AUTHORIZER_BEAN));
    }

    @Test
    void shouldRegisterInboundPrincipalBinderForServletAndNonWebApplications() {

        runner.run(context -> assertThat(context).hasSingleBean(InboundPrincipalBinder.class));
    }

    @Test
    void shouldBackOffFromInboundPrincipalBinderWhenApplicationDeclaresOwn() {

        runner.withBean(InboundPrincipalBinder.class, InboundPrincipalBinder::noop)
            .run(context -> assertThat(context).hasSingleBean(InboundPrincipalBinder.class)
                .doesNotHaveBean(SpringInboundPrincipalBinder.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnAccessor() {

        runner.withUserConfiguration(CustomAccessorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
                .hasBean(CUSTOM_ACCESSOR_BEAN)
                .doesNotHaveBean(AUTO_CONFIG_ACCESSOR_BEAN));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnAuthorizer() {

        runner.withUserConfiguration(CustomAuthorizerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FieldAuthorizer.class)
                .hasBean(CUSTOM_AUTHORIZER_BEAN)
                .doesNotHaveBean(AUTO_CONFIG_AUTHORIZER_BEAN));
    }

    @Test
    void shouldKeepEveryDataLayerBeanWhateverTheHttpSwitchesSay() {

        runner.withPropertyValues("ultima-nexus.security.enabled=false",
            "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.security.filter-chain.mode=permit-all",
            "ultima-nexus.security.method-security.enabled=false")
            .run(context -> assertThat(context).hasSingleBean(SecurityContextAccessor.class)
                .hasSingleBean(FieldAuthorizer.class)
                .hasSingleBean(OwnershipRegistry.class)
                .hasSingleBean(OwnedDataErasure.class)
                .hasSingleBean(OwnershipResolver.class)
                .hasSingleBean(RestrictedFieldRegistry.class));
    }

    @Test
    void shouldRegisterTheOwnershipAndRestrictionBeansByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(OwnershipRegistry.class)
            .hasSingleBean(OwnedDataErasure.class)
            .hasSingleBean(OwnershipResolver.class)
            .hasSingleBean(RestrictedFieldRegistry.class));
    }

    /**
     * User configuration providing a custom
     * {@link SecurityContextAccessor} to exercise the back-off
     * guard.
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomAccessorConfig {

        /**
         * Returns a stub accessor that always reports no principal.
         *
         * @return the user-provided accessor
         */
        @Bean(CUSTOM_ACCESSOR_BEAN)
        SecurityContextAccessor customAccessor() {

            return new SecurityContextAccessor() {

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
            };
        }
    }

    /**
     * User configuration providing a custom {@link FieldAuthorizer}
     * to exercise the back-off guard. Includes a passthrough
     * accessor so the authorizer bean's constructor argument
     * resolves.
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomAuthorizerConfig {

        /**
         * Returns a stub authorizer that denies everything.
         *
         * @return the user-provided authorizer
         */
        @Bean(CUSTOM_AUTHORIZER_BEAN)
        FieldAuthorizer<Object> customAuthorizer() {

            return new FieldAuthorizer<>() {

                @Override
                public boolean canRead(final Object model, final String fieldName, final Set<String> roles) {

                    return false;
                }

                @Override
                public boolean canWrite(final Object model, final String fieldName, final Set<String> roles) {

                    return false;
                }
            };
        }
    }
}
