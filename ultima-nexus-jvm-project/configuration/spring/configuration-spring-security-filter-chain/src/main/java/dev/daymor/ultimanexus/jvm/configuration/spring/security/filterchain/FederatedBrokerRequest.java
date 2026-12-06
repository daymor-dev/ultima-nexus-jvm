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

import java.io.Serial;
import java.io.Serializable;
import java.net.URI;
import java.time.Instant;

import org.springframework.web.util.UriComponentsBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

/**
 * What an installed client asked for when it started a brokered sign-in,
 * kept in the browser's session for the round trip to the provider.
 *
 * <p>
 * Only in the session of the system browser that went to the provider, and
 * only until the provider's callback: the callback turns it into a
 * {@link FederatedHandoff} behind a one-time code and ends the session.
 * </p>
 *
 * @param  provider      The registration the sign-in goes through.
 * @param  intent        What the client started it for.
 * @param  clientId      The client that started it.
 * @param  redirectUri   Where the code or the error is sent; already
 *                       allowed for the client.
 * @param  state         The client's {@code state}, echoed back verbatim.
 * @param  codeChallenge The client's S256 challenge.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record FederatedBrokerRequest(
    String provider, FederatedIntent intent, String clientId, String redirectUri, String state, String codeChallenge)
    implements Serializable {

    /** The session attribute the pending request is kept under. */
    static final String SESSION_ATTRIBUTE = FederatedBrokerRequest.class.getName();

    /** The redirect parameter carrying the one-time code. */
    static final String CODE_PARAMETER = "code";

    /** The redirect parameter echoing the client's {@code state}. */
    static final String STATE_PARAMETER = "state";

    /** The redirect parameter carrying an OAuth error code. */
    static final String ERROR_PARAMETER = "error";

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * The hand-off the code will redeem.
     *
     * @param  identity  Who the provider vouched for.
     * @param  expiresAt When the code stops being accepted.
     * @return           The hand-off.
     */
    FederatedHandoff handoffFor(final FederatedIdentity identity, final Instant expiresAt) {

        return new FederatedHandoff(identity, intent, clientId, redirectUri, codeChallenge, expiresAt);
    }

    /**
     * Where the browser is sent with the one-time code.
     *
     * @param  code The one-time code.
     * @return      The redirect URI carrying the code and the {@code state}.
     */
    URI codeRedirect(final String code) {

        return redirect(redirectUri, CODE_PARAMETER, code, state);
    }

    /**
     * Where the browser is sent when the sign-in did not complete.
     *
     * @param  error The OAuth error code (RFC 6749 §4.1.2.1).
     * @return       The redirect URI carrying the error and the
     *               {@code state}.
     */
    URI errorRedirect(final String error) {

        return redirect(redirectUri, ERROR_PARAMETER, error, state);
    }

    /**
     * A validated redirect URI with one result parameter and the
     * {@code state}.
     *
     * @param  redirectUri The redirect URI, already allowed for the client.
     * @param  name        The result parameter's name.
     * @param  value       Its value, made only of unreserved characters.
     * @param  state       The client's {@code state}, made only of
     *                     unreserved characters.
     * @return             The redirect.
     */
    static URI redirect(final String redirectUri, final String name, final String value, final String state) {

        return UriComponentsBuilder.fromUriString(redirectUri)
            .queryParam(name, value)
            .queryParam(STATE_PARAMETER, state)
            .build(true)
            .toUri();
    }
}
