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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.server.SecurityWebFilterChain;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSecurityFilterChainAutoConfig}.
 *
 * <p>
 * The stack-scoping assertions matter as much as the wiring ones: the two
 * chains must never both apply, and each must apply on its own stack.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSecurityFilterChainAutoConfigTest {

    /** Bean name registered by the reactive auto-config. */
    private static final String REACTIVE_CHAIN_BEAN = "ultimaNexusReactiveSecurityFilterChain";

    /** Property literal switching the chain to permit-all mode. */
    private static final String PERMIT_ALL = "ultima-nexus.security.filter-chain.mode=permit-all";

    /** The roles the stub contribution requires for every verb. */
    private static final List<String> ADMIN_ROLES = List.of("ADMIN");

    /** The reactive context runner over the auto-config under test. */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class));

    @Test
    void shouldRegisterReactiveChainWhenRunningOnTheReactiveStack() {

        runner.run(context -> assertThat(context).hasNotFailed().hasBean(REACTIVE_CHAIN_BEAN));
    }

    @Test
    void shouldInstallEntityRulesWhenEntitiesDeclareThem() {

        runner.withUserConfiguration(ContributingEntityConfig.class)
            .run(context -> assertThat(context).hasNotFailed().hasSingleBean(SecurityWebFilterChain.class));
    }

    @Test
    void shouldBuildChainWhenPublicEndpointIsContributed() {

        runner.withUserConfiguration(PublicEndpointConfig.class)
            .run(context -> assertThat(context).hasNotFailed().hasBean(REACTIVE_CHAIN_BEAN));
    }

    @Test
    void shouldBackOffWhenRunningOnTheServletStack() {

        new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class))
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(REACTIVE_CHAIN_BEAN));
    }

    @Test
    void shouldBuildChainInPermitAllMode() {

        runner.withUserConfiguration(ContributingEntityConfig.class)
            .withPropertyValues(PERMIT_ALL)
            .run(context -> assertThat(context).hasNotFailed().hasBean(REACTIVE_CHAIN_BEAN));
    }

    @Test
    void shouldRefuseToStartInPermitAllModeWhenProductionProfileIsActive() {

        runner.withPropertyValues(PERMIT_ALL, "spring.profiles.active=production")
            .run(
                context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("permit-all"));
    }

    @Test
    void shouldBackOffWhenDisabledByProperty() {

        runner.withPropertyValues("ultima-nexus.security.filter-chain.enabled=false")
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(REACTIVE_CHAIN_BEAN));
    }

    /** Supplies one entity contribution carrying a role matrix. */
    @Configuration
    static class ContributingEntityConfig {

        @Bean
        EntitySecurityContribution contribution() {

            final SecurityContributionRules rules
                = new SecurityContributionRules(ADMIN_ROLES, ADMIN_ROLES, ADMIN_ROLES, true);

            return new EntitySecurityContribution() {

                @Override
                public String entityName() {

                    return "track";
                }

                @Override
                public String basePath() {

                    return "/track";
                }

                @Override
                public SecurityContributionRules rules() {

                    return rules;
                }
            };
        }
    }

    /** Supplies one public-route contribution. */
    @Configuration
    static class PublicEndpointConfig {

        @Bean
        PublicEndpointContribution signInIsPublic() {

            return () -> List.of("/auth/sign-in");
        }
    }
}
