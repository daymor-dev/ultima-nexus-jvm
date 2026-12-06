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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;

/**
 * Serves broker mode's signed-in routes on the servlet stack: a signed-in
 * client redeems a code to attach the provider to its own account, lists the
 * identities attached to it, and removes one.
 *
 * <p>
 * Placed after the chain's authorization, so the caller is authenticated the
 * same way as for any other API call — by the bearer token it already holds —
 * and the account every route acts on is the authentication's name, never
 * anything the request says.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBrokerConnectWebFilter
 * @since  0.9.0
 */
final class FederatedBrokerConnectFilter extends OncePerRequestFilter {

    /** The path variable naming the provider to remove. */
    private static final String REGISTRATION_ID = "registrationId";

    /** Where a connect code is redeemed. */
    private static final RequestMatcher CONNECT_ROUTE
        = PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FederatedBrokerPaths.CONNECT);

    /** Where the attached identities are listed. */
    private static final RequestMatcher CONNECTED_ROUTE
        = PathPatternRequestMatcher.pathPattern(HttpMethod.GET, FederatedBrokerPaths.CONNECTED);

    /** Where an attached identity is removed. */
    private static final RequestMatcher DISCONNECT_ROUTE = PathPatternRequestMatcher.pathPattern(HttpMethod.DELETE,
        FederatedBrokerPaths.CONNECTED + "/{" + REGISTRATION_ID + "}");

    /** Tells a real authentication from an anonymous one. */
    private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

    /** Issues and redeems codes, and reaches the connector. */
    private final FederatedBroker broker;

    /**
     * Creates the filter.
     *
     * @param broker Issues and redeems codes, and reaches the connector.
     */
    FederatedBrokerConnectFilter(final FederatedBroker broker) {

        super();
        this.broker = broker;
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
        throws ServletException, IOException {

        final RequestMatcher.MatchResult disconnect = DISCONNECT_ROUTE.matcher(request);

        if (CONNECT_ROUTE.matches(request)) {

            final String accountId = signedInCaller(response);

            if (accountId != null) {

                redeemFor(request, response, accountId);
            }
        } else if (CONNECTED_ROUTE.matches(request)) {

            final String accountId = signedInCaller(response);

            if (accountId != null) {

                BrokerServletExchange.json(response, HttpServletResponse.SC_OK,
                    FederatedConnectionsResponse.connected(broker.connected(accountId)));
            }
        } else if (disconnect.isMatch()) {

            final String accountId = signedInCaller(response);

            if (accountId != null) {

                BrokerServletExchange.status(response,
                    statusOf(broker.disconnect(accountId, disconnect.getVariables().get(REGISTRATION_ID))));
            }
        } else {

            chain.doFilter(request, response);
        }
    }

    /**
     * The signed-in account, or {@code null} once a caller who is not signed
     * in has been answered {@code 401}.
     *
     * @param  response The response.
     * @return          The authentication's name, or {@code null}.
     */
    private static @Nullable String signedInCaller(final HttpServletResponse response) {

        final Authentication caller = SecurityContextHolder.getContext().getAuthentication();

        if (TRUST.isAuthenticated(caller)) {

            return caller.getName();
        }
        BrokerServletExchange.status(response, HttpServletResponse.SC_UNAUTHORIZED);

        return null;
    }

    /**
     * Redeems the presented code for the signed-in account.
     *
     * @param  request     The connect request.
     * @param  response    The response.
     * @param  accountId   The signed-in account.
     * @throws IOException When the answer cannot be written.
     */
    private void redeemFor(final HttpServletRequest request, final HttpServletResponse response, final String accountId)
        throws IOException {

        if (BrokerServletExchange.isForm(request)) {

            switch (FederatedBrokerProtocol.redemption(BrokerServletExchange.parametersOf(request))) {

                case FederatedBrokerProtocol.Redemption.Invalid invalid -> BrokerServletExchange.json(response,
                    HttpServletResponse.SC_BAD_REQUEST, FederatedTokenResponse.error(invalid.error()));
                case FederatedBrokerProtocol.Redemption.Valid valid
                    -> BrokerServletExchange.status(response, statusOf(broker.connect(accountId, valid)));
            }
        } else {

            BrokerServletExchange.json(response, HttpServletResponse.SC_BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_REQUEST));
        }
    }

    /**
     * The status a connect outcome is answered with.
     *
     * @param  outcome The outcome.
     * @return         {@code 204}, {@code 409} or {@code 400}.
     */
    static int statusOf(final FederatedConnectOutcome outcome) {

        return switch (outcome) {

            case CONNECTED -> HttpServletResponse.SC_NO_CONTENT;
            case TAKEN -> HttpServletResponse.SC_CONFLICT;
            case REFUSED -> HttpServletResponse.SC_BAD_REQUEST;
        };
    }

    /**
     * The status a disconnect outcome is answered with.
     *
     * @param  outcome The outcome.
     * @return         {@code 204}, {@code 404} or {@code 409}.
     */
    static int statusOf(final FederatedDisconnectOutcome outcome) {

        return switch (outcome) {

            case DISCONNECTED -> HttpServletResponse.SC_NO_CONTENT;
            case NOT_CONNECTED -> HttpServletResponse.SC_NOT_FOUND;
            case REFUSED -> HttpServletResponse.SC_CONFLICT;
        };
    }
}
