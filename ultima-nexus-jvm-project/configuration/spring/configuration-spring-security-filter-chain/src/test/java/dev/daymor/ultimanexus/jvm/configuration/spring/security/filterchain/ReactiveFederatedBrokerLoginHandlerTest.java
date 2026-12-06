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
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.web.server.WebFilterExchange;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveFederatedBrokerLoginHandler}: the reactive
 * callback answers exactly as the servlet one, and answers once.
 *
 * <p>
 * The declined case pins a defect: the redirect completes empty, and a
 * {@code 400} fallback chained after it with {@code switchIfEmpty} overwrote
 * the redirect whenever the whole answer ran on one thread — which is exactly
 * the declined path, where nothing is stored first.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedBrokerLoginHandlerTest {

    /** The callback path Spring Security serves for the provider. */
    private static final String CALLBACK = "/login/oauth2/code/google";

    /** The handler, over an in-memory store and the {@code google} registration. */
    private final ReactiveFederatedBrokerLoginHandler handler
        = new ReactiveFederatedBrokerLoginHandler(
            new ReactiveFederatedBroker(
                ReactiveFederatedOffloading.store(new InMemoryFederatedHandoffStore(
                    FederatedBrokerFixtures.fixedClock(), InMemoryFederatedHandoffStore.DEFAULT_CAPACITY)),
                identity -> ReactorFlow.toFlow(Mono.just(FederatedLoginFixtures.LINKED_ACCOUNT)),
                (account, handoff) -> ReactorFlow.toFlow(Mono.<FederatedCredential>empty()), null,
                FederatedBrokerFixtures.CODE_LIFETIME, FederatedBrokerFixtures.fixedClock()),
            new InMemoryReactiveClientRegistrationRepository(FederatedLoginFixtures.googleRegistration()));

    @Test
    void shouldTellClientWhenPersonDeclined() {

        final MockServerWebExchange callback = callbackCarryingPending();

        handler
            .onAuthenticationFailure(new WebFilterExchange(callback, passed -> Mono.empty()),
                new OAuth2AuthenticationException(OAuth2ErrorCodes.ACCESS_DENIED))
            .block();

        assertThat(callback.getResponse().getHeaders().getLocation()).isEqualTo(URI.create(
            FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?error=access_denied&state=" + FederatedBrokerFixtures.STATE));
    }

    @Test
    void shouldKeepRedirectStatusWhenPersonDeclined() {

        final MockServerWebExchange callback = callbackCarryingPending();

        handler
            .onAuthenticationFailure(new WebFilterExchange(callback, passed -> Mono.empty()),
                new OAuth2AuthenticationException(OAuth2ErrorCodes.ACCESS_DENIED))
            .block();

        assertThat(callback.getResponse().getStatusCode()).isEqualTo(HttpStatus.FOUND);
    }

    @Test
    void shouldRefuseFailedCallbackNoClientIsWaitingFor() {

        final MockServerWebExchange callback = MockServerWebExchange.from(MockServerHttpRequest.get(CALLBACK));

        handler
            .onAuthenticationFailure(new WebFilterExchange(callback, passed -> Mono.empty()),
                new OAuth2AuthenticationException(OAuth2ErrorCodes.ACCESS_DENIED))
            .block();

        assertThat(callback.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldSendBrowserToClientWithCodeWhenProviderSignsIn() {

        final MockServerWebExchange callback = callbackCarryingPending();

        final OAuth2AuthenticationToken signedIn = new OAuth2AuthenticationToken(FederatedLoginFixtures.googleUser(),
            Set.of(), FederatedLoginFixtures.GOOGLE);

        handler.onAuthenticationSuccess(new WebFilterExchange(callback, passed -> Mono.empty()), signedIn).block();

        assertThat(statusAndLocation(callback))
            .startsWith(HttpStatus.FOUND + " " + FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?code=");
    }

    @Test
    void shouldTellClientServerErrorWhenHandOffFails() {

        final ReactiveFederatedBrokerLoginHandler failing = new ReactiveFederatedBrokerLoginHandler(
            new ReactiveFederatedBroker(new RefusingStore(),
                identity -> ReactorFlow.toFlow(Mono.just(FederatedLoginFixtures.LINKED_ACCOUNT)),
                (account, handoff) -> ReactorFlow.toFlow(Mono.<FederatedCredential>empty()), null,
                FederatedBrokerFixtures.CODE_LIFETIME, FederatedBrokerFixtures.fixedClock()),
            new InMemoryReactiveClientRegistrationRepository(FederatedLoginFixtures.googleRegistration()));
        final MockServerWebExchange callback = callbackCarryingPending();
        final OAuth2AuthenticationToken signedIn = new OAuth2AuthenticationToken(FederatedLoginFixtures.googleUser(),
            Set.of(), FederatedLoginFixtures.GOOGLE);

        failing.onAuthenticationSuccess(new WebFilterExchange(callback, passed -> Mono.empty()), signedIn).block();

        // The client waits on its redirect URI; an error page would leave it waiting until it gave up.
        assertThat(callback.getResponse().getHeaders().getLocation()).isEqualTo(URI.create(
            FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?error=server_error&state=" + FederatedBrokerFixtures.STATE));
    }

    /**
     * A provider callback in the session of a browser a client sent.
     *
     * @return The exchange.
     */
    private static MockServerWebExchange callbackCarryingPending() {

        final MockServerWebExchange callback = MockServerWebExchange.from(MockServerHttpRequest.get(CALLBACK));
        callback.getSession()
            .doOnNext(session -> session.getAttributes()
                .put(FederatedBrokerRequest.SESSION_ATTRIBUTE, FederatedBrokerFixtures.desktopRequest()))
            .block();

        return callback;
    }

    /**
     * The status and the redirect of an answer, in one comparable line.
     *
     * @param  exchange The answered exchange.
     * @return          The status, a space and the location.
     */
    private static String statusAndLocation(final MockServerWebExchange exchange) {

        return exchange.getResponse().getStatusCode() + " " + exchange.getResponse().getHeaders().getLocation();
    }

    /**
     * A hand-off store whose save fails, as an unreachable table would.
     */
    private static final class RefusingStore implements ReactiveFederatedHandoffStore {

        @Override
        public Flow.Publisher<FederatedHandoff> save(final String codeHash, final FederatedHandoff handoff) {

            return ReactorFlow.toFlow(Mono.error(new IllegalStateException("The hand-off table is unreachable.")));
        }

        @Override
        public Flow.Publisher<FederatedHandoff> take(final String codeHash) {

            return ReactorFlow.toFlow(Mono.empty());
        }
    }
}
