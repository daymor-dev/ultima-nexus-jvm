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

import java.time.Duration;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

/**
 * Writes the JSON bodies the redemption endpoints answer with: an OAuth 2.0
 * token response (RFC 6749 §5.1) or error response (§5.2).
 *
 * @author Malcolm Rozé
 * @see    BrokerJson
 * @since  0.9.0
 */
final class FederatedTokenResponse {

    /** The media type every broker document is served as. */
    static final String CONTENT_TYPE = "application/json;charset=UTF-8";

    /** Room for a token response without growing: a signed token plus a few short members. */
    private static final int TOKEN_CAPACITY = 1024;

    /** Room for an error response without growing. */
    private static final int ERROR_CAPACITY = 48;

    private FederatedTokenResponse() {

        // Not instantiable
    }

    /**
     * The token response for a credential.
     *
     * @param  credential The credential issued.
     * @return            The JSON document.
     */
    static String of(final FederatedCredential credential) {

        final StringBuilder json = new StringBuilder(TOKEN_CAPACITY).append('{');
        BrokerJson.member(json, "access_token", credential.accessToken());
        json.append(BrokerJson.SEPARATOR);
        BrokerJson.member(json, "token_type", credential.tokenType());
        final Duration expiresIn = credential.expiresIn();

        if (expiresIn != null) {

            json.append(BrokerJson.SEPARATOR);
            BrokerJson.name(json, "expires_in");
            json.append(expiresIn.toSeconds());
        }
        final String refreshToken = credential.refreshToken();

        if (refreshToken != null) {

            json.append(BrokerJson.SEPARATOR);
            BrokerJson.member(json, "refresh_token", refreshToken);
        }

        for (final Map.Entry<String, String> extra: credential.additionalParameters().entrySet()) {

            json.append(BrokerJson.SEPARATOR);
            BrokerJson.member(json, extra.getKey(), extra.getValue());
        }

        return json.append('}').toString();
    }

    /**
     * The error response for an OAuth error code.
     *
     * @param  error The error code.
     * @return       The JSON document.
     */
    static String error(final String error) {

        final StringBuilder json = new StringBuilder(ERROR_CAPACITY).append('{');
        BrokerJson.member(json, "error", error);

        return json.append('}').toString();
    }
}
