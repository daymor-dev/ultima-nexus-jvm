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

import java.time.Instant;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;

/**
 * Writes the JSON bodies of broker mode's account routes: the providers on
 * offer, and the identities attached to the signed-in account.
 *
 * <p>
 * {@code {"providers":["google","github"]}} and
 * {@code {"connected":[{"provider":"github","subject":"583231","email":"alice@example.com",
 * "connectedAt":"2026-09-27T10:00:00Z"}]}} — an identity's address and date
 * are left out when the application kept none, and the date is ISO-8601 in
 * UTC.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BrokerJson
 * @since  0.9.0
 */
final class FederatedConnectionsResponse {

    /** Room for a short list without growing. */
    private static final int CAPACITY = 256;

    private FederatedConnectionsResponse() {

        // Not instantiable
    }

    /**
     * The providers a client may offer.
     *
     * @param  providers Their registration ids, in the order they are offered.
     * @return           The JSON document.
     */
    static String providers(final List<String> providers) {

        final StringBuilder json = new StringBuilder(CAPACITY).append('{');
        BrokerJson.name(json, "providers");
        json.append('[');

        for (int index = 0; index < providers.size(); index++) {

            separate(json, index);
            BrokerJson.string(json, providers.get(index));
        }

        return json.append("]}").toString();
    }

    /**
     * The identities attached to an account.
     *
     * @param  identities The identities, in the order the connector gave them.
     * @return            The JSON document.
     */
    static String connected(final List<ConnectedIdentity> identities) {

        final StringBuilder json = new StringBuilder(CAPACITY).append('{');
        BrokerJson.name(json, "connected");
        json.append('[');

        for (int index = 0; index < identities.size(); index++) {

            separate(json, index);
            identity(json, identities.get(index));
        }

        return json.append("]}").toString();
    }

    /**
     * Appends one identity as an object.
     *
     * @param json     The document being written.
     * @param identity The identity.
     */
    private static void identity(final StringBuilder json, final ConnectedIdentity identity) {

        json.append('{');
        BrokerJson.member(json, "provider", identity.provider());
        json.append(BrokerJson.SEPARATOR);
        BrokerJson.member(json, "subject", identity.subject());
        final String email = identity.email();

        if (email != null) {

            json.append(BrokerJson.SEPARATOR);
            BrokerJson.member(json, "email", email);
        }
        final Instant connectedAt = identity.connectedAt();

        if (connectedAt != null) {

            json.append(BrokerJson.SEPARATOR);
            BrokerJson.member(json, "connectedAt", connectedAt.toString());
        }
        json.append('}');
    }

    /**
     * Separates an array element from the one before it.
     *
     * @param json  The document being written.
     * @param index The element's position.
     */
    private static void separate(final StringBuilder json, final int index) {

        if (index > 0) {

            json.append(BrokerJson.SEPARATOR);
        }
    }
}
