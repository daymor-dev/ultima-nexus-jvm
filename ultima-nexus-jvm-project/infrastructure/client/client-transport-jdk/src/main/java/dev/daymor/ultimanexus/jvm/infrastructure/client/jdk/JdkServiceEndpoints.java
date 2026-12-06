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

package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;

/**
 * The per-service endpoints the JDK transports call, and the request builder
 * they share.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdkServiceEndpoints {

    /** The URI scheme of a call sent without TLS. */
    private static final String CLEARTEXT_SCHEME = "http";

    /** Logical service name to where it answers and how it is called. */
    private final Map<String, JdkServiceEndpoint> endpoints;

    /**
     * Creates the lookup over the given per-service endpoints.
     *
     * @param endpoints logical service name to endpoint, never {@code null}.
     */
    JdkServiceEndpoints(final Map<String, JdkServiceEndpoint> endpoints) {

        this.endpoints = Map.copyOf(endpoints);
    }

    /**
     * Returns the endpoint of the given service.
     *
     * @param  service         the logical service name.
     * @return                 the service's endpoint, never {@code null}.
     * @throws ClientException when the service has no configured endpoint.
     */
    JdkServiceEndpoint endpointFor(final String service) {

        final @Nullable JdkServiceEndpoint endpoint = endpoints.get(service);

        if (endpoint == null) {

            throw new ClientException("No base URL configured for client service '"
                + service
                + "' (set ultima-nexus.client.services."
                + service
                + ".base-url)", new IllegalStateException(service));
        }
        return endpoint;
    }

    /**
     * Returns every distinct client the endpoints call through, once each
     * however many services share it.
     *
     * @return the distinct clients, never {@code null}.
     */
    Set<HttpClient> clients() {

        final Set<HttpClient> clients = Collections.newSetFromMap(new IdentityHashMap<>());
        endpoints.values().forEach(endpoint -> clients.add(endpoint.httpClient()));
        return Collections.unmodifiableSet(clients);
    }

    /**
     * Starts a request to the given URI, over HTTP/1.1 when the URI is
     * cleartext.
     *
     * @param  uri the request URI.
     * @return     the request builder.
     */
    static HttpRequest.Builder requestTo(final URI uri) {

        final HttpRequest.Builder builder = HttpRequest.newBuilder(uri);

        if (CLEARTEXT_SCHEME.equalsIgnoreCase(uri.getScheme())) {

            // An HTTP/2 client would open a cleartext call with the h2c upgrade of RFC 7540, which RFC 9113
            // deprecated and many servers and proxies reset; https keeps the client's version, negotiated by ALPN.
            builder.version(HttpClient.Version.HTTP_1_1);
        }
        return builder;
    }
}
