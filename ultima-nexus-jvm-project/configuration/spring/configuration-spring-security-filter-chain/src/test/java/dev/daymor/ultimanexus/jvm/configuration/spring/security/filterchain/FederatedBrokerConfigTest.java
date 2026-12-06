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
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitWindow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves broker mode on the servlet chain through its real filters: a start
 * request goes on to the provider, a foreign redirect is refused outright, a
 * redemption is not asked for the anti-forgery token, and startup fails when
 * a piece broker mode needs is missing.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerConfigTest {

    /** Selects broker mode. */
    private static final String BROKER_MODE = "ultima-nexus.security.federated.mode=broker";

    /** Registers the desktop client. */
    private static final String DESKTOP_CLIENT = "ultima-nexus.security.federated.broker.clients.desktop.redirect-uris="
        + FederatedBrokerFixtures.LOOPBACK_REGISTRATION;

    /** Lets the framework sign its own tokens, so no hook has to be written. */
    private static final String SIGNING_SECRET
        = "ultima-nexus.security.filter-chain.jwt.signing-secret=broker-config-test-signing-secret-32";

    /** The method every read uses. */
    private static final String GET_METHOD = "GET";

    /** Where the broker's rate limit is configured. */
    private static final String RATE_LIMIT = "ultima-nexus.security.federated.broker.rate-limit.";

    /** The rate the broker is limited to unless configured. */
    private static final long DEFAULT_RATE = 20L;

    /** Where the desktop client starts a sign-in through {@code google}. */
    private static final String START_PATH = FederatedBrokerPaths.AUTHORIZE_BASE + "/" + FederatedLoginFixtures.GOOGLE;

    /** The servlet chain with broker mode selected and everything it needs. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(JwtSigningKeyConfig.class, FederatedLoginConfig.class,
            FederatedBrokerPropertiesConfig.class, FederatedBrokerConfig.class, SecurityFilterChainAutoConfig.class))
        .withUserConfiguration(WebSecurityBootstrap.class, ProviderConfig.class)
        .withPropertyValues(BROKER_MODE, DESKTOP_CLIENT);

    @Test
    void shouldSendStartOnToProviderWhenRequestIsValid() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(
                start(context.getBean(SecurityFilterChain.class), FederatedBrokerFixtures.LOOPBACK_REDIRECT)
                    .getHeader(HttpHeaders.LOCATION))
                .isEqualTo(FederatedLoginPaths.AUTHORIZATION_BASE + "/" + FederatedLoginFixtures.GOOGLE));
    }

    @Test
    void shouldRefuseStartWithoutRedirectingWhenRedirectIsForeign() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(
                start(context.getBean(SecurityFilterChain.class), "https://attacker.example/steal").getStatus())
                .isEqualTo(HttpServletResponse.SC_BAD_REQUEST));
    }

    @Test
    void shouldAnswerInvalidGrantRatherThanForbiddenWhenAntiForgeryIsEnabled() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET, "ultima-nexus.security.filter-chain.csrf=ENABLED")
            .run(context -> assertThat(redeemUnknownCode(context.getBean(SecurityFilterChain.class)))
                .isEqualTo("{\"error\":\"invalid_grant\"}"));
    }

    @Test
    void shouldLeaveSessionModeUninstalledWhenBrokerModeIsSelected() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(context).doesNotHaveBean(FederatedPrincipalMapper.class));
    }

    @Test
    void shouldFailStartupWhenNoAccountLinkIsSupplied() {

        runner.withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(context).getFailure().hasStackTraceContaining("FederatedAccountLinker"));
    }

    @Test
    void shouldFailStartupWhenNothingIssuesCredential() {

        runner.withUserConfiguration(LinkerConfig.class)
            .run(context -> assertThat(context).getFailure().hasStackTraceContaining("FederatedBrokerHook"));
    }

    @Test
    void shouldListConfiguredProvidersToAnyone() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(
                get(context.getBean(SecurityFilterChain.class), FederatedBrokerPaths.PROVIDERS).getContentAsString())
                .isEqualTo("{\"providers\":[\"google\"]}"));
    }

    @Test
    void shouldForbidCachingTheProviderList() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(get(context.getBean(SecurityFilterChain.class), FederatedBrokerPaths.PROVIDERS)
                .getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store"));
    }

    @Test
    void shouldLeaveAccountRoutesUninstalledWithoutConnector() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(context.getBean(SecurityFilterChain.class).getFilters())
                .noneMatch(FederatedBrokerConnectFilter.class::isInstance));
    }

    @Test
    void shouldInstallAccountRoutesWhenConnectorIsSupplied() {

        runner.withUserConfiguration(LinkerConfig.class, ConnectorConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(context.getBean(SecurityFilterChain.class).getFilters())
                .anyMatch(FederatedBrokerConnectFilter.class::isInstance));
    }

    @Test
    void shouldRefuseConnectedListWhenNobodyIsSignedIn() {

        runner.withUserConfiguration(LinkerConfig.class, ConnectorConfig.class)
            .withPropertyValues(SIGNING_SECRET)
            .run(context -> assertThat(
                get(context.getBean(SecurityFilterChain.class), FederatedBrokerPaths.CONNECTED).getStatus())
                .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED));
    }

    @Test
    void shouldLimitEveryBrokerRoutePerClientByDefault() {

        runner.withUserConfiguration(LinkerConfig.class).withPropertyValues(SIGNING_SECRET).run(context -> {

            final RouteRateLimit limit = context.getBean(RouteRateLimit.class);

            assertThat(limit.paths()).containsExactly(FederatedBrokerPaths.ALL);
            assertThat(limit.policy().refillTokens()).isEqualTo(DEFAULT_RATE);
            assertThat(limit.policy().window()).isEqualTo(RateLimitWindow.MINUTE);
        });
    }

    @Test
    void shouldContributeNoRouteLimitWhenBrokerRateLimitIsDisabled() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET, RATE_LIMIT + "enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(RouteRateLimit.class));
    }

    @Test
    void shouldFailStartupWhenBrokerRateIsNoRateExpression() {

        runner.withUserConfiguration(LinkerConfig.class)
            .withPropertyValues(SIGNING_SECRET, RATE_LIMIT + "limit=often")
            .run(context -> assertThat(context).getFailure()
                .hasStackTraceContaining(RATE_LIMIT + "limit 'often' is not a rate"));
    }

    /**
     * Sends a {@code GET} with no credential through the chain.
     *
     * @param  chain            The built chain.
     * @param  path             The path.
     * @return                  The response.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static MockHttpServletResponse get(final SecurityFilterChain chain, final String path)
        throws IOException, ServletException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(new MockHttpServletRequest(GET_METHOD, path), response,
            new MockFilterChain());

        return response;
    }

    /**
     * Starts a sign-in through the chain.
     *
     * @param  chain            The built chain.
     * @param  redirectUri      The redirect URI the client names.
     * @return                  The response.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static MockHttpServletResponse start(final SecurityFilterChain chain, final String redirectUri)
        throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET_METHOD, START_PATH);
        final Map<String, String> parameters = FederatedBrokerFixtures.startParameters();
        parameters.put(FederatedBrokerProtocol.REDIRECT_URI, redirectUri);
        parameters.forEach(request::addParameter);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request, response, new MockFilterChain());

        return response;
    }

    /**
     * Redeems a code that was never issued, as a native client posts it: a
     * form, no cookie, no anti-forgery token.
     *
     * @param  chain            The built chain.
     * @return                  The response body.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static String redeemUnknownCode(final SecurityFilterChain chain) throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest("POST", FederatedBrokerPaths.TOKEN);
        request.setContentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
        request.addParameter(FederatedBrokerProtocol.GRANT_TYPE, FederatedBrokerProtocol.AUTHORIZATION_CODE);
        request.addParameter(FederatedBrokerProtocol.CODE, ProofKey.newCode());
        request.addParameter(FederatedBrokerProtocol.CLIENT_ID, FederatedBrokerFixtures.DESKTOP);
        request.addParameter(FederatedBrokerProtocol.REDIRECT_URI, FederatedBrokerFixtures.LOOPBACK_REDIRECT);
        request.addParameter(FederatedBrokerProtocol.CODE_VERIFIER, FederatedBrokerFixtures.VERIFIER);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FilterChainProxy(chain).doFilter(request, response, new MockFilterChain());

        return response.getContentAsString();
    }

    /** Minimal web-security bootstrap so an {@code HttpSecurity} builder exists. */
    @Configuration
    @EnableWebSecurity
    static class WebSecurityBootstrap {

        // Only its annotations are read
    }

    /** Registers one provider, as Spring Boot's property binding would. */
    @Configuration
    static class ProviderConfig {

        @Bean
        ClientRegistrationRepository clientRegistrations() {

            return new InMemoryClientRegistrationRepository(FederatedLoginFixtures.googleRegistration());
        }
    }

    /** Supplies a connector, which installs the account routes. */
    @Configuration
    static class ConnectorConfig {

        @Bean
        FederatedConnector connector() {

            return new FederatedConnectorProbe(FederatedDisconnectOutcome.DISCONNECTED);
        }
    }

    /** Supplies the account link. */
    @Configuration
    static class LinkerConfig {

        @Bean
        FederatedAccountLinker accountLinker() {

            return identity -> FederatedLoginFixtures.LINKED_ACCOUNT;
        }
    }
}
