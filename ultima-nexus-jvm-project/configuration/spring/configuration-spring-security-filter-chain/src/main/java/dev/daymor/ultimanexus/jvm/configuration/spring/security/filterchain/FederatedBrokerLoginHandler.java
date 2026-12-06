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

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * Ends a brokered sign-in's provider round trip on the servlet stack: in a
 * one-time code on the client's redirect URI rather than in a session.
 *
 * <p>
 * On success, what the provider vouched for is kept behind a new code and the
 * browser is sent to the redirect URI the client registered, with the code and
 * the client's {@code state}. On failure the same redirect URI receives the
 * OAuth error instead, so the client stops waiting and can tell the person. In
 * both cases the browser's session ends here: it carried the round trip, and
 * the browser must be left holding nothing of this application's.
 * </p>
 *
 * <p>
 * A callback with no pending request — the provider's redirect replayed, or a
 * sign-in the browser started directly at {@code /oauth2/authorization} — has
 * nowhere legitimate to be sent, and is answered {@code 400}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBrokerLoginHandler
 * @since  0.9.0
 */
final class FederatedBrokerLoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    /** Issues the one-time code. */
    private final FederatedBroker broker;

    /** The configured providers. */
    private final ClientRegistrationRepository registrations;

    /**
     * Creates the handler.
     *
     * @param broker        Issues the one-time code.
     * @param registrations The configured providers.
     */
    FederatedBrokerLoginHandler(final FederatedBroker broker, final ClientRegistrationRepository registrations) {

        this.broker = broker;
        this.registrations = registrations;
    }

    @Override
    public void onAuthenticationSuccess(
        final HttpServletRequest request, final HttpServletResponse response, final Authentication authentication) {

        final FederatedBrokerRequest pending = BrokerServletExchange.takePending(request);
        SecurityContextHolder.clearContext();

        if (pending == null) {

            BrokerServletExchange.status(response, HttpServletResponse.SC_BAD_REQUEST);

            return;
        }
        final URI target = handOff(pending, authentication);

        if (target == null) {

            BrokerServletExchange.status(response, HttpServletResponse.SC_BAD_REQUEST);
        } else {

            BrokerServletExchange.redirect(response, target);
        }
    }

    // The client is waiting on its redirect URI for either a code or an error; a failure that escaped as an
    // error page would leave it waiting until it gives up. The framework's own hand-off failures (a claim the
    // identity cannot be built from, a full hand-off store) are IllegalStateException.
    private @Nullable URI handOff(final FederatedBrokerRequest pending, final Authentication authentication) {

        try {

            final FederatedIdentity identity = vouchedFor(pending, authentication);

            if (identity == null) {

                return null;
            }

            return pending.codeRedirect(broker.issue(pending, identity));
        } catch (final IllegalStateException failure) {

            FederatedBrokerRefusals.handOffFailed(pending.provider(), failure);

            return pending.errorRedirect(FederatedBrokerProtocol.SERVER_ERROR);
        }
    }

    @Override
    public void onAuthenticationFailure(
        final HttpServletRequest request, final HttpServletResponse response, final AuthenticationException failure) {

        final FederatedBrokerRequest pending = BrokerServletExchange.takePending(request);

        if (pending == null) {

            BrokerServletExchange.status(response, HttpServletResponse.SC_BAD_REQUEST);
        } else {

            final String error = FederatedBrokerCallback.errorCodeOf(failure);

            BrokerServletExchange.redirect(response, pending.errorRedirect(error));
        }
    }

    /**
     * Who the provider vouched for, when the callback answers the pending
     * request.
     *
     * @param  pending        The pending request.
     * @param  authentication What the provider authenticated.
     * @return                The identity, or {@code null} when the callback
     *                        came from another provider.
     */
    private @Nullable
        FederatedIdentity vouchedFor(final FederatedBrokerRequest pending, final Authentication authentication) {

        final OAuth2AuthenticationToken token = FederatedBrokerCallback.tokenAnswering(pending, authentication);

        if (token == null) {

            return null;
        }
        final ClientRegistration registration = registrations.findByRegistrationId(pending.provider());

        if (registration == null) {

            return null;
        }

        return FederatedBrokerCallback.identityOf(registration, token);
    }
}
