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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

/**
 * Classifies a network address as one a webhook may be delivered to or one it may not.
 *
 * <p>
 * A subscriber names the endpoint, so the endpoint is attacker-chosen input: pointed at the loopback interface, a
 * private network or a cloud metadata service it turns the server into a proxy for requests the subscriber could
 * never send itself. An address is refused when it is not a globally routable unicast one: loopback, unspecified,
 * link-local (which holds the cloud metadata service at {@code 169.254.169.254}), private and unique-local,
 * shared (carrier-grade NAT), multicast, reserved, documentation and benchmarking ranges. An IPv6 address that
 * embeds an IPv4 one (IPv4-mapped, IPv4-compatible, NAT64, 6to4) is classified by the address it embeds, so
 * {@code ::ffff:127.0.0.1} is as refused as {@code 127.0.0.1}.
 * </p>
 *
 * {@snippet :
 *
 * boolean refused = EndpointAddresses.isRefused(InetAddress.getByName("169.254.169.254"));
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookEndpointPolicy
 * @since  0.9.0
 */
public final class EndpointAddresses {

    /** Bits in a byte. */
    private static final int BITS_PER_BYTE = 8;

    /** Mask keeping the low eight bits of an int. */
    private static final int BYTE_MASK = 0xFF;

    /** Length of an IPv4 address in bytes. */
    private static final int IPV4_LENGTH = 4;

    /** Length of an IPv6 address in bytes. */
    private static final int IPV6_LENGTH = 16;

    /** Offset of the embedded IPv4 address in an IPv4-mapped or NAT64 address. */
    private static final int IPV4_OFFSET_IN_IPV6 = 12;

    /** Offset of the embedded IPv4 address in a 6to4 address. */
    private static final int IPV4_OFFSET_IN_SIX_TO_FOUR = 2;

    /** The IPv4-mapped range, judged by the IPv4 address it embeds. */
    private static final Cidr IPV4_MAPPED = Cidr.of("::ffff:0:0/96");

    /** The NAT64 range, judged by the IPv4 address it embeds. */
    private static final Cidr NAT64 = Cidr.of("64:ff9b::/96");

    /** The 6to4 range, judged by the IPv4 address it embeds. */
    private static final Cidr SIX_TO_FOUR = Cidr.of("2002::/16");

    /** The IPv4 ranges that are not globally routable unicast. */
    private static final List<Cidr> REFUSED_IPV4 = cidrs("0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8",
        "169.254.0.0/16", "172.16.0.0/12", "192.0.0.0/24", "192.0.2.0/24", "192.168.0.0/16", "198.18.0.0/15",
        "198.51.100.0/24", "203.0.113.0/24", "224.0.0.0/3");

    // ::/96 holds the unspecified, loopback and deprecated IPv4-compatible addresses; the others are Teredo,
    // documentation, discard-only, unique-local, link-local, site-local and multicast.
    /** The IPv6 ranges that are not globally routable unicast. */
    private static final List<Cidr> REFUSED_IPV6
        = cidrs("::/96", "100::/64", "2001::/32", "2001:db8::/32", "fc00::/7", "fe80::/10", "fec0::/10", "ff00::/8");

    private EndpointAddresses() {

        // Not instantiable
    }

    /**
     * Whether a webhook must not be delivered to the address.
     *
     * @param  address the resolved address.
     * @return         {@code true} when the address is not a globally routable unicast one.
     */
    public static boolean isRefused(final InetAddress address) {

        final byte[] bytes = address.getAddress();

        if (bytes.length == IPV4_LENGTH) {

            return refusedIpv4(bytes);
        }
        return bytes.length != IPV6_LENGTH || refusedIpv6(bytes);
    }

    private static boolean refusedIpv6(final byte[] bytes) {

        final boolean refused;

        if (IPV4_MAPPED.contains(bytes) || NAT64.contains(bytes)) {

            refused = refusedIpv4(Arrays.copyOfRange(bytes, IPV4_OFFSET_IN_IPV6, IPV6_LENGTH));
        } else if (SIX_TO_FOUR.contains(bytes)) {

            refused = refusedIpv4(
                Arrays.copyOfRange(bytes, IPV4_OFFSET_IN_SIX_TO_FOUR, IPV4_OFFSET_IN_SIX_TO_FOUR + IPV4_LENGTH));
        } else {

            refused = REFUSED_IPV6.stream().anyMatch(range -> range.contains(bytes));
        }
        return refused;
    }

    private static boolean refusedIpv4(final byte[] bytes) {

        return REFUSED_IPV4.stream().anyMatch(range -> range.contains(bytes));
    }

    private static List<Cidr> cidrs(final String... notations) {

        return Arrays.stream(notations).map(Cidr::of).toList();
    }

    /**
     * An address range written as a network address and a prefix length.
     */
    private static final class Cidr {

        /** The network address. */
        private final byte[] network;

        /** The number of leading bits an address shares with the network. */
        private final int prefix;

        private Cidr(final byte[] networkAddress, final int prefixLength) {

            this.network = networkAddress.clone();
            this.prefix = prefixLength;
        }

        static Cidr of(final String notation) {

            final int slash = notation.indexOf('/');

            try {

                return new Cidr(InetAddress.getByName(notation.substring(0, slash)).getAddress(),
                    Integer.parseInt(notation.substring(slash + 1)));
            } catch (final UnknownHostException exception) {

                throw new IllegalStateException("Not an address literal: " + notation, exception);
            }
        }

        boolean contains(final byte[] address) {

            if (address.length != network.length) {

                return false;
            }
            final int whole = prefix / BITS_PER_BYTE;

            if (!Arrays.equals(address, 0, whole, network, 0, whole)) {

                return false;
            }
            final int remainder = prefix % BITS_PER_BYTE;
            final int mask = BYTE_MASK << BITS_PER_BYTE - remainder & BYTE_MASK;

            return remainder == 0 || (address[whole] & mask) == (network[whole] & mask);
        }
    }
}
