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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of broker-mode federated sign-in: the installed clients
 * allowed to start one, and how long its one-time code and default token last.
 *
 * <p>
 * Broker mode is selected with {@code ultima-nexus.security.federated.mode =
 * broker}. Each client is registered by the id it sends as
 * {@code client_id}, with the redirect URIs it may receive the code on — the
 * allowlist that keeps a code from ever being sent anywhere else. Three
 * shapes are accepted, following RFC 8252:
 * </p>
 * <ul>
 * <li>A claimed {@code https} URI (an Android App Link or an iOS Universal
 * Link) — the operating system guarantees which app receives it, which makes
 * it the preferred choice on a phone. Matched exactly.</li>
 * <li>A private-use scheme in reverse-domain form,
 * {@code com.example.app:/callback}. Matched exactly.</li>
 * <li>A loopback URI naming the interface by address,
 * {@code http://127.0.0.1/callback} or {@code http://[::1]/callback}, for a
 * desktop application. Matched on any port, because the port is chosen by the
 * operating system for each attempt (RFC 8252 §7.3).</li>
 * </ul>
 *
 * <p>
 * The broker's routes are rate limited per client address when the
 * framework's rate-limit module is on the classpath — twenty requests a
 * minute by default, tuned or switched off under {@code rate-limit}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.security.federated.mode = broker
 * ultima-nexus.security.federated.broker.clients.desktop.redirect-uris = http://127.0.0.1/callback
 * ultima-nexus.security.federated.broker.clients.mobile.redirect-uris = https://app.example.com/callback
 * ultima-nexus.security.federated.broker.rate-limit.limit = 30/minute
 * }
 *
 * @param  codeLifetime  How long a one-time code may be redeemed; one minute
 *                       when unset.
 * @param  tokenLifetime How long the bearer token the framework issues by
 *                       default is valid; fifteen minutes when unset.
 * @param  clients       The installed clients, keyed by client id.
 * @param  rateLimit     How the broker's routes are rate limited; on, at
 *                       twenty requests a minute per client address, when
 *                       unset.
 * @author               Malcolm Rozé
 * @see                  FederatedBrokerConfig
 * @since                0.9.0
 */
