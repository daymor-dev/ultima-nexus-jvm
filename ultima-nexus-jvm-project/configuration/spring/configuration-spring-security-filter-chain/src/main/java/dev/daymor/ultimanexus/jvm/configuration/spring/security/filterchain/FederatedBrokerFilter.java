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
import java.net.URI;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

/**
 * Serves broker mode's public routes on the servlet stack: starting a
 * sign-in, redeeming its code, and listing the providers on offer.
 *
 * <p>
 * A filter in the security chain rather than a controller, like Spring
 * Security's own OAuth routes: it answers before the API prefix, message
 * converters or anti-forgery protection apply. The redemption carries no
 * cookie — the code and its verifier are the whole proof — so there is no
 * session a forged request could ride on.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBrokerWebFilter
 * @since  0.9.0
 */
final class FederatedBrokerFilter extends OncePerRequestFilter {

    /** The path variable naming the provider. */
    private static final String REGISTRATION_ID = "registrationId";

    /** Where a sign-in starts. */
    private static final RequestMatcher START_ROUTE = PathPatternRequestMatcher.pathPattern(HttpMethod.GET,
        FederatedBrokerPaths.AUTHORIZE_BASE + "/{" + REGISTRATION_ID + "}");

    /** Where a code is redeemed. */
    private static final RequestMatcher TOKEN_ROUTE
        = PathPatternRequestMatcher.pathPattern(HttpMethod.POST, FederatedBrokerPaths.TOKEN);

    /** Where the providers on offer are listed. */
    private static final RequestMatcher PROVIDERS_ROUTE
        = PathPatternRequestMatcher.pathPattern(HttpMethod.GET, FederatedBrokerPaths.PROVIDERS);

    /** Issues and redeems codes. */
    private final FederatedBroker broker;

    /** The registered redirect URIs. */
    private final FederatedRedirectPolicy policy;

    /** The configured providers. */
    private final ClientRegistrationRepository registrations;

    /**
     * Creates the filter.
     *
     * @param broker        Issues and redeems codes.
     * @param policy        The registered redirect URIs.
     * @param registrations The configured providers.
     */
    FederatedBrokerFilter(
        final FederatedBroker broker, final FederatedRedirectPolicy policy,
        final ClientRegistrationRepository registrations) {

        super();
        this.broker = broker;
        this.policy = policy;
        this.registrations = registrations;
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
        throws ServletException, IOException {

        final RequestMatcher.MatchResult start = START_ROUTE.matcher(request);

        if (start.isMatch()) {

            start(request, response, start.getVariables().get(REGISTRATION_ID));
        } else if (TOKEN_ROUTE.matches(request)) {

            redeem(request, response);
        } else if (PROVIDERS_ROUTE.matches(request)) {

            BrokerServletExchange.json(response, HttpServletResponse.SC_OK,
                FederatedConnectionsResponse.providers(FederatedRegistrations.registrationIds(registrations)));
        } else {

            chain.doFilter(request, response);
        }
    }

    /**
     * Keeps the client's request for the round trip and sends the browser on
     * to the provider.
     *
     * @param request  The start request.
     * @param response The response.
     * @param provider The registration the client named.
     */
    private void start(final HttpServletRequest request, final HttpServletResponse response, final String provider) {

        final FederatedBrokerProtocol.Start decision
            = FederatedBrokerProtocol.start(provider, BrokerServletExchange.parametersOf(request), policy,
                registrations.findByRegistrationId(provider) != null, broker.offersConnect());

        switch (decision) {

            case FederatedBrokerProtocol.Start.Refused _
                -> BrokerServletExchange.status(response, HttpServletResponse.SC_BAD_REQUEST);
            case FederatedBrokerProtocol.Start.Declined declined
                -> BrokerServletExchange.redirect(response, declined.redirect());
            case FederatedBrokerProtocol.Start.Accepted accepted -> {

                request.getSession().setAttribute(FederatedBrokerRequest.SESSION_ATTRIBUTE, accepted.request());
                BrokerServletExchange.redirect(response,
                    URI.create(request.getContextPath() + FederatedLoginPaths.AUTHORIZATION_BASE + "/" + provider));
            }
        }
    }

    /**
     * Redeems a sign-in code for the application's credential.
     *
     * @param  request     The redemption request.
     * @param  response    The response.
     * @throws IOException When the answer cannot be written.
     */
    private void redeem(final HttpServletRequest request, final HttpServletResponse response) throws IOException {

        if (!BrokerServletExchange.isForm(request)) {

            BrokerServletExchange.json(response, HttpServletResponse.SC_BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_REQUEST));

            return;
        }

        switch (FederatedBrokerProtocol.redemption(BrokerServletExchange.parametersOf(request))) {

            case FederatedBrokerProtocol.Redemption.Invalid invalid -> BrokerServletExchange.json(response,
                HttpServletResponse.SC_BAD_REQUEST, FederatedTokenResponse.error(invalid.error()));
            case FederatedBrokerProtocol.Redemption.Valid valid -> answer(response, broker.signIn(valid));
        }
    }

    /**
     * Answers a redemption with the credential, or with the refusal that
     * does not say why.
     *
     * @param  response    The response.
     * @param  credential  The credential, or {@code null} when refused.
     * @throws IOException When the answer cannot be written.
     */
    private static void answer(final HttpServletResponse response, final @Nullable FederatedCredential credential)
        throws IOException {

        if (credential == null) {

            BrokerServletExchange.json(response, HttpServletResponse.SC_BAD_REQUEST,
                FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_GRANT));
        } else {

            BrokerServletExchange.credential(response, credential);
        }
    }
}
