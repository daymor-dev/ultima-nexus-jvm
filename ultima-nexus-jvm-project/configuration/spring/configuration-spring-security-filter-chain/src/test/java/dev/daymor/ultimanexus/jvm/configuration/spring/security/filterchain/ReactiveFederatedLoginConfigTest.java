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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveFederatedLoginConfig}: which account link the
 * reactive sign-in accepts, and that it stays off without one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedLoginConfigTest {

    /** The reactive context runner over the configuration under test, with one provider registered. */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveFederatedLoginConfig.class))
        .withUserConfiguration(ProviderConfig.class);

    /** A non-blocking account link switches the reactive sign-in on. */
    @Test
    void shouldWireSignInWhenReactiveLinkerIsSupplied() {

        runner.withUserConfiguration(ReactiveLinkerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ReactiveFederatedPrincipalMapper.class));
    }

    /**
     * A blocking account link still switches it on, run off the event loop,
     * so an application whose accounts live in a blocking store keeps its
     * sign-in.
     */
    @Test
    void shouldWireSignInWhenOnlyBlockingLinkerIsSupplied() {

        runner.withUserConfiguration(BlockingLinkerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ReactiveFederatedPrincipalMapper.class));
    }

    /** Without any account link nobody could be resolved to an account, so the flow stays off. */
    @Test
    void shouldStayOffWhenNoLinkerIsSupplied() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ReactiveFederatedPrincipalMapper.class));
    }

    /**
     * The sign-in page is served, listing the provider, although the chain
     * sets its own entry point.
     *
     * <p>
     * WebFlux generates that page only for a chain that sets no entry point,
     * and it is where every failed sign-in lands; without it a failed sign-in
     * required authentication in turn and was sent straight back to the
     * provider.
     * </p>
     */
    @Test
    void shouldServeSignInPageListingProviderWhenChainSetsItsOwnEntryPoint() {

        runner.withConfiguration(AutoConfigurations.of(ReactiveSecurityFilterChainAutoConfig.class))
            .withUserConfiguration(BlockingLinkerConfig.class)
            .run(context -> assertThat(signInPage(context.getBean(SecurityWebFilterChain.class)))
                .contains(FederatedLoginPaths.AUTHORIZATION_BASE + "/" + FederatedLoginFixtures.GOOGLE));
    }

    /**
     * Requests the failed-sign-in page through the chain, as a browser sent
     * there does.
     *
     * @param  chain The built chain.
     * @return       The page served.
     */
    private static @Nullable String signInPage(final SecurityWebFilterChain chain) {

        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get("/login?error").accept(MediaType.TEXT_HTML));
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

    /** Supplies a non-blocking account link. */
    @Configuration
    static class ReactiveLinkerConfig {

        @Bean
        ReactiveFederatedAccountLinker reactiveLinker() {

            return identity -> ReactorFlow.toFlow(Mono.just(FederatedLoginFixtures.LINKED_ACCOUNT));
        }
    }

    /** Supplies only a blocking account link. */
    @Configuration
    static class BlockingLinkerConfig {

        @Bean
        FederatedAccountLinker blockingLinker() {

            return identity -> FederatedLoginFixtures.LINKED_ACCOUNT;
        }
    }
}
