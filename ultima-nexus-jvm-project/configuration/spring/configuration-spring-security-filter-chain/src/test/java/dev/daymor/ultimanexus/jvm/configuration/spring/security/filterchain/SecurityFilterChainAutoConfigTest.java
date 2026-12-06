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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.CsrfPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.FrameOptionsPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityFilterChainAutoConfig} verifying
 * opt-in activation, property binding, conditional CSRF /
 * HSTS / CSP wiring branches, and back-off when a user
 * supplies a {@link SecurityFilterChain}. Each branch test runs the
 * Spring application context with a different property combination
 * so the framework's
 * {@code SecurityFilterChainAutoConfig#configureHeaders(...)} switch
 * exercises every conditional code path; successful bean
 * construction proves the conditional executed without exception.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityFilterChainAutoConfigTest {

    /** Property key that opts in to the auto-config. */
    private static final String ENABLED = "ultima-nexus.security.filter-chain.enabled=true";

    /** Property literal switching the chain to permit-all mode. */
    private static final String PERMIT_ALL = "ultima-nexus.security.filter-chain.mode=permit-all";

    /** Bean name registered by the auto-config. */
    private static final String FILTER_CHAIN_BEAN = "ultimaNexusSecurityFilterChain";

    /** Property literal switching the CSRF policy to {@code ENABLED}. */
    private static final String CSRF_ENABLED = "ultima-nexus.security.filter-chain.csrf=ENABLED";

    /** Property literal switching the {@code X-Frame-Options} policy to {@code SAMEORIGIN}. */
    private static final String FRAME_OPTIONS_SAMEORIGIN
        = "ultima-nexus.security.filter-chain.frame-options=SAMEORIGIN";

    /** The context runner with framework auto-config + a web-security bootstrap. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class);

    @Test
    void shouldRegisterFilterChainWhenEnabledPropertyAbsent() {

        runner.run(context -> assertThat(context).hasSingleBean(SecurityFilterChainAutoConfig.class));
    }

    @Test
    void shouldBackOffWhenEnabledPropertyFalse() {

        runner.withPropertyValues("ultima-nexus.security.filter-chain.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(SecurityFilterChainAutoConfig.class));
    }

    @Test
    void shouldEnforceByDefault() {

        runner.run(context -> assertThat(context.getBean(ChainModeProperties.class).mode())
            .isEqualTo(ChainModeProperties.ChainMode.ENFORCE));
    }

    @Test
    void shouldBuildTheChainInPermitAllMode() {

        runner.withPropertyValues(PERMIT_ALL)
            .withUserConfiguration(PublicEndpointConfig.class)
            .run(context -> assertThat(context).hasNotFailed()
                .hasBean(FILTER_CHAIN_BEAN)
                .getBean(ChainModeProperties.class)
                .extracting(ChainModeProperties::mode)
                .isEqualTo(ChainModeProperties.ChainMode.PERMIT_ALL));
    }

    @Test
    void shouldRefuseToStartInPermitAllModeWhenProductionProfileIsActive() {

        runner.withPropertyValues(PERMIT_ALL, "spring.profiles.active=prod")
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining("permit-all")
                .hasMessageContaining("production"));
    }

    @Test
    void shouldAcceptPermitAllWhenProfileIsNotProduction() {

        runner.withPropertyValues(PERMIT_ALL, "spring.profiles.active=test")
            .run(context -> assertThat(context).hasNotFailed().hasBean(FILTER_CHAIN_BEAN));
    }

    @Test
    void shouldRegisterFilterChainBeanWhenEnabled() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(SecurityFilterChainAutoConfig.class)
                .hasBean(FILTER_CHAIN_BEAN));
    }

    @Test
    void shouldBindCustomProperties() {

        runner
            .withPropertyValues(ENABLED, CSRF_ENABLED, FRAME_OPTIONS_SAMEORIGIN,
                "ultima-nexus.security.filter-chain.content-security-policy=default-src 'none'",
                "ultima-nexus.security.filter-chain.hsts.max-age-seconds=63072000",
                "ultima-nexus.security.filter-chain.hsts.preload=true")
            .run(context -> {

                final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
                assertThat(properties.csrf()).isEqualTo(CsrfPolicy.ENABLED);
                assertThat(properties.frameOptions()).isEqualTo(FrameOptionsPolicy.SAMEORIGIN);
                assertThat(properties.contentSecurityPolicy()).isEqualTo("default-src 'none'");
                final long twoYears = 63_072_000L;
                assertThat(properties.hsts()).isNotNull();
                assertThat(properties.hsts().maxAgeSeconds()).isEqualTo(twoYears);
                assertThat(properties.hsts().preload()).isTrue();
            });
    }

    @Test
    void shouldApplyDefaultPropertiesWhenOnlyEnabled() {

        runner.withPropertyValues(ENABLED).run(context -> {

            final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
            assertThat(properties.csrf()).isEqualTo(CsrfPolicy.AUTO);
            assertThat(properties.frameOptions()).isEqualTo(FrameOptionsPolicy.DENY);
            assertThat(properties.contentSecurityPolicy()).isEqualTo(SecurityFilterChainProperties.DEFAULT_CSP);
            assertThat(properties.hsts()).isNotNull();
            assertThat(properties.hsts().enabled()).isTrue();
            assertThat(properties.hsts().includeSubdomains()).isTrue();
            assertThat(properties.hsts().preload()).isFalse();
        });
    }

    @Test
    void shouldBackOffWhenUserSuppliesFilterChain() {

        runner.withPropertyValues(ENABLED)
            .withUserConfiguration(UserFilterChainConfig.class)
            .run(context -> assertThat(context).hasSingleBean(SecurityFilterChain.class)
                .doesNotHaveBean(FILTER_CHAIN_BEAN));
    }

    @Test
    void shouldBuildFilterChainWithCsrfDisabledBranchWhenCsrfPolicyDisabled() {

        runner.withPropertyValues(ENABLED, "ultima-nexus.security.filter-chain.csrf=DISABLED")
            .run(context -> assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class));
    }

    @Test
    void shouldBuildFilterChainWithCsrfEnabledBranchWhenCsrfPolicyEnabled() {

        runner.withPropertyValues(ENABLED, CSRF_ENABLED)
            .run(context -> assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class));
    }

    @Test
    void shouldBuildFilterChainWithHstsDisabledBranchWhenHstsEnabledFalse() {

        runner.withPropertyValues(ENABLED, "ultima-nexus.security.filter-chain.hsts.enabled=false").run(context -> {

            assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class);
            final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
            assertThat(properties.hsts()).isNotNull();
            assertThat(properties.hsts().enabled()).isFalse();
        });
    }

    @Test
    void shouldBuildFilterChainWithCspSkippedBranchWhenContentSecurityPolicyBlank() {

        runner.withPropertyValues(ENABLED, "ultima-nexus.security.filter-chain.content-security-policy=")
            .run(context -> {

                assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class);
                final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
                assertThat(properties.contentSecurityPolicy()).isEmpty();
            });
    }

    @Test
    void shouldBuildFilterChainWithFrameOptionsDisabledBranchWhenFrameOptionsDisabled() {

        runner.withPropertyValues(ENABLED, "ultima-nexus.security.filter-chain.frame-options=DISABLED").run(context -> {

            assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class);
            final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
            assertThat(properties.frameOptions()).isEqualTo(FrameOptionsPolicy.DISABLED);
        });
    }

    @Test
    void shouldBuildFilterChainWithFrameOptionsSameOriginBranchWhenFrameOptionsSameOrigin() {

        runner.withPropertyValues(ENABLED, FRAME_OPTIONS_SAMEORIGIN).run(context -> {

            assertThat(context).hasBean(FILTER_CHAIN_BEAN).hasSingleBean(SecurityFilterChain.class);
            final SecurityFilterChainProperties properties = context.getBean(SecurityFilterChainProperties.class);
            assertThat(properties.frameOptions()).isEqualTo(FrameOptionsPolicy.SAMEORIGIN);
        });
    }

    @Test
    void shouldBuildFilterChainWhenPublicEndpointIsContributed() {

        runner.withPropertyValues(ENABLED)
            .withUserConfiguration(PublicEndpointConfig.class)
            .run(context -> assertThat(context).hasNotFailed().hasBean(FILTER_CHAIN_BEAN));
    }

    /**
     * Supplies a {@link PublicEndpointContribution}, exercising the
     * permit-all matchers installed ahead of the catch-all.
     */
    @Configuration
    static class PublicEndpointConfig {

        @Bean
        PublicEndpointContribution signInIsPublic() {

            return () -> List.of("/auth/sign-in");
        }
    }

    /**
     * Bootstrap that enables Spring Security so the
     * {@link HttpSecurity} bean is exposed for the auto-config
     * under test. The minimum needed to exercise the bean wiring
     * without Spring Boot's servlet security auto-config.
     */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }

    /**
     * Application configuration that supplies a user-defined
     * {@link SecurityFilterChain} bean, exercising the
     * {@code @ConditionalOnMissingBean} back-off.
     */
    @Configuration
    static class UserFilterChainConfig {

        @Bean
        @SuppressWarnings({
            "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
        })
        @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
        SecurityFilterChain userSecurityFilterChain(final HttpSecurity http) throws Exception {

            return http.build();
        }
    }
}
