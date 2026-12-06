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

package dev.daymor.ultimanexus.jvm.configuration.spring.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkServiceEndpoint;
import dev.daymor.ultimanexus.jvm.infrastructure.http.factory.RestClientBuilders;

/**
 * Turns each configured {@code ultima-nexus.client.services.<name>} entry into
 * the connection its transports call it through, carrying that service's
 * connect and read timeouts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ClientServiceConnections {

    private ClientServiceConnections() {

        // Not instantiable
    }

    /**
     * Returns the builder the request/response transport calls each
     * configured service through: a request factory from Spring Boot's
     * factory builder and settings with that service's timeouts, then every
     * customizer.
     *
     * @param  properties     the bound {@code ultima-nexus.client.*}
     *                        properties.
     * @param  factoryBuilder the request-factory builder Spring Boot
     *                        configured.
     * @param  bootSettings   the HTTP client settings Spring Boot configured.
     * @param  customizers    the customizers applied last, in order.
     * @return                the builder of each configured service, keyed by
     *                        logical service name.
     */
    static Map<String, RestClient.Builder> builders(
        final ClientProperties properties, final ClientHttpRequestFactoryBuilder<?> factoryBuilder,
        final HttpClientSettings bootSettings, final List<RestClientCustomizer> customizers) {

        final Map<String, RestClient.Builder> builders = new LinkedHashMap<>();
        properties.services()
            .forEach((service, details) -> builders.put(service, RestClientBuilders.create(factoryBuilder,
                bootSettings.withTimeouts(details.connectTimeout(), details.readTimeout()), customizers)));
        return builders;
    }

    /**
     * Returns the endpoint the streaming transport opens each configured
     * service's change feed through, sharing one JDK client between services
     * with the same connect timeout.
     *
     * @param  properties the bound {@code ultima-nexus.client.*} properties.
     * @return            the endpoint of each service with a base URL, keyed
     *                    by logical service name.
     */
    static Map<String, JdkServiceEndpoint> streamEndpoints(final ClientProperties properties) {

        final Map<Duration, HttpClient> clientsByConnectTimeout = new HashMap<>();
        final Map<String, JdkServiceEndpoint> endpoints = new LinkedHashMap<>();
        properties.services().forEach((service, details) -> {

            final @Nullable String baseUrl = details.baseUrl();

            if (baseUrl != null) {

                final HttpClient client = clientsByConnectTimeout.computeIfAbsent(details.connectTimeout(),
                    connectTimeout -> HttpClient.newBuilder().connectTimeout(connectTimeout).build());
                endpoints.put(service, new JdkServiceEndpoint(baseUrl, client, null));
            }
        });
        return endpoints;
    }
}
