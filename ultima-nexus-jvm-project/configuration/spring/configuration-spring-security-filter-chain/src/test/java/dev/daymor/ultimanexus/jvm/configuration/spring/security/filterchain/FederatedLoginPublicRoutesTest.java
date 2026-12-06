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

import java.io.IOException;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the federated sign-in routes are public where they are actually
 * served — at the application root — when the API is mounted under a prefix.
 *
 * <p>
 * Driven through each stack's real filter chain rather than by inspecting its
 * matchers: a route opened at {@code /api/oauth2/**} builds a perfectly valid
 * chain and still leaves {@code /oauth2/authorization/google} closed, which
 * only a request reveals.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedLoginPublicRoutesTest {

    /** The API prefix the tests mount the API under. */
    private static final String API_PREFIX = "ultima-nexus.web.api-prefix=/api";

    /** Property key that opts in to the servlet chain. */
    private static final String ENABLED = "ultima-nexus.security.filter-chain.enabled=true";

    /** The provider segment both flow routes end in. */
    private static final String PROVIDER_SEGMENT = "/google";

    /** Where a sign-in with the provider begins. */
    private static final String AUTHORIZATION_PATH = FederatedLoginPaths.AUTHORIZATION_BASE + PROVIDER_SEGMENT;

    /** Where the provider sends the person back. */
    private static final String CALLBACK_PATH = FederatedLoginPaths.REDIRECT_BASE + PROVIDER_SEGMENT;

    /** A route below the API prefix no rule opens. */
    private static final String PROTECTED_PATH = "/api/anything";

    /** The servlet chain with the federated routes contributed. */
    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class, FederatedRoutesConfig.class)
        .withPropertyValues(ENABLED, API_PREFIX);

    /** The reactive chain with the federated routes contributed. */
    private final ReactiveWebApplicationContextRunner reactive = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class))
        .withUserConfiguration(FederatedRoutesConfig.class)
        .withPropertyValues(API_PREFIX);

    /** Both flow routes pass the servlet chain unauthenticated. */
    @Test
    void shouldOpenFlowRoutesAtApplicationRootWhenServletApiHasPrefix() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(List.of(servletStatus(chain, AUTHORIZATION_PATH), servletStatus(chain, CALLBACK_PATH)))
                .containsOnly(HttpServletResponse.SC_OK);
        });
    }

    /** Opening the flow routes leaves the API closed on the servlet chain. */
    @Test
    void shouldKeepApiClosedWhenServletFlowRoutesAreOpened() {

        servlet.run(context -> {

            final SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);

            assertThat(servletStatus(chain, PROTECTED_PATH)).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        });
    }

    /** Both flow routes pass the reactive chain unauthenticated. */
    @Test
    void shouldOpenFlowRoutesAtApplicationRootWhenReactiveApiHasPrefix() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(List.of(reactiveStatus(chain, AUTHORIZATION_PATH), reactiveStatus(chain, CALLBACK_PATH)))
                .containsOnly(HttpStatus.OK);
        });
    }

    /** Opening the flow routes leaves the API closed on the reactive chain. */
    @Test
    void shouldKeepApiClosedWhenReactiveFlowRoutesAreOpened() {

        reactive.run(context -> {

            final SecurityWebFilterChain chain = context.getBean(SecurityWebFilterChain.class);

            assertThat(reactiveStatus(chain, PROTECTED_PATH)).isEqualTo(HttpStatus.UNAUTHORIZED);
        });
    }

    /**
     * Sends an unauthenticated request through the servlet chain.
     *
     * @param  chain            The built chain.
     * @param  path             The requested path.
     * @return                  The status answered; {@code 200} when the
     *                          request passed through to the application.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static int servletStatus(final SecurityFilterChain chain, final String path)
        throws IOException, ServletException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(new MockHttpServletRequest("GET", path), response, new MockFilterChain());

        return response.getStatus();
    }

    /**
     * Sends an unauthenticated request through the reactive chain.
     *
     * @param  chain The built chain.
     * @param  path  The requested path.
     * @return       The status answered; {@code 200} when the request passed
     *               through to the application.
     */
    @Nullable
    private static HttpStatusCode reactiveStatus(final SecurityWebFilterChain chain, final String path) {

        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        new WebFilterChainProxy(chain)
            .filter(exchange, passed -> Mono.fromRunnable(() -> passed.getResponse().setStatusCode(HttpStatus.OK)))
            .block();

        return exchange.getResponse().getStatusCode();
    }

    /** Minimal web-security bootstrap so an {@code HttpSecurity} builder exists. */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }

    /** Contributes the federated routes exactly as the federated-login configurations do. */
    @Configuration
    static class FederatedRoutesConfig {

        @Bean
        PublicEndpointContribution federatedLoginIsPublic() {

            return FederatedLoginPaths.publicEndpoints();
        }
    }
}
