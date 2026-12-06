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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.time.Instant;
import java.util.Objects;

/**
 * A provider sign-in waiting to be redeemed by the installed client that
 * started it.
 *
 * <p>
 * In broker mode the provider's callback ends in no session. What the provider
 * vouched for is kept here, behind a one-time code the client receives on its
 * redirect URI, together with everything the redemption must match: the
 * client, the exact redirect URI, the PKCE challenge and the intent. No
 * account is looked up, created or linked until a client proves it holds the
 * verifier for {@link #codeChallenge()} — so a code intercepted on its way to
 * the client opens nothing.
 * </p>
 *
 * {@snippet :
 *
 * FederatedHandoff handoff = new FederatedHandoff(identity, FederatedIntent.SIGN_IN, "desktop",
 *     "http://127.0.0.1:53817/callback", challenge, Instant.now().plusSeconds(60));
 *
 * boolean spent = handoff.isExpiredAt(Instant.now());
 * }
 *
 * @param  identity      Who the provider vouched for.
 * @param  intent        What the client started the round trip for.
 * @param  clientId      The client the code was issued to; only it may
 *                       redeem the code.
 * @param  redirectUri   The exact redirect URI the code was sent to, which
 *                       the redemption must repeat.
 * @param  codeChallenge The client's S256 PKCE challenge.
 * @param  expiresAt     The instant after which the code is refused.
 * @author               Malcolm Rozé
 * @see                  FederatedHandoffStore
 * @see                  FederatedBrokerHook
 * @since                0.9.0
 */
public record FederatedHandoff(
    FederatedIdentity identity, FederatedIntent intent, String clientId, String redirectUri, String codeChallenge,
    Instant expiresAt) {

    /**
     * Canonical constructor rejecting a hand-off that could not be matched
     * against a redemption.
     *
     * @param  identity                 Who the provider vouched for.
     * @param  intent                   What the round trip was for.
     * @param  clientId                 The client the code was issued to.
     * @param  redirectUri              The redirect URI the code was sent to.
     * @param  codeChallenge            The client's PKCE challenge.
     * @param  expiresAt                When the code stops being accepted.
     * @throws IllegalArgumentException When the client, the redirect URI or
     *                                  the challenge is blank.
     */
    public FederatedHandoff {

        Objects.requireNonNull(identity, "identity");
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(expiresAt, "expiresAt");
        requireText(clientId, "clientId");
        requireText(redirectUri, "redirectUri");
        requireText(codeChallenge, "codeChallenge");
    }

    /**
     * Whether the code has stopped being accepted at the given instant.
     *
     * {@snippet :
     *
     * if (handoff.isExpiredAt(clock.instant())) {
     *
     *     return null; // Refused exactly like an unknown code.
     * }
     * }
     *
     * @param  now The instant of the redemption.
     * @return     {@code true} from {@link #expiresAt()} onwards.
     */
    public boolean isExpiredAt(final Instant now) {

        return !now.isBefore(expiresAt);
    }

    /**
     * Rejects a missing or blank component.
     *
     * @param  value                    The component's value.
     * @param  name                     The component's name, for the message.
     * @throws IllegalArgumentException When the value is blank.
     */
    private static void requireText(final String value, final String name) {

        Objects.requireNonNull(value, name);

        if (value.isBlank()) {

            throw new IllegalArgumentException("A federated hand-off needs its " + name + ".");
        }
    }
}
