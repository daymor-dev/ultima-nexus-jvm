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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * The stack-neutral decisions taken when a brokered sign-in's provider round
 * trip returns: whether the callback answers the pending request, who the
 * provider vouched for, and which OAuth error a failure is reported with.
 *
 * <p>
 * Shared by {@link FederatedBrokerLoginHandler} and
 * {@link ReactiveFederatedBrokerLoginHandler}, so both stacks decide alike.
 * It names no servlet type on purpose: a WebFlux application has no servlet
 * API on its class path, and a reactive handler that reached these decisions
 * through the servlet handler would fail to load it on the event loop.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedBrokerCallback {

    private FederatedBrokerCallback() {

        // Not instantiable
    }

    /**
     * The provider's authentication, when it answers the pending request.
     *
     * {@snippet :
     *
     * OAuth2AuthenticationToken token = FederatedBrokerCallback.tokenAnswering(pending, authentication);
     * }
     *
     * @param  pending        The pending client request.
     * @param  authentication What the provider authenticated.
     * @return                The token, or {@code null} when it came from
     *                        another provider.
     */
    static @Nullable OAuth2AuthenticationToken tokenAnswering(
        final FederatedBrokerRequest pending, final Authentication authentication) {

        if (authentication instanceof final OAuth2AuthenticationToken token
            && pending.provider().equals(token.getAuthorizedClientRegistrationId())) {

            return token;
        }

        return null;
    }

    /**
     * Who the provider vouched for.
     *
     * {@snippet :
     *
     * FederatedIdentity identity = FederatedBrokerCallback.identityOf(registration, token);
     * }
     *
     * @param  registration The registration the person signed in through.
     * @param  token        What the provider authenticated.
     * @return              The identity.
     */
    static FederatedIdentity identityOf(final ClientRegistration registration, final OAuth2AuthenticationToken token) {

        return FederatedIdentityFactory.from(registration.getRegistrationId(),
            FederatedRegistrations.subjectClaimOf(registration), token.getPrincipal().getAttributes());
    }

    /**
     * The OAuth error a failed round trip is reported to the client with.
     *
     * <p>
     * Only a refusal by the person is named: anything else — a forged
     * {@code state}, a code the provider would not exchange — is a server-side
     * concern the client can do nothing about but retry.
     * </p>
     *
     * {@snippet :
     *
     * String error = FederatedBrokerCallback.errorCodeOf(failure);
     * }
     *
     * @param  failure Why the round trip failed.
     * @return         {@code access_denied} or {@code server_error}.
     */
    static String errorCodeOf(final AuthenticationException failure) {

        if (failure instanceof final OAuth2AuthenticationException oauth
            && FederatedBrokerProtocol.ACCESS_DENIED.equals(oauth.getError().getErrorCode())) {

            return FederatedBrokerProtocol.ACCESS_DENIED;
        }

        return FederatedBrokerProtocol.SERVER_ERROR;
    }
}
