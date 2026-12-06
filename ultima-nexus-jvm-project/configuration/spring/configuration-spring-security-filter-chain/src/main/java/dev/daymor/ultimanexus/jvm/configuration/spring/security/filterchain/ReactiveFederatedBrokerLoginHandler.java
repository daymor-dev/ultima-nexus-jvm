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

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Ends a brokered sign-in's provider round trip on the reactive stack — the
 * peer of {@link FederatedBrokerLoginHandler}, making the same decisions.
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerLoginHandler
 * @since  0.9.0
 */
final class ReactiveFederatedBrokerLoginHandler
    implements ServerAuthenticationSuccessHandler, ServerAuthenticationFailureHandler {

    /** Issues the one-time code. */
    private final ReactiveFederatedBroker broker;

    /** The configured providers. */
    private final ReactiveClientRegistrationRepository registrations;

    /**
     * Creates the handler.
     *
     * @param broker        Issues the one-time code.
     * @param registrations The configured providers.
     */
    ReactiveFederatedBrokerLoginHandler(
        final ReactiveFederatedBroker broker, final ReactiveClientRegistrationRepository registrations) {

        this.broker = broker;
        this.registrations = registrations;
    }

    @Override
    public Mono<Void> onAuthenticationSuccess(
        final WebFilterExchange filterExchange, final Authentication authentication) {

        final ServerWebExchange exchange = filterExchange.getExchange();

        return BrokerReactiveExchange.answer(
            takePending(exchange).flatMap(
                pending -> handOff(pending, authentication).onErrorResume(failure -> serverError(pending, failure))),
            target -> BrokerReactiveExchange.redirect(exchange, target),
            () -> BrokerReactiveExchange.status(exchange, HttpStatus.BAD_REQUEST));
    }

    @Override
    public Mono<Void> onAuthenticationFailure(
        final WebFilterExchange filterExchange, final AuthenticationException failure) {

        final ServerWebExchange exchange = filterExchange.getExchange();

        final String error = FederatedBrokerCallback.errorCodeOf(failure);

        return BrokerReactiveExchange.answer(takePending(exchange).map(pending -> pending.errorRedirect(error)),
            target -> BrokerReactiveExchange.redirect(exchange, target),
            () -> BrokerReactiveExchange.status(exchange, HttpStatus.BAD_REQUEST));
    }

    /**
     * Keeps what the provider vouched for behind a code, and answers where
     * the browser goes with it.
     *
     * @param  pending        The pending client request.
     * @param  authentication What the provider authenticated.
     * @return                The client's redirect carrying the code, or empty
     *                        when the callback does not answer the pending
     *                        request.
     */
    private Mono<URI> handOff(final FederatedBrokerRequest pending, final Authentication authentication) {

        final OAuth2AuthenticationToken token = FederatedBrokerCallback.tokenAnswering(pending, authentication);

        if (token == null) {

            return Mono.empty();
        }

        return registrations.findByRegistrationId(pending.provider())
            .map(registration -> FederatedBrokerCallback.identityOf(registration, token))
            .flatMap(identity -> broker.issue(pending, identity))
            .map(pending::codeRedirect);
    }

    // The client is waiting on its redirect URI for either a code or an error. A failure after the provider's
    // return that escaped as an error page would leave it waiting until it gives up and reports a cancellation.
    private static Mono<URI> serverError(final FederatedBrokerRequest pending, final Throwable failure) {

        FederatedBrokerRefusals.handOffFailed(pending.provider(), failure);

        return Mono.just(pending.errorRedirect(FederatedBrokerProtocol.SERVER_ERROR));
    }

    /**
     * Removes the pending request from the browser's session and ends the
     * session, which existed only for the round trip.
     *
     * @param  exchange The provider's callback.
     * @return          The pending request, or empty when the session holds
     *                  none.
     */
    private static Mono<FederatedBrokerRequest> takePending(final ServerWebExchange exchange) {

        return exchange.getSession().flatMap(session -> {

            final Object pending = session.getAttributes().get(FederatedBrokerRequest.SESSION_ATTRIBUTE);

            return session.invalidate().then(Mono.justOrEmpty(pendingOf(pending)));
        });
    }

    /**
     * The pending request a session attribute holds.
     *
     * @param  attribute The attribute's value.
     * @return           The pending request, or {@code null}.
     */
    private static @Nullable FederatedBrokerRequest pendingOf(final @Nullable Object attribute) {

        if (attribute instanceof final FederatedBrokerRequest pending) {

            return pending;
        }

        return null;
    }
}
