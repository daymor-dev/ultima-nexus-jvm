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

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.ExceptionTranslationFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the chain's two API-shaped defaults — no session and a bare
 * {@code 401} — are relaxed exactly when an {@link InteractiveLoginRequirement}
 * is present, and kept when it is not.
 *
 * <p>
 * Asserted by driving the chain's own entry point rather than by checking bean
 * presence: a redirect-based sign-in that is wired but whose entry point is
 * overwritten later fails only in a browser, which no bean assertion sees.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InteractiveLoginChainTest {

    /** The method every probe request uses. */
    private static final String GET = "GET";

    /** Property key that opts in to the auto-config. */
    private static final String ENABLED = "ultima-nexus.security.filter-chain.enabled=true";

    /** SpotBugs code for the vendor-API {@code throws Exception} boundary. */
    private static final String BASIC_EXCEPTION = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION";

    /** The header a caller states its expected content type in. */
    private static final String ACCEPT = "Accept";

    /** Any protected path; the entry point does not depend on which. */
    private static final String PROTECTED_PATH = "/api/anything";

    /** The path the interactive requirement under test names. */
    private static final String LOGIN_PATH = "/oauth2/authorization/google";

    /** The context runner with the framework chain and a web-security bootstrap. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class);

    /**
     * Without an interactive requirement an unauthenticated request is answered
     * {@code 401}, which is what a machine client needs.
     */
    @Test
    @SuppressFBWarnings(BASIC_EXCEPTION)
    void shouldAnswerUnauthorizedWhenNoInteractiveLoginIsDeclared() throws Exception {

        runner.withPropertyValues(ENABLED).run(context -> {

            final MockHttpServletResponse response
                = commence(context.getBean(SecurityFilterChain.class), browserRequest());

            assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
            assertThat(response.getRedirectedUrl()).isNull();
        });
    }

    /**
     * With one declared, the same request redirects to the sign-in path — a
     * browser sent {@code 401} would show an error instead of the provider's
     * page.
     */
    @Test
    @SuppressFBWarnings(BASIC_EXCEPTION)
    void shouldRedirectToLoginWhenInteractiveLoginIsDeclared() throws Exception {

        runner.withPropertyValues(ENABLED).withUserConfiguration(InteractiveConfig.class).run(context -> {

            final MockHttpServletResponse response
                = commence(context.getBean(SecurityFilterChain.class), browserRequest());

            assertThat(response.getRedirectedUrl()).endsWith(LOGIN_PATH);
        });
    }

    /**
     * An API client is answered {@code 401} even on a chain carrying an
     * interactive sign-in.
     *
     * <p>
     * Measured on a running application: a request bearing an invalid token was
     * handed a {@code 302} to the provider, which a machine client cannot
     * follow and cannot parse. The entry point must therefore decide per
     * request, not once for the whole chain.
     * </p>
     */
    @Test
    @SuppressFBWarnings(BASIC_EXCEPTION)
    void shouldAnswerUnauthorizedToAnApiClientEvenWhenInteractiveLoginIsDeclared() throws Exception {

        runner.withPropertyValues(ENABLED).withUserConfiguration(InteractiveConfig.class).run(context -> {

            final MockHttpServletRequest request = new MockHttpServletRequest(GET, PROTECTED_PATH);
            request.addHeader("Authorization", "Bearer not-a-real-token");

            final MockHttpServletResponse response = commence(context.getBean(SecurityFilterChain.class), request);

            assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
            assertThat(response.getRedirectedUrl()).isNull();
        });
    }

    /**
     * A client that accepts anything is not a browser.
     *
     * <p>
     * Measured against the generated security test suite: its client sends
     * {@code Accept: *}{@code /*}, a wildcard every HTTP library and test client
     * sends, and a matcher treating it as HTML-compatible answered {@code 302}
     * where the suite required {@code 401}. Only an explicit {@code text/html}
     * earns a redirect.
     * </p>
     */
    @Test
    @SuppressFBWarnings(BASIC_EXCEPTION)
    void shouldAnswerUnauthorizedWhenClientAcceptsAnything() throws Exception {

        runner.withPropertyValues(ENABLED).withUserConfiguration(InteractiveConfig.class).run(context -> {

            final MockHttpServletRequest request = new MockHttpServletRequest(GET, PROTECTED_PATH);
            request.addHeader(ACCEPT, "*/*");

            final MockHttpServletResponse response = commence(context.getBean(SecurityFilterChain.class), request);

            assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
            assertThat(response.getRedirectedUrl()).isNull();
        });
    }

    /**
     * Spring Security's generated sign-in page stays installed alongside the
     * chain's own entry point.
     *
     * <p>
     * It is where a browser lands with several providers configured, and where
     * every failed sign-in is sent. An explicit entry point suppresses it, and
     * those requests then required authentication themselves and were
     * redirected back to the provider in a loop.
     * </p>
     */
    @Test
    void shouldKeepGeneratedSignInPageWhenFederatedLoginIsInstalled() {

        runner.withPropertyValues(ENABLED)
            .withUserConfiguration(InteractiveConfig.class, FederatedLoginConfigured.class)
            .run(context -> assertThat(signInPage(context.getBean(SecurityFilterChain.class)))
                .contains(FederatedLoginPaths.AUTHORIZATION_BASE + "/" + FederatedLoginFixtures.GOOGLE));
    }

    /**
     * Requests the failed-sign-in page through the chain, as a browser sent
     * there does.
     *
     * @param  chain            The built chain.
     * @return                  The page served.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static String signInPage(final SecurityFilterChain chain) throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, "/login");
        request.setQueryString("error");
        request.addHeader(ACCEPT, "text/html");
        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request, response, new MockFilterChain());

        return response.getContentAsString();
    }

    /**
     * A request shaped like a browser navigation.
     *
     * @return The request.
     */
    private static MockHttpServletRequest browserRequest() {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, PROTECTED_PATH);
        request.addHeader(ACCEPT, "text/html,application/xhtml+xml");

        return request;
    }

    /**
     * Drives the chain's entry point the way an unauthenticated request does.
     *
     * @param  chain     The built chain.
     * @param  request   The request the caller made.
     * @return           The response the entry point wrote.
     * @throws Exception Propagated from the servlet API.
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings(BASIC_EXCEPTION)
    private static
        MockHttpServletResponse commence(final SecurityFilterChain chain, final MockHttpServletRequest request)
            throws Exception {

        final AuthenticationEntryPoint entryPoint = entryPointOf(chain);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        entryPoint.commence(request, response, new InsufficientAuthenticationException("unauthenticated"));

        return response;
    }

    /**
     * The entry point the chain installed.
     *
     * <p>
     * Read through the filter's own public accessor, so the assertion does not
     * depend on a private field that may be renamed.
     * </p>
     *
     * @param  chain The built chain.
     * @return       The chain's authentication entry point.
     */
    private static AuthenticationEntryPoint entryPointOf(final SecurityFilterChain chain) {

        return chain.getFilters()
            .stream()
            .filter(ExceptionTranslationFilter.class::isInstance)
            .map(ExceptionTranslationFilter.class::cast)
            .findFirst()
            .map(ExceptionTranslationFilter::getAuthenticationEntryPoint)
            .orElseThrow(() -> new IllegalStateException("The chain installed no ExceptionTranslationFilter."));
    }

    /** Minimal web-security bootstrap so an {@code HttpSecurity} builder exists. */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // no-op
    }

    /** Installs {@code oauth2Login} for one provider, as the federated-login config does. */
    @Configuration
    static class FederatedLoginConfigured {

        @Bean
        ClientRegistrationRepository clientRegistrations() {

            return new InMemoryClientRegistrationRepository(FederatedLoginFixtures.googleRegistration());
        }

        @Bean
        HttpSecurityCustomizer oauth2Login() {

            return http -> http.oauth2Login(Customizer.withDefaults());
        }
    }

    /** Declares an interactive sign-in, as the federated-login config does. */
    @Configuration
    static class InteractiveConfig {

        @Bean
        InteractiveLoginRequirement interactiveLogin() {

            return () -> LOGIN_PATH;
        }
    }
}
