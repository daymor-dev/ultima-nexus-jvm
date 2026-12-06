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
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UnenforcedSecurityGuard}.
 *
 * <p>
 * Both checks guard a failure that is silent at runtime, so each test
 * asserts the context refuses to start rather than asserting on a bean.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UnenforcedSecurityGuardTest {

    /** The part of the failure message naming the missing enforcement. */
    private static final String NO_CHAIN_MESSAGE = "no security filter chain is present";

    /** Property literal switching the framework's chain off. */
    private static final String CHAIN_DISABLED = "ultima-nexus.security.filter-chain.enabled=false";

    /** The servlet bearer-token filter, absent from a WebFlux application. */
    private static final String SERVLET_BEARER_FILTER
        = "org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter";

    /** The reactive bearer-token converter, absent from a servlet application. */
    private static final String REACTIVE_BEARER_CONVERTER
        = "org.springframework.security.oauth2.server.resource.web.server.authentication"
            + ".ServerBearerTokenAuthenticationConverter";

    /** The servlet security builder the guard used to be conditioned on. */
    private static final String SERVLET_HTTP_SECURITY
        = "org.springframework.security.config.annotation.web.builders.HttpSecurity";

    /** The servlet chain type the guard used to inject, absent from a WebFlux-only deployment. */
    private static final String SERVLET_CHAIN = "org.springframework.security.web.SecurityFilterChain";

    /** The roles the stub contribution requires for every verb. */
    private static final List<String> ADMIN_ROLES = List.of("ADMIN");

    /** A reactive application, where the servlet chain type never appears. */
    private final ReactiveWebApplicationContextRunner reactiveRunner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(UnenforcedSecurityGuard.class));

    /** The context runner with the guard plus a web-security bootstrap. */
    private final WebApplicationContextRunner runner
        = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(UnenforcedSecurityGuard.class))
            .withUserConfiguration(WebSecurityBootstrap.class);

    // The guard's whole purpose is to refuse an application whose rules nothing enforces, and a
    // reactive application is just as capable of switching the chain off. Every other test here runs
    // in a servlet context, so without this one the guard could stop loading on WebFlux — the silent
    // failure it exists to prevent, in the guard itself — and nothing would notice.
    @Test
    void shouldFailOnTheReactiveStackWhenNoChainEnforcesTheRules() {

        reactiveRunner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(ContributingEntityConfig.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining(NO_CHAIN_MESSAGE));
    }

    @Test
    void shouldStartOnTheReactiveStackWhenItsOwnChainEnforcesTheRules() {

        reactiveRunner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(ContributingEntityConfig.class, ReactiveChainConfig.class)
            .run(context -> assertThat(context).hasNotFailed());
    }

    // The reactive test above still ran with the servlet types on the classpath, so it could not see
    // that the guard was gated on one of them: a WebFlux-only deployment dropped the guard entirely
    // and started wide open, silently. Filtering both servlet types away is what reproduces that
    // classpath, and the guard must still refuse.
    @Test
    void shouldFailWhenTheClasspathCarriesNoServletTypeAtAll() {

        reactiveRunner.withPropertyValues(CHAIN_DISABLED)
            .withClassLoader(new FilteredClassLoader(SERVLET_HTTP_SECURITY, SERVLET_CHAIN))
            .withUserConfiguration(ContributingEntityConfig.class)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .rootCause()
                .hasMessageContaining(NO_CHAIN_MESSAGE));
    }

    // The other half of the same question: with the servlet types gone, the reactive chain must
    // still be recognised as enforcement. A guard that refused here would be unusable on WebFlux
    // rather than merely absent, which is the failure in the opposite direction.
    @Test
    void shouldStartWithoutServletTypesWhenItsOwnChainEnforcesTheRules() {

        reactiveRunner.withPropertyValues(CHAIN_DISABLED)
            .withClassLoader(new FilteredClassLoader(SERVLET_HTTP_SECURITY, SERVLET_CHAIN))
            .withUserConfiguration(ContributingEntityConfig.class, ReactiveChainConfig.class)
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenNoEntityDeclaresAuthorisationRules() {

        runner.withPropertyValues(CHAIN_DISABLED).run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldFailWhenRulesAreDeclaredButNoChainEnforcesThem() {

        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(ContributingEntityConfig.class)
            .run(context -> assertThat(context).getFailure().rootCause().hasMessageContaining(NO_CHAIN_MESSAGE));
    }

    @Test
    void shouldFailWhenJwtDecoderIsPresentButBearerFilterIsNotOnTheClasspath() {

        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(JwtDecoderConfig.class)
            .withClassLoader(new FilteredClassLoader(SERVLET_BEARER_FILTER, REACTIVE_BEARER_CONVERTER))
            .run(context -> assertThat(context).getFailure()
                .rootCause()
                .hasMessageContaining("spring-security-oauth2-resource-server"));
    }

    @Test
    void shouldStartWhenOnlyTheReactiveBearerConverterIsOnTheClasspath() {

        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(JwtDecoderConfig.class)
            .withClassLoader(new FilteredClassLoader(SERVLET_BEARER_FILTER))
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenTheReactiveConverterBeanIsWiredButNeitherBearerTypeResolvesByName() {

        // Arrange -- a native image drops a class nothing references, so both bearer types are
        // unresolvable by name even though the module is present and serving requests. Filtering
        // both reproduces that, and the framework's own reactive resource-server bean is what
        // still answers the question.
        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(JwtDecoderConfig.class, ReactiveJwtConverterBeanConfig.class)
            .withClassLoader(new FilteredClassLoader(SERVLET_BEARER_FILTER, REACTIVE_BEARER_CONVERTER))

            // Act + Assert
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenJwtDecoderIsPresentAndBearerFilterIsOnTheClasspath() {

        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(JwtDecoderConfig.class)
            .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenRulesAreEnforcedByReactiveChain() {

        runner.withPropertyValues(CHAIN_DISABLED)
            .withUserConfiguration(ContributingEntityConfig.class, ReactiveChainConfig.class)
            .run(context -> assertThat(context).hasNotFailed());
    }

    /**
     * Registers the bean the framework's reactive resource-server
     * configuration contributes, under the name the guard looks for.
     *
     * <p>
     * A plain {@code Object} stands in for the real converter: the guard asks
     * only whether a bean of that name exists, and naming the real type here
     * would need the very module the surrounding test filters away.
     * </p>
     */
    @Configuration
    static class ReactiveJwtConverterBeanConfig {

        @Bean(name = "ultimaNexusReactiveJwtAuthenticationConverter")
        Object reactiveJwtAuthenticationConverter() {

            return new Object();
        }
    }

    /**
     * Supplies a reactive {@code SecurityWebFilterChain}, standing in for a
     * WebFlux application: it enforces the rules, and never registers the
     * servlet {@code SecurityFilterChain} the guard counts.
     */
    @Configuration
    static class ReactiveChainConfig {

        @Bean
        SecurityWebFilterChain reactiveChain() {

            return new SecurityWebFilterChain() {

                @Override
                public Mono<Boolean> matches(final ServerWebExchange exchange) {

                    return Mono.just(true);
                }

                @Override
                public Flux<WebFilter> getWebFilters() {

                    return Flux.empty();
                }
            };
        }
    }

    /**
     * Bootstrap enabling Spring Security so the guard runs in a context
     * shaped like a real application's.
     */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }

    /**
     * Supplies one {@link EntitySecurityContribution}, standing in for an
     * entity that declares a role matrix.
     */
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

    /**
     * Supplies a {@link JwtDecoder}, standing in for an application that
     * has declared it authenticates bearer tokens.
     */
    @Configuration
    static class JwtDecoderConfig {

        @Bean
        JwtDecoder jwtDecoder() {

            return token -> Jwt.withTokenValue(token).header("alg", "HS256").claim("sub", "user").build();
        }
    }
}
