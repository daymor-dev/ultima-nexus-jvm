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
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableReactiveWebApplicationContext;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.web.server.WebFilter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SpringSecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.ReactiveClaimTenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantThreadLocalAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving that on a reactive application under {@code resolver = CLAIM} the tenant is bound
 * inside Spring Security's own web filter chain, after the bearer token authenticated the caller, and that the
 * application refuses to start when no chain carries the binding.
 *
 * @author Malcolm Rozé
 */
class ReactiveClaimTenantSecurityChainTest {

    /** Property enabling the tenancy auto-config. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** Property selecting the claim resolver. */
    private static final String CLAIM_RESOLVER = "ultima-nexus.tenancy.resolver=CLAIM";

    /** The longest a reactive chain run may take. */
    private static final Duration BLOCK_TIMEOUT = Duration.ofSeconds(5);

    /** Reactive runner with a token-authenticating chain the application declares itself. */
    private final ReactiveWebApplicationContextRunner runner
        = new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(ReactiveResourceServerConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER);

    @Test
    void shouldBindTokenTenantInsideReactiveSecurityChainWhenBearerTokenAuthenticates() {

        runner.run(context -> {

            final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.empty());

            final MockServerWebExchange exchange = callReactive(context, BearerTokens.ACME_TOKEN, seen);

            assertThat(exchange.getResponse().getStatusCode()).isNull();
            assertThat(seen.get()).contains(BearerTokens.ACME);
        });
    }

    @Test
    void shouldRefuseTokenNamingNoTenantInsideReactiveSecurityChain() {

        runner.run(context -> {

            final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.empty());

            final MockServerWebExchange exchange = callReactive(context, BearerTokens.UNSCOPED_TOKEN, seen);

            assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(seen.get()).isEmpty();
        });
    }

    // A WebFilter bean runs in the application's own filter order, outside the security chain's.
    @Test
    void shouldNotRegisterReactiveClaimFilterAsApplicationWebFilterWhenClaimConfigured() {

        runner.run(context -> assertThat(context.getBeansOfType(WebFilter.class).values())
            .noneMatch(ReactiveClaimTenantFilter.class::isInstance));
    }

    @Test
    void shouldRefuseToStartReactivelyWhenNoSecurityWebFilterChainAuthenticatesTheCaller() {

        new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withUserConfiguration(CollaboratorConfig.class)
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(context -> assertThat(startupFailure(context))
                .hasMessageContaining("no Spring Security web filter chain"));
    }

    @Test
    void shouldRefuseToStartReactivelyWhenSpringSecurityConfigurationIsAbsent() {

        new ReactiveWebApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withClassLoader(new FilteredClassLoader(ServerHttpSecurity.class))
            .withPropertyValues(ENABLED, CLAIM_RESOLVER)
            .run(context -> assertThat(startupFailure(context)).hasMessageContaining("Spring Security"));
    }

    // A refusal raised once every bean exists is not wrapped in a bean-creation failure; one raised while a bean
    // is created is.
    private static Throwable startupFailure(final AssertableReactiveWebApplicationContext context) {

        assertThat(context).hasFailed();
        return NestedExceptionUtils.getMostSpecificCause(context.getStartupFailure());
    }

    private static MockServerWebExchange callReactive(
        final AssertableReactiveWebApplicationContext context, final String token,
        final AtomicReference<Optional<Object>> seen) {

        final MockServerWebExchange exchange = MockServerWebExchange
            .from(MockServerHttpRequest.get("/api/shipments").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));

        context.getBean(WebFilterChainProxy.class).filter(exchange, ignored -> Mono.deferContextual(reactorContext -> {

            seen.set(reactorContext.getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY));
            return Mono.<Void>empty();
        })).block(BLOCK_TIMEOUT);
        return exchange;
    }

    // The gRPC tenant binding the tenancy configuration also wires reads the logging context and the caller.
    @Configuration(proxyBeanMethods = false)
    static class CollaboratorConfig {

        @Bean
        LoggingContext loggingContext() {

            return new NoOpLoggingContext();
        }

        @Bean
        SecurityContextAccessor securityContextAccessor() {

            return new SpringSecurityContextAccessor();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebFluxSecurity
    static class ReactiveResourceServerConfig extends CollaboratorConfig {

        @Bean
        ReactiveJwtDecoder reactiveJwtDecoder() {

            return token -> Mono.fromCallable(() -> BearerTokens.decode(token));
        }

        @Bean
        SecurityWebFilterChain applicationChain(final ServerHttpSecurity http) {

            return http.oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .authorizeExchange(exchanges -> exchanges.anyExchange().authenticated())
                .build();
        }
    }
}
