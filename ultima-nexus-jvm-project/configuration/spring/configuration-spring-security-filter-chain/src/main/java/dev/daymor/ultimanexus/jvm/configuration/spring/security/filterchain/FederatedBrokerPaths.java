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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;

/**
 * The routes broker-mode federated sign-in occupies, at the application root.
 *
 * <p>
 * Next to Spring Security's own {@code /oauth2/**} routes and never below the
 * API prefix: an installed client opens the start route in the system
 * browser, where no API prefix is known, and the others are endpoints a
 * client library addresses by a fixed path.
 * </p>
 * <ul>
 * <li>{@link #AUTHORIZE_BASE}{@code /{registrationId}} — opened in the system
 * browser to start a sign-in; it redirects to the provider.</li>
 * <li>{@link #TOKEN} — the client redeems its one-time code there with its
 * PKCE verifier and receives the application's credential.</li>
 * <li>{@link #PROVIDERS} — lists the providers a client may draw buttons
 * for; open to anyone.</li>
 * <li>{@link #CONNECT} — a signed-in client redeems a code there to attach the
 * provider to its account.</li>
 * <li>{@link #CONNECTED} — a signed-in client lists the identities attached to
 * its account, and removes one with {@code DELETE}
 * {@link #CONNECTED}{@code /{registrationId}}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // GET /oauth2/broker/authorize/google?client_id=desktop&redirect_uri=...&state=...&code_challenge=...
 * String start = FederatedBrokerPaths.AUTHORIZE_BASE + "/google";
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerConfig
 * @since  0.9.0
 */
public final class FederatedBrokerPaths {

    /** The root every broker route sits below. */
    public static final String BASE = "/oauth2/broker";

    /** A path pattern matching every broker route. */
    public static final String ALL = BASE + "/**";

    /** Where an installed client starts a sign-in, with the provider in the last segment. */
    public static final String AUTHORIZE_BASE = BASE + "/authorize";

    /** Where an installed client redeems its one-time code for the application's credential. */
    public static final String TOKEN = BASE + "/token";

    /** Where a signed-in client redeems a one-time code to attach the provider to its account. */
    public static final String CONNECT = BASE + "/connect";

    /** Where any client reads the providers on offer. */
    public static final String PROVIDERS = BASE + "/providers";

    /**
     * Where a signed-in client lists the identities attached to its account,
     * and — with the provider in a last segment — removes one.
     */
    public static final String CONNECTED = BASE + "/connected";

    private FederatedBrokerPaths() {

        // Not instantiable
    }

    /**
     * The contribution opening the start, redemption and provider-list routes
     * at the application root.
     *
     * <p>
     * The connect and connected routes stay closed: they serve a caller who
     * is already signed in, and the chain must authenticate it first.
     * </p>
     *
     * {@snippet :
     *
     * @Bean
     * PublicEndpointContribution brokerRoutesArePublic() {
     *
     *     return FederatedBrokerPaths.publicEndpoints();
     * }
     * }
     *
     * @return The contribution opening the public broker routes.
     */
    public static PublicEndpointContribution publicEndpoints() {

        return PublicEndpointContribution.atApplicationRoot(List.of(AUTHORIZE_BASE + "/*", TOKEN, PROVIDERS));
    }
}
