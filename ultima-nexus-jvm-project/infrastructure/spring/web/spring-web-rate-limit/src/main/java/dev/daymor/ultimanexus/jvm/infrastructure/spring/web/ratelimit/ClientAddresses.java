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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import java.net.InetAddress;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * Decides which address a request is counted against, believing
 * {@code X-Forwarded-For} only when a proxy this deployment trusts wrote it.
 *
 * <p>
 * {@code X-Forwarded-For} is caller-supplied: anyone may send it, and a
 * hosting proxy appends to it rather than overwriting it. Reading its leftmost
 * value therefore lets one caller present a fresh address on every attempt,
 * which removes a per-address limit rather than applying it.
 * </p>
 *
 * <p>
 * So the socket peer decides first: unless the immediate peer is a configured
 * trusted proxy, the header is ignored entirely. When it is, the address taken
 * is the <em>rightmost</em> hop that is not itself a trusted proxy — the last
 * one a trusted party wrote, and the first one a caller cannot forge, since
 * anything the caller prepends sits to its left. When every hop is trusted,
 * the peer is used. With no trusted proxy configured the header is never read,
 * which is the safe default for a directly exposed server.
 * </p>
 *
 * <p>
 * Addresses are compared in their canonical form, so {@code ::1} and
 * {@code 0:0:0:0:0:0:0:1} name the same proxy. A trusted proxy must be an IP
 * literal — a host name would need a DNS lookup on every request, and a
 * resolver the caller can influence is not something a trust decision may
 * depend on — so construction fails on anything else. The class is free of
 * servlet and reactive types, so both web stacks apply the identical rule.
 * </p>
 *
 * {@snippet :
 *
 * final ClientAddresses addresses = new ClientAddresses(Set.of("10.0.0.1"));
 *
 * addresses.resolve("198.51.100.7", "203.0.113.9");             // "198.51.100.7": the peer is not trusted
 * addresses.resolve("10.0.0.1", "203.0.113.66, 198.51.100.7");  // "198.51.100.7": rightmost untrusted hop
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ClientAddresses {

    /** The proxy header naming the chain of addresses a request passed through. */
    public static final String X_FORWARDED_FOR = "X-Forwarded-For";

    /** The address used when the peer's own cannot be determined. */
    public static final String UNKNOWN = "unknown";

    /** Separator between hops in {@code X-Forwarded-For}. */
    private static final String HOP_SEPARATOR = ",";

    /** The trusted proxies, in canonical form. */
    private final Set<String> trusted;

    /**
     * Creates the rule over the given trusted proxies.
     *
     * @param  trustedProxies           The IP addresses whose
     *                                  {@code X-Forwarded-For} is believed; empty,
     *                                  or {@code null}, means the header is never
     *                                  believed. Blank entries are skipped.
     * @throws IllegalArgumentException When an entry is not an IP literal.
     */
    public ClientAddresses(final @Nullable Collection<String> trustedProxies) {

        this.trusted = Set.copyOf(canonicalProxies(trustedProxies));
    }

    /**
     * The trusted proxies, in canonical form.
     *
     * @return The addresses, never {@code null}.
     */
    public Set<String> trustedProxies() {

        return trusted;
    }

    /**
     * The address a request is counted against.
     *
     * @param  peerAddress  The socket peer's address, or {@code null} when the
     *                      server does not know it.
     * @param  forwardedFor The {@code X-Forwarded-For} value, or {@code null}
     *                      when the request carries none.
     * @return              The address, or {@link #UNKNOWN} when there is no
     *                      peer address at all.
     */
    public String resolve(final @Nullable String peerAddress, final @Nullable String forwardedFor) {

        if (peerAddress == null || peerAddress.isBlank()) {

            return UNKNOWN;
        }
        final String peer = canonical(peerAddress.strip());

        if (!trusted.contains(peer) || forwardedFor == null || forwardedFor.isBlank()) {

            return peer;
        }
        return rightmostUntrusted(forwardedFor, peer);
    }

    /**
     * The last hop in the header that is not a trusted proxy.
     *
     * @param  forwardedFor The {@code X-Forwarded-For} value.
     * @param  fallback     The address used when every hop is trusted.
     * @return              The address to count against.
     */
    private String rightmostUntrusted(final String forwardedFor, final String fallback) {

        final String[] hops = forwardedFor.split(HOP_SEPARATOR);

        for (int index = hops.length - 1; index >= 0; index--) {

            final String hop = hops[index].strip();

            if (!hop.isEmpty()) {

                final String address = canonical(hop);

                if (!trusted.contains(address)) {

                    return address;
                }
            }
        }
        return fallback;
    }

    /**
     * The canonical form of an address, or the value itself when it is not an
     * IP literal.
     *
     * <p>
     * A hop that is not a literal is kept as written rather than refused: it is
     * never trusted, so the worst it can do is name a bucket of its own.
     * </p>
     *
     * @param  address The address as written.
     * @return         Its canonical form.
     */
    private static String canonical(final String address) {

        try {

            return InetAddress.ofLiteral(address).getHostAddress();
        } catch (final IllegalArgumentException ignored) {

            return address;
        }
    }

    /**
     * Canonicalises the configured proxies, refusing anything but IP literals.
     *
     * @param  configured The configured proxies, or {@code null}.
     * @return            The canonical addresses.
     */
    private static Set<String> canonicalProxies(final @Nullable Collection<String> configured) {

        if (configured == null) {

            return Set.of();
        }
        final Set<String> canonical = new HashSet<>();

        for (final String proxy: configured) {

            if (!Objects.requireNonNull(proxy, "trustedProxies entry").isBlank()) {

                canonical.add(literalProxy(proxy));
            }
        }
        return canonical;
    }

    /**
     * The canonical form of one configured proxy.
     *
     * @param  proxy The proxy as configured.
     * @return       Its canonical form.
     */
    private static String literalProxy(final String proxy) {

        try {

            return InetAddress.ofLiteral(proxy.strip()).getHostAddress();
        } catch (final IllegalArgumentException notLiteral) {

            throw new IllegalArgumentException(
                "Trusted proxy '" + proxy + "' is not an IP address; list proxies by address, not by host name",
                notLiteral);
        }
    }
}
