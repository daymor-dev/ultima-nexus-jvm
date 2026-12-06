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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

/**
 * Shared values for the broker-mode tests: one desktop client, one mobile
 * client, and the worked PKCE example of RFC 7636 Appendix B.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedBrokerFixtures {

    /** The desktop client's id. */
    static final String DESKTOP = "desktop";

    /** The mobile client's id. */
    static final String MOBILE = "mobile";

    /** The desktop client's loopback registration, matched on any port. */
    static final String LOOPBACK_REGISTRATION = "http://127.0.0.1/callback";

    /** A redirect the desktop client actually listens on. */
    static final String LOOPBACK_REDIRECT = "http://127.0.0.1:53817/callback";

    /** The mobile client's private-use scheme redirect. */
    static final String APP_REDIRECT = "com.example.notes:/callback";

    /** The RFC 7636 Appendix B verifier. */
    static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

    /** The RFC 7636 Appendix B challenge of {@link #VERIFIER}. */
    static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    /** A {@code state} a client sends. */
    static final String STATE = "af0ifjsldkj-state-value";

    /** The instant every fixed clock reads. */
    static final Instant NOW = Instant.parse("2026-09-27T10:00:00Z");

    /** How long a code lasts in the tests. */
    static final Duration CODE_LIFETIME = Duration.ofMinutes(1);

    /** How long the framework's default token lasts in the tests. */
    static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);

    /** Who the provider vouched for. */
    static final FederatedIdentity IDENTITY = new FederatedIdentity(FederatedLoginFixtures.GOOGLE,
        FederatedLoginFixtures.GOOGLE_SUBJECT, "alice@example.com", true, "Alice", Map.of());

    private FederatedBrokerFixtures() {

        // Not instantiable
    }

    /**
     * A clock fixed at {@link #NOW}.
     *
     * @return The clock.
     */
    static Clock fixedClock() {

        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    /**
     * The broker configuration with the desktop and mobile clients.
     *
     * @return The properties.
     */
    static FederatedBrokerProperties properties() {

        final Map<String, FederatedBrokerProperties.Client> clients = new LinkedHashMap<>();
        clients.put(DESKTOP, new FederatedBrokerProperties.Client(List.of(LOOPBACK_REGISTRATION), null));
        clients.put(MOBILE, new FederatedBrokerProperties.Client(List.of(APP_REDIRECT), null));

        return new FederatedBrokerProperties(CODE_LIFETIME, TOKEN_LIFETIME, clients, null);
    }

    /**
     * A pending sign-in request from the desktop client.
     *
     * @return The request.
     */
    static FederatedBrokerRequest desktopRequest() {

        return new FederatedBrokerRequest(FederatedLoginFixtures.GOOGLE, FederatedIntent.SIGN_IN, DESKTOP,
            LOOPBACK_REDIRECT, STATE, CHALLENGE);
    }

    /**
     * A well-formed redemption by the desktop client.
     *
     * @param  code     The code presented.
     * @param  verifier The verifier presented.
     * @return          The redemption.
     */
    static FederatedBrokerProtocol.Redemption.Valid redemption(final String code, final String verifier) {

        return new FederatedBrokerProtocol.Redemption.Valid(code, DESKTOP, LOOPBACK_REDIRECT, verifier);
    }

    /**
     * Parameters read from a map, as a request carries them.
     *
     * @param  values The parameters, each sent once.
     * @return        The parameters.
     */
    static FederatedBrokerProtocol.Parameters parameters(final Map<String, String> values) {

        return name -> {

            final String value = values.get(name);

            if (value == null) {

                return List.of();
            }

            return List.of(value);
        };
    }

    /**
     * The start parameters a well-behaved desktop client sends.
     *
     * @return The parameters, in a mutable order-preserving map.
     */
    static Map<String, String> startParameters() {

        final Map<String, String> values = new LinkedHashMap<>();
        values.put(FederatedBrokerProtocol.CLIENT_ID, DESKTOP);
        values.put(FederatedBrokerProtocol.REDIRECT_URI, LOOPBACK_REDIRECT);
        values.put(FederatedBrokerProtocol.STATE, STATE);
        values.put(FederatedBrokerProtocol.CODE_CHALLENGE, CHALLENGE);
        values.put(FederatedBrokerProtocol.CODE_CHALLENGE_METHOD, ProofKey.S256);

        return values;
    }
}