@ConfigurationProperties(prefix = FederatedBrokerProperties.PREFIX)
public record FederatedBrokerProperties(
    Duration codeLifetime, Duration tokenLifetime, Map<String, Client> clients, RateLimit rateLimit) {

    /** The prefix the broker is configured under. */
    static final String PREFIX = "ultima-nexus.security.federated.broker";

    /** The prefix the broker's rate limit is configured under. */
    static final String RATE_LIMIT_PREFIX = PREFIX + ".rate-limit";

    /** The property prefix the sign-in mode is selected under. */
    static final String MODE_PREFIX = "ultima-nexus.security.federated";

    /** The property selecting the sign-in mode, below {@link #MODE_PREFIX}. */
    static final String MODE_NAME = "mode";

    /** The mode that ends the provider flow in a browser session. The default. */
    static final String SESSION_MODE = "session";

    /** The mode that ends the provider flow in a one-time code for an installed client. */
    static final String BROKER_MODE = "broker";

    /** How long a code lasts unless configured: long enough to redeem, too short to replay later. */
    private static final Duration DEFAULT_CODE_LIFETIME = Duration.ofMinutes(1);

    /** How long the default bearer token lasts unless configured. */
    private static final Duration DEFAULT_TOKEN_LIFETIME = Duration.ofMinutes(15);

    /** The broker's rate unless configured: enough for a person signing in, too few for a scripted guesser. */
    private static final String DEFAULT_RATE = "20/minute";

    /**
     * Applies the defaults and copies the clients to an order-preserving
     * immutable view.
     *
     * @param codeLifetime  How long a code may be redeemed, or {@code null}
     *                      for the default.
     * @param tokenLifetime How long the default token is valid, or
     *                      {@code null} for the default.
     * @param clients       The installed clients, or {@code null} for none.
     * @param rateLimit     How the broker's routes are rate limited, or
     *                      {@code null} for the default limit.
     */
    public FederatedBrokerProperties {

        if (codeLifetime == null) {

            codeLifetime = DEFAULT_CODE_LIFETIME;
        }

        if (tokenLifetime == null) {

            tokenLifetime = DEFAULT_TOKEN_LIFETIME;
        }

        if (clients == null) {

            clients = Map.of();
        } else {

            clients = Collections.unmodifiableMap(new LinkedHashMap<>(clients));
        }

        if (rateLimit == null) {

            rateLimit = new RateLimit(true, DEFAULT_RATE, 0);
        }
    }

    /**
     * The ids of the clients that are browser-based apps.
     *
     * @return The ids, in configuration order.
     */
    public Set<String> browserClientIds() {

        final Set<String> browsers = new LinkedHashSet<>();

        for (final Map.Entry<String, Client> client: clients.entrySet()) {

            if (client.getValue().kind() == ClientKind.BROWSER) {

                browsers.add(client.getKey());
            }
        }

        return Collections.unmodifiableSet(browsers);
    }

    /**
     * One client allowed to start a brokered sign-in.
     *
     * <p>
     * A {@link ClientKind#NATIVE native} client (desktop, mobile) follows RFC 8252: a loopback redirect is
     * registered by address, without a port, and matches on any port. A {@link ClientKind#BROWSER browser}
     * client (a single-page app) follows RFC 9700: its redirect URIs match exactly, port included, and plain
     * {@code http} is accepted only on {@code localhost} or a loopback address, for development.
     * </p>
     *
     * {@snippet lang=properties :
     * ultima-nexus.security.federated.broker.clients.desktop.redirect-uris = http://127.0.0.1/callback
     * ultima-nexus.security.federated.broker.clients.web.kind = browser
     * ultima-nexus.security.federated.broker.clients.web.redirect-uris = http://localhost:8081/oauth2-callback.html
     * }
     *
     * @param  redirectUris The redirect URIs the client may receive a code on.
     * @param  kind         What the client is, which decides how its redirect URIs are checked; native when unset.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Client(List<String> redirectUris, ClientKind kind) {

        /**
         * Copies the redirect URIs, treating an unset list as empty and an unset kind as native.
         *
         * @param redirectUris The redirect URIs, or {@code null} for none.
         * @param kind         What the client is, or {@code null} for a native client.
         */
        public Client {

            if (redirectUris == null) {

                redirectUris = List.of();
            } else {

                redirectUris = List.copyOf(redirectUris);
            }

            if (kind == null) {

                kind = ClientKind.NATIVE;
            }
        }
    }

    /**
     * How the broker's routes are rate limited.
     *
     * <p>
     * Every broker route is counted per client address, under the rate-limit
     * module's trusted-proxy rule: a start opens a browser session and a
     * redemption may create an account, so both are worth bounding for anyone
     * who has not signed in yet. Applied only when that module is on the
     * classpath. A route named {@code federated-broker} declared under
     * {@code ultima-nexus.rate-limit.routes} replaces this one.
     * </p>
     *
     * {@snippet lang=properties :
     * ultima-nexus.security.federated.broker.rate-limit.limit = 30/minute
     * ultima-nexus.security.federated.broker.rate-limit.burst = 10
     * # or, to leave the broker routes unlimited:
     * ultima-nexus.security.federated.broker.rate-limit.enabled = false
     * }
     *
     * @param  enabled Whether the broker's routes are limited; on by default.
     * @param  limit   The rate, as {@code <count>/<window>}; twenty a minute
     *                 by default.
     * @param  burst   Extra requests above the rate a client may make at once;
     *                 none by default.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record RateLimit(
        @DefaultValue("true") boolean enabled, @DefaultValue(DEFAULT_RATE) String limit,
        @DefaultValue("0") int burst) {}

    /**
     * What a broker client is, which decides the rules its redirect URIs follow.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum ClientKind {

        /** An installed app: RFC 8252, a loopback redirect matching on any port. */
        NATIVE,

        /** A browser-based app: RFC 9700 exact matching, plain http only on localhost or loopback. */
        BROWSER
    }
}
