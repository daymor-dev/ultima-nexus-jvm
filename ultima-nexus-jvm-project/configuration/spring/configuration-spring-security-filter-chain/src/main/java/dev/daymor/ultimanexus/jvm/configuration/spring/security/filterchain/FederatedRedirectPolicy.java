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

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Decides whether a redirect URI may receive a one-time code for a client,
 * following RFC 8252 for a native client and RFC 9700 for a browser client.
 *
 * <p>
 * Built once from the registered clients, and refuses at startup any
 * registration RFC 8252 advises against, so a mistake surfaces as a failed
 * boot rather than as a code sent somewhere it should not go: a loopback URI
 * naming {@code localhost} (§8.3 — the name can resolve to something that is
 * not the loopback interface), plain {@code http} on anything but the loopback
 * interface, and a private-use scheme that is not in reverse-domain form
 * (§7.1).
 * </p>
 *
 * <p>
 * A native client's loopback registration matches its URI on any port (§7.3);
 * everything else matches exactly, character for character. Nothing is matched
 * by prefix, and a URI carrying a fragment never matches.
 * </p>
 *
 * <p>
 * A browser client — a single-page app — has no loopback listener whose port
 * the operating system picks, so every one of its registrations matches
 * exactly, port included (RFC 9700 §2.1). It registers {@code https} URIs, and
 * plain {@code http} only on {@code localhost} or a loopback address: the
 * origin a single-page app is developed on, which the browser itself treats as
 * a secure context. A private-use scheme is refused, since a browser cannot
 * receive one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedRedirectPolicy {

    /** The longest redirect URI accepted, so a stored hand-off stays bounded. */
    static final int MAX_LENGTH = 512;

    /** The only scheme a loopback redirect uses. */
    private static final String LOOPBACK_SCHEME = "http";

    /** The host name a browser client may use plain http on, for development. */
    private static final String LOCALHOST = "localhost";

    /** The scheme of a claimed redirect. */
    private static final String CLAIMED_SCHEME = "https";

    /** Opens an IPv6 literal in a URI host. */
    private static final String IPV6_OPEN = "[";

    /** Closes an IPv6 literal in a URI host. */
    private static final String IPV6_CLOSE = "]";

    /** What a URI reports when it names no port. */
    private static final int NO_PORT = -1;

    /** Opens every startup failure, naming the client. */
    private static final String CLIENT_PREFIX = "The federated broker client '";

    /** What a reverse-domain scheme must contain. */
    private static final char DOMAIN_SEPARATOR = '.';

    /** The registered redirects of each client. */
    private final Map<String, List<Registered>> clients;

    /**
     * Validates and indexes the registered clients.
     *
     * @param  properties            The broker configuration.
     * @throws IllegalStateException When no client is registered, a client
     *                               has no redirect URI, or a redirect URI is
     *                               one RFC 8252 advises against.
     */
    FederatedRedirectPolicy(final FederatedBrokerProperties properties) {

        if (properties.clients().isEmpty()) {

            throw new IllegalStateException("Federated broker mode is selected but no client is registered under "
                + "'ultima-nexus.security.federated.broker.clients', so every sign-in would be refused.");
        }
        final Map<String, List<Registered>> indexed = new LinkedHashMap<>();

        for (final Map.Entry<String, FederatedBrokerProperties.Client> client: properties.clients().entrySet()) {

            indexed.put(client.getKey(), registered(client.getKey(), client.getValue()));
        }
        this.clients = Collections.unmodifiableMap(indexed);
    }

    /**
     * Whether the client may receive a code on the redirect URI.
     *
     * @param  clientId    The client asking.
     * @param  redirectUri The redirect URI it named.
     * @return             {@code true} when a registration of that client
     *                     matches.
     */
    boolean allows(final String clientId, final String redirectUri) {

        final List<Registered> registered = clients.get(clientId);
        final URI candidate = absoluteUriOf(redirectUri);

        if (registered == null || candidate == null || redirectUri.length() > MAX_LENGTH) {

            return false;
        }

        return registered.stream().anyMatch(entry -> entry.matches(redirectUri, candidate));
    }

    /**
     * Validates a client's redirect URIs.
     *
     * @param  clientId              The client's id, for the message.
     * @param  client                The client, its redirect URIs and its kind.
     * @return                       The validated registrations.
     * @throws IllegalStateException When one is refused.
     */
    private static List<Registered> registered(final String clientId, final FederatedBrokerProperties.Client client) {

        final List<String> uris = client.redirectUris();

        if (uris.isEmpty()) {

            throw new IllegalStateException(CLIENT_PREFIX + clientId + "' has no redirect URI.");
        }
        final List<Registered> accepted = new ArrayList<>(uris.size());

        for (final String uri: uris) {

            if (client.kind() == FederatedBrokerProperties.ClientKind.BROWSER) {

                accepted.add(Registered.browser(clientId, uri));
            } else {

                accepted.add(Registered.of(clientId, uri));
            }
        }

        return List.copyOf(accepted);
    }

    /**
     * The URI, or {@code null} when it is not one or carries a fragment.
     *
     * @param  uri The text to parse.
     * @return     The parsed URI.
     */
    private static @Nullable URI absoluteUriOf(final String uri) {

        try {

            final URI parsed = new URI(uri);

            if (parsed.getRawFragment() != null || !parsed.isAbsolute()) {

                return null;
            }

            return parsed;
        } catch (final URISyntaxException malformed) {

            return null;
        }
    }

    /**
     * One registered redirect URI.
     *
     * @param uri      The URI as registered.
     * @param address  The URI parsed.
     * @param loopback Whether it is a loopback URI, matched on any port.
     */
    private record Registered(String uri, URI address, boolean loopback) {

        /**
         * Validates a registered URI.
         *
         * @param  clientId              The client's id, for the message.
         * @param  uri                   The registered URI.
         * @return                       The registration.
         * @throws IllegalStateException When RFC 8252 advises against it.
         */
        static Registered of(final String clientId, final String uri) {

            final URI parsed = parsed(clientId, uri);
            final String scheme = parsed.getScheme();

            if (LOOPBACK_SCHEME.equalsIgnoreCase(scheme)) {

                return loopback(clientId, uri, parsed);
            }

            if (!CLAIMED_SCHEME.equalsIgnoreCase(scheme) && scheme.indexOf(DOMAIN_SEPARATOR) < 0) {

                throw refused(clientId, uri,
                    "a private-use scheme must be in reverse-domain form, such as com.example.app (RFC 8252 §7.1)");
            }

            return new Registered(uri, parsed, false);
        }

        /**
         * Parses a registered URI.
         *
         * @param  clientId              The client's id, for the message.
         * @param  uri                   The registered URI.
         * @return                       The URI parsed.
         * @throws IllegalStateException When it is not absolute, or carries a fragment.
         */
        private static URI parsed(final String clientId, final String uri) {

            final URI parsed = absoluteUriOf(uri);

            if (parsed == null) {

                throw refused(clientId, uri, "it is not an absolute URI without a fragment");
            }

            return parsed;
        }

        /**
         * Validates a browser client's registration, matched exactly.
         *
         * @param  clientId              The client's id, for the message.
         * @param  uri                   The registered URI.
         * @return                       The registration.
         * @throws IllegalStateException When it is not {@code https}, or plain
         *                               {@code http} on {@code localhost} or a
         *                               loopback address.
         */
        static Registered browser(final String clientId, final String uri) {

            final URI parsed = parsed(clientId, uri);
            final String scheme = parsed.getScheme();
            final boolean development = LOOPBACK_SCHEME.equalsIgnoreCase(scheme)
                && (LOCALHOST.equalsIgnoreCase(parsed.getHost()) || isLoopbackLiteral(parsed.getHost()));

            if (!CLAIMED_SCHEME.equalsIgnoreCase(scheme) && !development) {

                throw refused(clientId, uri, "a browser client registers https, or plain http only on localhost or "
                    + "a loopback address for development (RFC 9700 §2.1)");
            }

            return new Registered(uri, parsed, false);
        }

        /**
         * Validates a plain-{@code http} registration, which only the loopback
         * interface may use.
         *
         * @param  clientId              The client's id, for the message.
         * @param  uri                   The registered URI.
         * @param  parsed                The URI parsed.
         * @return                       The loopback registration.
         * @throws IllegalStateException When it names anything but the
         *                               loopback interface by address, or
         *                               fixes a port.
         */
        private static Registered loopback(final String clientId, final String uri, final URI parsed) {

            if (!isLoopbackLiteral(parsed.getHost())) {

                throw refused(clientId, uri, "plain http is accepted only on the loopback interface, named by "
                    + "address as 127.0.0.1 or [::1] rather than localhost (RFC 8252 §7.3, §8.3)");
            }

            if (parsed.getPort() != NO_PORT) {

                throw refused(clientId, uri, "a loopback redirect is registered without a port, since the client "
                    + "listens on whichever port the operating system gives it (RFC 8252 §7.3)");
            }

            return new Registered(uri, parsed, true);
        }

        /**
         * Whether a URI host names the loopback interface by address.
         *
         * <p>
         * An address literal rather than a name: a name is resolved at run
         * time and need not resolve to the loopback interface (RFC 8252
         * §8.3). Parsed as a literal only — no lookup is made.
         * </p>
         *
         * @param  host The URI host, IPv6 literals in brackets.
         * @return      {@code true} for a loopback address literal.
         */
        private static boolean isLoopbackLiteral(final @Nullable String host) {

            if (host == null) {

                return false;
            }

            try {

                final InetAddress address;

                if (host.startsWith(IPV6_OPEN) && host.endsWith(IPV6_CLOSE)) {

                    address = Inet6Address.ofLiteral(host.substring(1, host.length() - 1));
                } else {

                    address = Inet4Address.ofLiteral(host);
                }

                return address.isLoopbackAddress();
            } catch (final IllegalArgumentException notAnAddress) {

                return false;
            }
        }

        /**
         * The startup failure for a refused registration.
         *
         * @param  clientId The client's id.
         * @param  uri      The registered URI.
         * @param  reason   Why it is refused.
         * @return          The failure.
         */
        private static IllegalStateException refused(final String clientId, final String uri, final String reason) {

            return new IllegalStateException(
                CLIENT_PREFIX + clientId + "' registers '" + uri + "', which is refused: " + reason + ".");
        }

        /**
         * Whether a requested redirect URI matches this registration.
         *
         * @param  requested The URI as the client sent it.
         * @param  candidate The URI parsed.
         * @return           {@code true} on an exact match, or for a loopback
         *                   registration a match on everything but the port.
         */
        boolean matches(final String requested, final URI candidate) {

            if (!loopback) {

                return uri.equals(requested);
            }

            return LOOPBACK_SCHEME.equals(candidate.getScheme())
                && Objects.equals(address.getHost(), candidate.getHost())
                && candidate.getPort() > 0
                && candidate.getRawUserInfo() == null
                && Objects.equals(address.getRawPath(), candidate.getRawPath())
                && Objects.equals(address.getRawQuery(), candidate.getRawQuery());
        }
    }
}
