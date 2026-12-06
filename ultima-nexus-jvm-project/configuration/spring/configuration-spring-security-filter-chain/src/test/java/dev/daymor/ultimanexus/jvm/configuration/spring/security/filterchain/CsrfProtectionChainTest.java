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
import org.springframework.http.HttpHeaders;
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
 * Proves, on both chains, that a state-changing request is refused without the
 * anti-forgery token exactly when the chain keeps a session, and that a
 * request presenting an {@code Authorization} header is never asked for one.
 *
 * <p>
 * Driven through each chain's real filters. A refusal by the anti-forgery
 * filter answers {@code 403}; a request it lets through and nobody
 * authenticates answers {@code 401} — which is how the two outcomes are told
 * apart without a credential in the test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CsrfProtectionChainTest {

    /** Property key that opts in to the servlet chain. */
    private static final String ENABLED = "ultima-nexus.security.filter-chain.enabled=true";

    /** The explicit opt-out of the protection. */
    private static final String CSRF_DISABLED = "ultima-nexus.security.filter-chain.csrf=DISABLED";

    /** A route no rule opens. */
    private static final String PROTECTED_PATH = "/api/notes";

    /** A route declared to carry its own proof. */
    private static final String EXEMPT_PATH = "/auth/token";

    /** A bearer header whose token nothing validates here. */
    private static final String BEARER = "Bearer not-validated-here";

    /** The servlet chain. */
    private final WebApplicationContextRunner servlet = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class)
        .withPropertyValues(ENABLED);

    /** The reactive chain. */
    private final ReactiveWebApplicationContextRunner reactive = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class));

    @Test
    void shouldRefuseServletPostWithoutTokenWhenChainKeepsSession() {

        servlet.withUserConfiguration(InteractiveConfig.class)
            .run(context -> assertThat(servletPost(context.getBean(SecurityFilterChain.class), null))
                .isEqualTo(HttpServletResponse.SC_FORBIDDEN));
    }

    @Test
    void shouldNotAskServletBearerPostForTokenWhenChainKeepsSession() {

        servlet.withUserConfiguration(InteractiveConfig.class)
            .run(context -> assertThat(servletPost(context.getBean(SecurityFilterChain.class), BEARER))
                .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldNotAskServletPostForTokenWhenChainIsStateless() {

        servlet.run(context -> assertThat(servletPost(context.getBean(SecurityFilterChain.class), null))
            .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldHonourServletOptOutWhenChainKeepsSession() {

        servlet.withUserConfiguration(InteractiveConfig.class)
            .withPropertyValues(CSRF_DISABLED)
            .run(context -> assertThat(servletPost(context.getBean(SecurityFilterChain.class), null))
                .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldRefuseReactivePostWithoutTokenWhenChainKeepsSession() {

        reactive.withUserConfiguration(InteractiveConfig.class)
            .run(context -> assertThat(reactivePost(context.getBean(SecurityWebFilterChain.class), null))
                .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void shouldNotAskReactiveBearerPostForTokenWhenChainKeepsSession() {

        reactive.withUserConfiguration(InteractiveConfig.class)
            .run(context -> assertThat(reactivePost(context.getBean(SecurityWebFilterChain.class), BEARER))
                .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void shouldNotAskReactivePostForTokenWhenChainIsStateless() {

        reactive.run(context -> assertThat(reactivePost(context.getBean(SecurityWebFilterChain.class), null))
            .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void shouldNotAskServletPostForTokenOnExemptedRoute() {

        servlet.withUserConfiguration(InteractiveConfig.class, ExemptionConfig.class)
            .run(context -> assertThat(servletPost(context.getBean(SecurityFilterChain.class), EXEMPT_PATH, null))
                .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldNotAskReactivePostForTokenOnExemptedRoute() {

        reactive.withUserConfiguration(InteractiveConfig.class, ExemptionConfig.class)
            .run(context -> assertThat(reactivePost(context.getBean(SecurityWebFilterChain.class), EXEMPT_PATH, null))
                .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void shouldKeepProtectingOtherRoutesWhenOneIsExempted() {

        reactive.withUserConfiguration(InteractiveConfig.class, ExemptionConfig.class)
            .run(context -> assertThat(reactivePost(context.getBean(SecurityWebFilterChain.class), null))
                .isEqualTo(HttpStatus.FORBIDDEN));
    }

    /**
     * Sends a {@code POST} through the servlet chain.
     *
     * @param  chain            The built chain.
     * @param  authorization    The {@code Authorization} header, or
     *                          {@code null} for none.
     * @return                  The status answered.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static int servletPost(final SecurityFilterChain chain, final @Nullable String authorization)
        throws IOException, ServletException {

        return servletPost(chain, PROTECTED_PATH, authorization);
    }

    /**
     * Sends a {@code POST} to a path through the servlet chain.
     *
     * @param  chain            The built chain.
     * @param  path             The path posted to.
     * @param  authorization    The {@code Authorization} header, or
     *                          {@code null} for none.
     * @return                  The status answered.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static
        int servletPost(final SecurityFilterChain chain, final String path, final @Nullable String authorization)
            throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest("POST", path);

        if (authorization != null) {

            request.addHeader(HttpHeaders.AUTHORIZATION, authorization);
        }
        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request, response, new MockFilterChain());

        return response.getStatus();
    }

    /**
     * Sends a {@code POST} through the reactive chain.
     *
     * @param  chain         The built chain.
     * @param  authorization The {@code Authorization} header, or {@code null}
     *                       for none.
     * @return               The status answered.
     */
    private static @Nullable
        HttpStatusCode reactivePost(final SecurityWebFilterChain chain, final @Nullable String authorization) {

        return reactivePost(chain, PROTECTED_PATH, authorization);
    }

    /**
     * Sends a {@code POST} to a path through the reactive chain.
     *
     * @param  chain         The built chain.
     * @param  path          The path posted to.
     * @param  authorization The {@code Authorization} header, or {@code null}
     *                       for none.
     * @return               The status answered.
     */
    private static @Nullable HttpStatusCode reactivePost(
        final SecurityWebFilterChain chain, final String path, final @Nullable String authorization) {

        final MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.post(path);

        if (authorization != null) {

            request.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        final MockServerWebExchange exchange = MockServerWebExchange.from(request);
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

    /** Declares an interactive sign-in, which makes the chain keep a session. */
    @Configuration
    static class InteractiveConfig {

        @Bean
        InteractiveLoginRequirement interactiveLogin() {

            return () -> "/oauth2/authorization/google";
        }
    }

    /** Declares a route that carries its own proof. */
    @Configuration
    static class ExemptionConfig {

        @Bean
        CsrfExemption tokenExchangeCarriesItsOwnProof() {

            return () -> List.of(EXEMPT_PATH);
        }
    }
}
