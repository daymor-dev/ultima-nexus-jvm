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

import java.util.function.Function;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;

/**
 * Serves broker mode's signed-in routes on the reactive stack — connecting a
 * provider, listing the attached identities and removing one — the peer of
 * {@link FederatedBrokerConnectFilter}.
 *
 * <p>
 * Placed after the chain's authorization, so the caller is authenticated by
 * the bearer token it already holds, and every route acts on the
 * authentication's name.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerConnectFilter
 * @since  0.9.0
 */
final class ReactiveFederatedBrokerConnectWebFilter implements WebFilter {

    /** The path variable naming the provider to remove. */
    private static final String REGISTRATION_ID = "registrationId";

    /** Where a connect code is redeemed. */
    private static final ServerWebExchangeMatcher CONNECT_ROUTE
        = new PathPatternParserServerWebExchangeMatcher(FederatedBrokerPaths.CONNECT, HttpMethod.POST);

    /** Where the attached identities are listed. */
    private static final ServerWebExchangeMatcher CONNECTED_ROUTE
        = new PathPatternParserServerWebExchangeMatcher(FederatedBrokerPaths.CONNECTED, HttpMethod.GET);

    /** Where an attached identity is removed. */
    private static final ServerWebExchangeMatcher DISCONNECT_ROUTE = new PathPatternParserServerWebExchangeMatcher(
        FederatedBrokerPaths.CONNECTED + "/{" + REGISTRATION_ID + "}", HttpMethod.DELETE);

    /** Tells a real authentication from an anonymous one. */
    private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

    /** Issues and redeems codes, and reaches the connector. */
    private final ReactiveFederatedBroker broker;

    /**
     * Creates the filter.
     *
     * @param broker Issues and redeems codes, and reaches the connector.
     */
    ReactiveFederatedBrokerConnectWebFilter(final ReactiveFederatedBroker broker) {

        this.broker = broker;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        return CONNECT_ROUTE.matches(exchange).flatMap(connect -> {

            if (connect.isMatch()) {

                return asSignedIn(exchange, accountId -> redeemFor(exchange, accountId));
            }

            return CONNECTED_ROUTE.matches(exchange).flatMap(connected -> {

                if (connected.isMatch()) {

                    return asSignedIn(exchange, accountId -> listFor(exchange, accountId));
                }

                return disconnectOrPass(exchange, chain);
            });
        });
    }

    /**
     * Removes the named provider from the signed-in account, or passes any
     * other request on.
     *
     * @param  exchange The request.
     * @param  chain    The rest of the chain.
     * @return          Completion once answered or passed on.
     */
    private Mono<Void> disconnectOrPass(final ServerWebExchange exchange, final WebFilterChain chain) {

        return DISCONNECT_ROUTE.matches(exchange).flatMap(disconnect -> {

            if (disconnect.isMatch()) {

                final String provider = String.valueOf(disconnect.getVariables().get(REGISTRATION_ID));

                return asSignedIn(exchange, accountId -> broker.disconnect(accountId, provider)
                    .flatMap(outcome -> BrokerReactiveExchange.status(exchange, statusOf(outcome))));
            }

            return chain.filter(exchange);
        });
    }

    /**
     * Answers for the signed-in account, or {@code 401} to a caller who is not
     * signed in.
     *
     * @param  exchange The request.
     * @param  respond  Writes the answer for the signed-in account.
     * @return          Completion once answered.
     */
    private static Mono<Void> asSignedIn(final ServerWebExchange exchange, final Function<String, Mono<Void>> respond) {

        return BrokerReactiveExchange.answer(exchange.<Authentication>getPrincipal().filter(TRUST::isAuthenticated),
            caller -> respond.apply(caller.getName()),
            () -> BrokerReactiveExchange.status(exchange, HttpStatus.UNAUTHORIZED));
    }

    /**
     * Lists the identities attached to the signed-in account.
     *
     * @param  exchange  The request.
     * @param  accountId The signed-in account.
     * @return           Completion once answered.
     */
    private Mono<Void> listFor(final ServerWebExchange exchange, final String accountId) {

        return broker.connected(accountId)
            .collectList()
            .flatMap(identities -> BrokerReactiveExchange.json(exchange, HttpStatus.OK,
                FederatedConnectionsResponse.connected(identities)));
    }

    /**
     * Redeems the presented code for the signed-in account.
     *
     * @param  exchange  The connect request.
     * @param  accountId The signed-in account.
     * @return           Completion once answered.
     */
    private Mono<Void> redeemFor(final ServerWebExchange exchange, final String accountId) {

        if (!BrokerReactiveExchange.isForm(exchange)) {

            return BrokerReactiveExchange.json(exchange, HttpStatus.BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_REQUEST));
        }

        return exchange.getFormData()
            .map(form -> FederatedBrokerProtocol.redemption(BrokerReactiveExchange.parametersOf(form)))
            .flatMap(redemption -> switch (redemption) {

                case FederatedBrokerProtocol.Redemption.Invalid invalid -> BrokerReactiveExchange.json(exchange,
                    HttpStatus.BAD_REQUEST, FederatedTokenResponse.error(invalid.error()));
                case FederatedBrokerProtocol.Redemption.Valid valid -> broker.connect(accountId, valid)
                    .flatMap(outcome -> BrokerReactiveExchange.status(exchange, statusOf(outcome)));
            });
    }

    /**
     * The status a connect outcome is answered with.
     *
     * @param  outcome The outcome.
     * @return         {@code 204}, {@code 409} or {@code 400}.
     */
    private static HttpStatus statusOf(final FederatedConnectOutcome outcome) {

        return switch (outcome) {

            case CONNECTED -> HttpStatus.NO_CONTENT;
            case TAKEN -> HttpStatus.CONFLICT;
            case REFUSED -> HttpStatus.BAD_REQUEST;
        };
    }

    /**
     * The status a disconnect outcome is answered with.
     *
     * @param  outcome The outcome.
     * @return         {@code 204}, {@code 404} or {@code 409}.
     */
    private static HttpStatus statusOf(final FederatedDisconnectOutcome outcome) {

        return switch (outcome) {

            case DISCONNECTED -> HttpStatus.NO_CONTENT;
            case NOT_CONNECTED -> HttpStatus.NOT_FOUND;
            case REFUSED -> HttpStatus.CONFLICT;
        };
    }
}
