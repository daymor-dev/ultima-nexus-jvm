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

import java.net.URI;
import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpResponse;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.web.server.WebFilter;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves broker mode on the reactive chain through its real filters — the
 * peer of {@link FederatedBrokerConfigTest}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedBrokerConfigTest {

    /** Where the desktop client starts a sign-in through {@code google}. */
    private static final String START_PATH = FederatedBrokerPaths.AUTHORIZE_BASE + "/" + FederatedLoginFixtures.GOOGLE;

    /** The reactive chain with broker mode selected and everything it needs. */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(JwtSigningKeyConfig.class, ReactiveFederatedLoginConfig.class,
            FederatedBrokerPropertiesConfig.class, ReactiveFederatedBrokerConfig.class,
            ReactiveSecurityFilterChainAutoConfig.class))
        .withUserConfiguration(ProviderConfig.class, LinkerConfig.class)
        .withPropertyValues("ultima-nexus.security.federated.mode=broker",
            "ultima-nexus.security.federated.broker.clients.desktop.redirect-uris="
                + FederatedBrokerFixtures.LOOPBACK_REGISTRATION,
            "ultima-nexus.security.filter-chain.jwt.signing-secret=reactive-broker-test-signing-secret-32");

    @Test
    void shouldSendStartOnToProviderWhenRequestIsValid() {

        runner.run(context -> assertThat(startLocation(context.getBean(SecurityWebFilterChain.class)))
            .isEqualTo(URI.create(FederatedLoginPaths.AUTHORIZATION_BASE + "/" + FederatedLoginFixtures.GOOGLE)));
    }

    @Test
    void shouldLimitEveryBrokerRoutePerClientOnReactiveStackToo() {

        runner.run(context -> assertThat(context.getBean(RouteRateLimit.class).paths())
            .containsExactly(FederatedBrokerPaths.ALL));
    }

    @Test
    void shouldAnswerInvalidGrantRatherThanForbiddenWhenAntiForgeryIsEnabled() {

        runner.withPropertyValues("ultima-nexus.security.filter-chain.csrf=ENABLED")
            .run(context -> assertThat(redeemUnknownCode(context.getBean(SecurityWebFilterChain.class)))
                .isEqualTo("{\"error\":\"invalid_grant\"}"));
    }

    @Test
    void shouldRunBlockingAccountLinkOffEventLoop() {

        runner.run(context -> assertThat(context).hasSingleBean(ReactiveFederatedAccountLinker.class)
            .doesNotHaveBean(ReactiveFederatedPrincipalMapper.class));
    }

    @Test
    void shouldBuildNoBlockingDefaultsWhenApplicationSuppliesReactiveOnes() {

        runner.withUserConfiguration(ReactiveStoreConfig.class)
            .run(context -> assertThat(context).as("an unread in-memory store and signed-token hook are only noise")
                .doesNotHaveBean(InMemoryFederatedHandoffStore.class)
                .doesNotHaveBean(FederatedBrokerHook.class)
                .hasSingleBean(ReactiveFederatedHandoffStore.class)
                .hasSingleBean(ReactiveFederatedBrokerHook.class));
    }

    @Test
    void shouldListConfiguredProvidersToAnyone() {

        runner.run(context -> assertThat(
            get(context.getBean(SecurityWebFilterChain.class), FederatedBrokerPaths.PROVIDERS).getBodyAsString()
                .block())
            .isEqualTo("{\"providers\":[\"google\"]}"));
    }

    @Test
    void shouldForbidCachingTheProviderList() {

        runner.run(context -> assertThat(
            get(context.getBean(SecurityWebFilterChain.class), FederatedBrokerPaths.PROVIDERS).getHeaders()
                .getFirst(HttpHeaders.CACHE_CONTROL))
            .isEqualTo("no-store"));
    }

    @Test
    void shouldLeaveAccountRoutesUninstalledWithoutConnector() {

        runner.run(context -> assertThat(filtersOf(context.getBean(SecurityWebFilterChain.class)))
            .noneMatch(ReactiveFederatedBrokerConnectWebFilter.class::isInstance));
    }

    @Test
    void shouldInstallAccountRoutesOverBlockingConnector() {

        runner.withUserConfiguration(ConnectorConfig.class)
            .run(context -> assertThat(filtersOf(context.getBean(SecurityWebFilterChain.class)))
                .anyMatch(ReactiveFederatedBrokerConnectWebFilter.class::isInstance));
    }

    @Test
    void shouldRefuseConnectedListWhenNobodyIsSignedIn() {

        runner.withUserConfiguration(ConnectorConfig.class)
            .run(context -> assertThat(
                get(context.getBean(SecurityWebFilterChain.class), FederatedBrokerPaths.CONNECTED).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    /**
     * Sends a {@code GET} with no credential through the chain.
     *
     * @param  chain The built chain.
     * @param  path  The path.
     * @return       The response.
     */
    private static MockServerHttpResponse get(final SecurityWebFilterChain chain, final String path) {

        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        new WebFilterChainProxy(chain).filter(exchange, passed -> Mono.empty()).block();

        return exchange.getResponse();
    }

    /**
     * The chain's filters.
     *
     * @param  chain The built chain.
     * @return       Its filters, in order.
     */
    private static @Nullable List<WebFilter> filtersOf(final SecurityWebFilterChain chain) {

        return chain.getWebFilters().collectList().block();
    }

    /**
     * Starts a sign-in through the chain.
     *
     * @param  chain The built chain.
     * @return       Where the browser is sent.
     */
    private static @Nullable URI startLocation(final SecurityWebFilterChain chain) {

        final String query = UriComponentsBuilder.fromPath(START_PATH)
            .queryParam(FederatedBrokerProtocol.CLIENT_ID, FederatedBrokerFixtures.DESKTOP)
            .queryParam(FederatedBrokerProtocol.REDIRECT_URI, FederatedBrokerFixtures.LOOPBACK_REDIRECT)
            .queryParam(FederatedBrokerProtocol.STATE, FederatedBrokerFixtures.STATE)
            .queryParam(FederatedBrokerProtocol.CODE_CHALLENGE, FederatedBrokerFixtures.CHALLENGE)
            .queryParam(FederatedBrokerProtocol.CODE_CHALLENGE_METHOD, ProofKey.S256)
            .encode()
            .toUriString();
        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(query));
        new WebFilterChainProxy(chain).filter(exchange, passed -> Mono.empty()).block();

        return exchange.getResponse().getHeaders().getLocation();
    }

    /**
     * Redeems a code that was never issued, as a native client posts it.
     *
     * @param  chain The built chain.
     * @return       The response body.
     */
    private static @Nullable String redeemUnknownCode(final SecurityWebFilterChain chain) {

        final String form = FederatedBrokerProtocol.GRANT_TYPE
            + "="
            + FederatedBrokerProtocol.AUTHORIZATION_CODE
            + "&"
            + FederatedBrokerProtocol.CODE
            + "="
            + ProofKey.newCode()
            + "&"
            + FederatedBrokerProtocol.CLIENT_ID
            + "="
            + FederatedBrokerFixtures.DESKTOP
            + "&"
            + FederatedBrokerProtocol.REDIRECT_URI
            + "=http%3A%2F%2F127.0.0.1%3A53817%2Fcallback"
            + "&"
            + FederatedBrokerProtocol.CODE_VERIFIER
            + "="
            + FederatedBrokerFixtures.VERIFIER;
        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.post(FederatedBrokerPaths.TOKEN)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form));
        new WebFilterChainProxy(chain).filter(exchange, passed -> Mono.empty()).block();

        return exchange.getResponse().getBodyAsString().block();
    }

    /** Registers one provider, as Spring Boot's property binding would. */
    @Configuration
    static class ProviderConfig {

        @Bean
        ReactiveClientRegistrationRepository clientRegistrations() {

            return new InMemoryReactiveClientRegistrationRepository(FederatedLoginFixtures.googleRegistration());
        }
    }

    /** Supplies a blocking account link, which the reactive chain runs off the event loop. */
    @Configuration
    static class ReactiveStoreConfig {

        @Bean
        ReactiveFederatedHandoffStore handoffStore() {

            return new ReactiveFederatedHandoffStore() {

                @Override
                public Flow.Publisher<FederatedHandoff> save(final String codeHash, final FederatedHandoff handoff) {

                    return ReactorFlow.toFlow(Mono.just(handoff));
                }

                @Override
                public Flow.Publisher<FederatedHandoff> take(final String codeHash) {

                    return ReactorFlow.toFlow(Mono.empty());
                }
            };
        }

        @Bean
        ReactiveFederatedBrokerHook brokerHook() {

            return (account, handoff) -> ReactorFlow.toFlow(Mono.<FederatedCredential>empty());
        }
    }

    /** Supplies a blocking connector, which the reactive chain runs off the event loop. */
    @Configuration
    static class ConnectorConfig {

        @Bean
        FederatedConnector connector() {

            return new FederatedConnectorProbe(FederatedDisconnectOutcome.DISCONNECTED);
        }
    }

    @Configuration
    static class LinkerConfig {

        @Bean
        FederatedAccountLinker accountLinker() {

            return identity -> FederatedLoginFixtures.LINKED_ACCOUNT;
        }
    }
}
