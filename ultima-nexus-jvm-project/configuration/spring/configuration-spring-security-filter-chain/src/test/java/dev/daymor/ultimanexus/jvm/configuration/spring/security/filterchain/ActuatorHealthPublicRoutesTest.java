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
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoints;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a probe reaches the actuator health endpoint without a credential on
 * both stacks, while every other actuator endpoint stays closed.
 *
 * <p>
 * Driven through each stack's real filter chain: the framework's chain
 * replaces Spring Boot's, so only a request shows whether health is still
 * open the way Boot's own chain leaves it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActuatorHealthPublicRoutesTest {

    /** The health endpoint's id, which is also its default path. */
    private static final String HEALTH = "health";

    /** The additional liveness path the main server answers on. */
    private static final String LIVEZ = "/livez";

    /** The health routes a probe calls. */
    private static final List<String> HEALTH_ROUTES = List.of("/actuator/health", "/actuator/health/liveness", LIVEZ);

    /** An actuator endpoint that must keep requiring a credential. */
    private static final List<String> ENV_ROUTE = List.of("/actuator/env");

    /** The switch that puts health back behind a credential. */
    private static final String HEALTH_CLOSED = "ultima-nexus.security.filter-chain.permit-health=false";

    /** The servlet chain with the actuator's endpoints mapped. */
    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ActuatorHealthAccessConfig.class, SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class)
        .withBean(PathMappedEndpoints.class, ActuatorHealthPublicRoutesTest::endpoints);

    /** The reactive chain with the actuator's endpoints mapped. */
    private final ReactiveWebApplicationContextRunner reactive = new ReactiveWebApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(ActuatorHealthAccessConfig.class, ReactiveSecurityFilterChainAutoConfig.class))
        .withBean(PathMappedEndpoints.class, ActuatorHealthPublicRoutesTest::endpoints);

    /** Health, its groups and its additional path pass the servlet chain unauthenticated. */
    @Test
    void shouldOpenHealthRoutesOnServletChain() {

        servlet.run(context -> assertThat(servletStatuses(context.getBean(SecurityFilterChain.class), HEALTH_ROUTES))
            .containsOnly(HttpServletResponse.SC_OK));
    }

    /** The other actuator endpoints stay closed on the servlet chain. */
    @Test
    void shouldKeepOtherActuatorEndpointsClosedOnServletChain() {

        servlet.run(context -> assertThat(servletStatuses(context.getBean(SecurityFilterChain.class), ENV_ROUTE))
            .containsOnly(HttpServletResponse.SC_UNAUTHORIZED));
    }

    /** Switched off, health needs a credential on the servlet chain too. */
    @Test
    void shouldCloseHealthOnServletChainWhenPermitHealthIsOff() {

        servlet.withPropertyValues(HEALTH_CLOSED)
            .run(context -> assertThat(servletStatuses(context.getBean(SecurityFilterChain.class), HEALTH_ROUTES))
                .containsOnly(HttpServletResponse.SC_UNAUTHORIZED));
    }

    /** Health, its groups and its additional path pass the reactive chain unauthenticated. */
    @Test
    void shouldOpenHealthRoutesOnReactiveChain() {

        reactive
            .run(context -> assertThat(reactiveStatuses(context.getBean(SecurityWebFilterChain.class), HEALTH_ROUTES))
                .containsOnly(HttpStatus.OK));
    }

    /** The other actuator endpoints stay closed on the reactive chain. */
    @Test
    void shouldKeepOtherActuatorEndpointsClosedOnReactiveChain() {

        reactive.run(context -> assertThat(reactiveStatuses(context.getBean(SecurityWebFilterChain.class), ENV_ROUTE))
            .containsOnly(HttpStatus.UNAUTHORIZED));
    }

    /** Switched off, health needs a credential on the reactive chain too. */
    @Test
    void shouldCloseHealthOnReactiveChainWhenPermitHealthIsOff() {

        reactive.withPropertyValues(HEALTH_CLOSED)
            .run(context -> assertThat(reactiveStatuses(context.getBean(SecurityWebFilterChain.class), HEALTH_ROUTES))
                .containsOnly(HttpStatus.UNAUTHORIZED));
    }

    private static PathMappedEndpoints endpoints() {

        return MappedEndpoint.mapping(new MappedEndpoint(HEALTH, HEALTH, List.of(LIVEZ)));
    }

    /**
     * Sends an unauthenticated request per path through the servlet chain.
     *
     * @param  chain            The built chain.
     * @param  paths            The requested paths.
     * @return                  The status answered for each path; {@code 200}
     *                          when the request passed through.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static List<Integer> servletStatuses(final SecurityFilterChain chain, final List<String> paths)
        throws IOException, ServletException {

        final FilterChainProxy proxy = new FilterChainProxy(chain);
        final List<Integer> statuses = new ArrayList<>();

        for (final String path: paths) {

            statuses.add(servletStatus(proxy, path));
        }
        return statuses;
    }

    /**
     * Sends one unauthenticated request through the servlet chain.
     *
     * @param  proxy            The chain, wrapped as the servlet filter.
     * @param  path             The requested path.
     * @return                  The status answered; {@code 200} when the
     *                          request passed through.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static int servletStatus(final FilterChainProxy proxy, final String path)
        throws IOException, ServletException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        proxy.doFilter(new MockHttpServletRequest("GET", path), response, new MockFilterChain());

        return response.getStatus();
    }

    /**
     * Sends an unauthenticated request per path through the reactive chain.
     *
     * @param  chain The built chain.
     * @param  paths The requested paths.
     * @return       The status answered for each path; {@code 200} when the
     *               request passed through.
     */
    private static
        List<@Nullable HttpStatusCode> reactiveStatuses(final SecurityWebFilterChain chain, final List<String> paths) {

        final WebFilterChainProxy proxy = new WebFilterChainProxy(chain);
        final List<@Nullable HttpStatusCode> statuses = new ArrayList<>();

        for (final String path: paths) {

            statuses.add(reactiveStatus(proxy, path));
        }
        return statuses;
    }

    /**
     * Sends one unauthenticated request through the reactive chain.
     *
     * @param  proxy The chain, wrapped as the web filter.
     * @param  path  The requested path.
     * @return       The status answered; {@code 200} when the request passed
     *               through.
     */
    @Nullable
    private static HttpStatusCode reactiveStatus(final WebFilterChainProxy proxy, final String path) {

        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        proxy.filter(exchange, passed -> Mono.fromRunnable(() -> passed.getResponse().setStatusCode(HttpStatus.OK)))
            .block();

        return exchange.getResponse().getStatusCode();
    }

    /** Minimal web-security bootstrap so an {@code HttpSecurity} builder exists. */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }
}
