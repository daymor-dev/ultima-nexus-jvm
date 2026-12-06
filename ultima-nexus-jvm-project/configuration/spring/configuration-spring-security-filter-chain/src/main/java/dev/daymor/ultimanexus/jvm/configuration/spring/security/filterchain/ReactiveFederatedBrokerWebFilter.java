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

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Serves broker mode's public routes on the reactive stack: starting a
 * sign-in, redeeming its code, and listing the providers on offer — the peer
 * of {@link FederatedBrokerFilter}.
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerFilter
 * @since  0.9.0
 */
final class ReactiveFederatedBrokerWebFilter implements WebFilter {

    /** The path variable naming the provider. */
    private static final String REGISTRATION_ID = "registrationId";

    /** Where a sign-in starts. */
    private static final ServerWebExchangeMatcher START_ROUTE = new PathPatternParserServerWebExchangeMatcher(
        FederatedBrokerPaths.AUTHORIZE_BASE + "/{" + REGISTRATION_ID + "}", HttpMethod.GET);

    /** Where a code is redeemed. */
    private static final ServerWebExchangeMatcher TOKEN_ROUTE
        = new PathPatternParserServerWebExchangeMatcher(FederatedBrokerPaths.TOKEN, HttpMethod.POST);

    /** Where the providers on offer are listed. */
    private static final ServerWebExchangeMatcher PROVIDERS_ROUTE
        = new PathPatternParserServerWebExchangeMatcher(FederatedBrokerPaths.PROVIDERS, HttpMethod.GET);

    /** Issues and redeems codes. */
    private final ReactiveFederatedBroker broker;

    /** The registered redirect URIs. */
    private final FederatedRedirectPolicy policy;

    /** The configured providers. */
    private final ReactiveClientRegistrationRepository registrations;

    /**
     * Creates the filter.
     *
     * @param broker        Issues and redeems codes.
     * @param policy        The registered redirect URIs.
     * @param registrations The configured providers.
     */
    ReactiveFederatedBrokerWebFilter(
        final ReactiveFederatedBroker broker, final FederatedRedirectPolicy policy,
        final ReactiveClientRegistrationRepository registrations) {

        this.broker = broker;
        this.policy = policy;
        this.registrations = registrations;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        return START_ROUTE.matches(exchange).flatMap(start -> {

            if (start.isMatch()) {

                return start(exchange, String.valueOf(start.getVariables().get(REGISTRATION_ID)));
            }

            return TOKEN_ROUTE.matches(exchange).flatMap(token -> {

                if (token.isMatch()) {

                    return redeem(exchange);
                }

                return listProvidersOrPass(exchange, chain);
            });
        });
    }

    /**
     * Answers the providers on offer, or passes any other request on.
     *
     * @param  exchange The request.
     * @param  chain    The rest of the chain.
     * @return          Completion once answered or passed on.
     */
    private Mono<Void> listProvidersOrPass(final ServerWebExchange exchange, final WebFilterChain chain) {

        return PROVIDERS_ROUTE.matches(exchange).flatMap(providers -> {

            if (providers.isMatch()) {

                final List<String> offered = FederatedRegistrations.reactiveRegistrationIds(registrations);

                return BrokerReactiveExchange.json(exchange, HttpStatus.OK,
                    FederatedConnectionsResponse.providers(offered));
            }

            return chain.filter(exchange);
        });
    }

    /**
     * Keeps the client's request for the round trip and sends the browser on
     * to the provider.
     *
     * @param  exchange The start request.
     * @param  provider The registration the client named.
     * @return          Completion once answered.
     */
    private Mono<Void> start(final ServerWebExchange exchange, final String provider) {

        return registrations.findByRegistrationId(provider).hasElement().flatMap(known -> {

            final FederatedBrokerProtocol.Start decision = FederatedBrokerProtocol.start(provider,
                BrokerReactiveExchange.parametersOf(exchange.getRequest().getQueryParams()), policy, known,
                broker.offersConnect());

            return switch (decision) {

                case FederatedBrokerProtocol.Start.Refused _
                    -> BrokerReactiveExchange.status(exchange, HttpStatus.BAD_REQUEST);
                case FederatedBrokerProtocol.Start.Declined declined
                    -> BrokerReactiveExchange.redirect(exchange, declined.redirect());
                case FederatedBrokerProtocol.Start.Accepted accepted -> exchange.getSession()
                    .doOnNext(session -> session.getAttributes()
                        .put(FederatedBrokerRequest.SESSION_ATTRIBUTE, accepted.request()))
                    .then(Mono.defer(() -> BrokerReactiveExchange.redirect(exchange, toProvider(exchange, provider))));
            };
        });
    }

    /**
     * Redeems a sign-in code for the application's credential.
     *
     * @param  exchange The redemption request.
     * @return          Completion once answered.
     */
    private Mono<Void> redeem(final ServerWebExchange exchange) {

        if (!BrokerReactiveExchange.isForm(exchange)) {

            return BrokerReactiveExchange.json(exchange, HttpStatus.BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_REQUEST));
        }

        return exchange.getFormData()
            .map(form -> FederatedBrokerProtocol.redemption(BrokerReactiveExchange.parametersOf(form)))
            .flatMap(redemption -> switch (redemption) {

                case FederatedBrokerProtocol.Redemption.Invalid invalid -> BrokerReactiveExchange.json(exchange,
                    HttpStatus.BAD_REQUEST, FederatedTokenResponse.error(invalid.error()));
                case FederatedBrokerProtocol.Redemption.Valid valid -> issue(exchange, valid);
            });
    }

    /**
     * Answers a well-formed redemption with the credential, or with the
     * refusal that does not say why.
     *
     * @param  exchange   The redemption request.
     * @param  redemption The redemption.
     * @return            Completion once answered.
     */
    private
        Mono<Void> issue(final ServerWebExchange exchange, final FederatedBrokerProtocol.Redemption.Valid redemption) {

        return BrokerReactiveExchange.answer(broker.signIn(redemption),
            credential -> BrokerReactiveExchange.credential(exchange, credential),
            () -> BrokerReactiveExchange.json(exchange, HttpStatus.BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_GRANT)));
    }

    /**
     * Where Spring Security starts the provider's own authorization request.
     *
     * @param  exchange The start request.
     * @param  provider The registration.
     * @return          The path, below the context path.
     */
    private static URI toProvider(final ServerWebExchange exchange, final String provider) {

        return URI.create(exchange.getRequest().getPath().contextPath().value()
            + FederatedLoginPaths.AUTHORIZATION_BASE
            + "/"
            + provider);
    }
}
