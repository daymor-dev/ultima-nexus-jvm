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

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link ClientAddresses}.
 *
 * <p>
 * The rule decides which address every per-address limit counts against, so
 * the case pinned hardest is the forged header: a caller that is not a trusted
 * proxy must never be able to choose its own address.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientAddressesTest {

    /** Prefix the proxy addresses are built from, in a private range. */
    private static final String PROXY_PREFIX = "10.0.0.";

    /** Prefix the caller addresses are built from, in the RFC 5737 TEST-NET-2 range. */
    private static final String CALLER_PREFIX = "198.51.100.";

    /** Prefix the forged addresses are built from, in the RFC 5737 TEST-NET-3 range. */
    private static final String FORGED_PREFIX = "203.0.113.";

    /** Separates the groups of an IPv6 address. */
    private static final String IPV6_SEPARATOR = ":";

    /** The reverse proxy trusted in these tests. */
    private static final String PROXY = PROXY_PREFIX + 1;

    /** A second trusted proxy, in front of the first. */
    private static final String EDGE_PROXY = PROXY_PREFIX + 2;

    /** A caller connecting directly. */
    private static final String PEER = CALLER_PREFIX + 7;

    /** An address a caller writes into the header itself. */
    private static final String FORGED = FORGED_PREFIX + 66;

    /** The address a trusted proxy recorded for the real caller. */
    private static final String CALLER = CALLER_PREFIX + 23;

    /** The IPv6 loopback in its compressed spelling, {@code ::1}. */
    private static final String LOOPBACK_COMPRESSED = IPV6_SEPARATOR.repeat(2) + 1;

    /** The same loopback spelled out group by group, {@code 0:0:0:0:0:0:0:1}. */
    private static final String LOOPBACK_EXPANDED = ("0" + IPV6_SEPARATOR).repeat(7) + 1;

    /** A proxy named by host name rather than address. */
    private static final String PROXY_HOST_NAME = "proxy.internal";

    /** Separates hops in the forwarded chain. */
    private static final String HOP = ", ";

    @Test
    void shouldIgnoreForgedHeaderWhenNoProxyIsTrusted() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of());

        // Act
        final String resolved = addresses.resolve(PEER, FORGED);

        // Assert
        assertThat(resolved).as("a forged header chose the caller's address").isEqualTo(PEER);
    }

    @Test
    void shouldIgnoreHeaderWhenPeerIsNotTrusted() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(PROXY));

        // Act
        final String resolved = addresses.resolve(PEER, FORGED + HOP + PROXY);

        // Assert
        assertThat(resolved).isEqualTo(PEER);
    }

    @Test
    void shouldTakeRightmostUntrustedHopWhenPeerIsTrusted() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(PROXY, EDGE_PROXY));

        // Act
        final String resolved = addresses.resolve(PROXY, FORGED + HOP + CALLER + HOP + EDGE_PROXY);

        // Assert
        assertThat(resolved).as("the hop a caller prepended was believed").isEqualTo(CALLER);
    }

    @Test
    void shouldFallBackToPeerWhenEveryHopIsTrusted() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(PROXY, EDGE_PROXY));

        // Act
        final String resolved = addresses.resolve(PROXY, EDGE_PROXY + HOP + PROXY);

        // Assert
        assertThat(resolved).isEqualTo(PROXY);
    }

    @Test
    void shouldFallBackToPeerWhenHeaderIsBlank() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(PROXY));

        // Act
        final String resolved = addresses.resolve(PROXY, "  ");

        // Assert
        assertThat(resolved).isEqualTo(PROXY);
    }

    @Test
    void shouldAnswerUnknownWhenThereIsNoPeer() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(PROXY));

        // Act
        final String resolved = addresses.resolve(null, CALLER);

        // Assert
        assertThat(resolved).isEqualTo(ClientAddresses.UNKNOWN);
    }

    @Test
    void shouldMatchTrustedProxyInAnyIpv6Spelling() {

        // Arrange
        final ClientAddresses addresses = new ClientAddresses(List.of(LOOPBACK_COMPRESSED));

        // Act
        final String resolved = addresses.resolve(LOOPBACK_EXPANDED, CALLER);

        // Assert
        assertThat(resolved).isEqualTo(CALLER);
    }

    @Test
    void shouldRefuseTrustedProxyNamedByHostName() {

        // Arrange
        final List<String> byName = List.of(PROXY_HOST_NAME);

        // Act and Assert
        assertThatThrownBy(() -> new ClientAddresses(byName)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(PROXY_HOST_NAME);
    }
}
