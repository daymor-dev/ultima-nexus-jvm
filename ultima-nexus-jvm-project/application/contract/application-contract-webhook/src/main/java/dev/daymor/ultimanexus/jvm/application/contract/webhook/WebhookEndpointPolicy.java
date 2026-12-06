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
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Decides which endpoints a webhook subscription may name, at registration and again at every delivery.
 *
 * <p>
 * The subscriber chooses the endpoint, so without a policy a registration is a server-side request forgery: it
 * would make the server call the loopback interface, the private network or the cloud metadata service on the
 * subscriber's behalf. The strict policy, which is the default, accepts only an {@code https} endpoint with a
 * host, no embedded credentials, and every address the host resolves to a globally routable unicast one (see
 * {@link EndpointAddresses}). A host is refused when <em>any</em> of its addresses is refused, since the client
 * may connect to any of them.
 * </p>
 *
 * <p>
 * Registration alone is not enough. A hostname that resolved to a public address when it was registered can
 * resolve to a private one by the time an event is delivered (DNS rebinding), so the dispatcher asks again
 * through {@link #requireDeliverable(URI)}, which also refuses a host that does not resolve. The HTTP client is
 * additionally given {@link #permitsAddress(InetAddress)} as its connect-time address filter, so the address it
 * actually connects to is checked as well and the window between this check and the connection is closed.
 * </p>
 *
 * <p>
 * Redirects are not followed unless {@link #followRedirects()} says so: a redirect would move the request to a
 * location nothing here has checked.
 * </p>
 *
 * {@snippet :
 *
 * WebhookEndpointPolicy policy = WebhookEndpointPolicy.strict();
 *
 * policy.requireAcceptable(URI.create("https://hooks.example.com/orders"));
 * }
 *
 * @author Malcolm Rozé
 * @see    EndpointAddresses
 * @since  0.9.0
 */
public final class WebhookEndpointPolicy {

    /** The only scheme the strict policy accepts. */
    private static final String HTTPS = "https";

    /** The prefix of every refusal message. */
    private static final String HOST_PREFIX = "The webhook endpoint host ";

    /** The lower-case schemes an endpoint may use. */
    private final Set<String> schemes;

    /** Whether the refused address ranges are accepted. */
    private final boolean privateAllowed;

    /** Whether a delivery follows redirects. */
    private final boolean redirects;

    /** How a host name is resolved. */
    private final EndpointHostResolver resolver;

    /**
     * Creates a policy.
     *
     * @param allowedSchemes        the lower-case URI schemes an endpoint may use.
     * @param allowPrivateAddresses whether loopback, private, link-local and the other refused ranges are
     *                              accepted, for a deployment whose subscribers live on its own network.
     * @param followRedirects       whether a delivery follows redirects.
     * @param resolver              how a host name is resolved.
     */
    public WebhookEndpointPolicy(
        final Set<String> allowedSchemes, final boolean allowPrivateAddresses, final boolean followRedirects,
        final EndpointHostResolver resolver) {

        this.schemes = Set.copyOf(allowedSchemes);
        this.privateAllowed = allowPrivateAddresses;
        this.redirects = followRedirects;
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    /**
     * Returns the policy that accepts only {@code https} endpoints on globally routable addresses and follows no
     * redirect.
     *
     * @return the strict policy.
     */
    public static WebhookEndpointPolicy strict() {

        return new WebhookEndpointPolicy(Set.of(HTTPS), false, false, InetAddress::getAllByName);
    }

    /**
     * The schemes an endpoint may use.
     *
     * @return the lower-case schemes.
     */
    public Set<String> allowedSchemes() {

        return schemes;
    }

    /**
     * Whether the refused address ranges are accepted.
     *
     * @return {@code true} when any address is accepted.
     */
    public boolean allowsPrivateAddresses() {

        return privateAllowed;
    }

    /**
     * Whether a delivery follows redirects.
     *
     * @return {@code true} when redirects are followed.
     */
    public boolean followRedirects() {

        return redirects;
    }

    /**
     * Whether the HTTP client may connect to the address.
     *
     * @param  address the address about to be connected to.
     * @return         {@code true} when the policy accepts it.
     */
    public boolean permitsAddress(final InetAddress address) {

        return privateAllowed || !EndpointAddresses.isRefused(address);
    }

    /**
     * Refuses an endpoint a subscriber may not register.
     *
     * <p>
     * The scheme, the host and the addresses of a host that resolves are checked. A host that does not resolve
     * yet is accepted here, since a receiver may be deployed after its registration; it is checked again, and
     * refused if it still does not resolve, at delivery.
     * </p>
     *
     * @param  endpoint                         the endpoint the subscriber named.
     * @throws WebhookEndpointRejectedException when the endpoint is refused.
     */
    public void requireAcceptable(final URI endpoint) {

        final String host = requireShape(endpoint);

        if (!privateAllowed) {

            checkAddresses(host, resolveOrNone(host));
        }
    }

    /**
     * Refuses an endpoint a delivery may not be sent to, resolving its host afresh.
     *
     * @param  endpoint                         the registered endpoint.
     * @throws WebhookEndpointRejectedException when the endpoint is refused now, including a host that no longer
     *                                          resolves or now resolves to a refused address.
     */
    public void requireDeliverable(final URI endpoint) {

        final String host = requireShape(endpoint);

        if (privateAllowed) {

            return;
        }
        final InetAddress[] addresses = resolveOrNone(host);

        if (addresses.length == 0) {

            throw new WebhookEndpointRejectedException(HOST_PREFIX + host + " does not resolve.");
        }
        checkAddresses(host, addresses);
    }

    private String requireShape(final URI endpoint) {

        final String scheme = endpoint.getScheme();

        if (scheme == null || !schemes.contains(scheme.toLowerCase(Locale.ROOT))) {

            throw new WebhookEndpointRejectedException(
                "The webhook endpoint scheme must be one of " + schemes + " but was " + scheme + '.');
        }

        if (endpoint.getRawUserInfo() != null) {

            throw new WebhookEndpointRejectedException("The webhook endpoint must not carry credentials in its URL.");
        }
        final String host = endpoint.getHost();

        if (host == null || host.isBlank()) {

            throw new WebhookEndpointRejectedException("The webhook endpoint must name a host.");
        }
        return host;
    }

    private InetAddress[] resolveOrNone(final String host) {

        try {

            return resolver.resolve(host);
        } catch (final UnknownHostException exception) {

            return new InetAddress[0];
        }
    }

    private static void checkAddresses(final String host, final InetAddress... addresses) {

        for (final InetAddress address: addresses) {

            if (EndpointAddresses.isRefused(address)) {

                throw new WebhookEndpointRejectedException(HOST_PREFIX
                    + host
                    + " resolves to "
                    + address.getHostAddress()
                    + ", which is not a public address.");
            }
        }
    }
}
