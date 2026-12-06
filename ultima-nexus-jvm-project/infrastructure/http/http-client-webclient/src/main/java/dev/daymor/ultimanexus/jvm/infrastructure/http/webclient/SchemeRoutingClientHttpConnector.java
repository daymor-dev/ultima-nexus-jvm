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

package dev.daymor.ultimanexus.jvm.infrastructure.http.webclient;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.http.client.reactive.JdkClientHttpConnectorBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.http.client.reactive.ClientHttpRequest;
import org.springframework.http.client.reactive.ClientHttpResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * {@link ClientHttpConnector} that connects a cleartext {@code http://} call
 * through one connector and every other call through another.
 *
 * <p>
 * The reactive peer of the blocking clients' scheme-routing request factory.
 * The JDK {@link HttpClient} prefers HTTP/2. Over TLS that is negotiated
 * through ALPN, but on a cleartext URI it means the {@code Upgrade: h2c}
 * handshake of RFC 7540, which RFC 9113 deprecated and which many servers and
 * proxies answer by resetting the stream. {@link #withoutCleartextUpgrade}
 * therefore builds, from the {@link ClientHttpConnectorBuilder} and
 * {@link HttpClientSettings} Spring Boot configured, an HTTP/1.1 connector for
 * {@code http://} and the unchanged connector for {@code https://}, so both
 * carry the same timeouts, SSL bundle and redirect policy.
 * </p>
 *
 * <p>
 * Only the JDK connector needs this: Reactor Netty, Jetty and Apache
 * HttpClient 5 all speak HTTP/1.1 on a cleartext connection, so for those
 * builders nothing is built and the connector already configured is left
 * untouched.
 * </p>
 *
 * {@snippet :
 *
 * ClientHttpConnector connector
 *     = SchemeRoutingClientHttpConnector.create(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults());
 *
 * WebClient client = WebClient.builder().clientConnector(connector).baseUrl("http://billing.internal").build();
 * }
 *
 * @param  cleartext the connector a call to an {@code http://} URI is made
 *                   through, never {@code null}.
 * @param  secure    the connector every other call is made through, never
 *                   {@code null}.
 * @author           Malcolm Rozé
 * @see              WebClient
 * @since            0.9.0
 */
public record SchemeRoutingClientHttpConnector(ClientHttpConnector cleartext, ClientHttpConnector secure)
    implements ClientHttpConnector {

    /** The URI scheme of a call sent without TLS. */
    private static final String CLEARTEXT_SCHEME = "http";

    /**
     * Creates a connector routing between the two given connectors.
     *
     * {@snippet :
     *
     * ClientHttpConnector connector = new SchemeRoutingClientHttpConnector(http11, new JdkClientHttpConnector());
     * }
     *
     * @param cleartext the connector for {@code http://} calls, never
     *                  {@code null}.
     * @param secure    the connector for every other call, never
     *                  {@code null}.
     */
    public SchemeRoutingClientHttpConnector {

        Objects.requireNonNull(cleartext, "cleartext");
        Objects.requireNonNull(secure, "secure");
    }

    /**
     * Builds the routing connector for the given Spring Boot connector
     * builder, when that builder creates JDK {@link HttpClient} connectors.
     *
     * {@snippet :
     *
     * HttpClientSettings settings = HttpClientSettings.defaults().withReadTimeout(Duration.ofSeconds(5));
     *
     * Optional<SchemeRoutingClientHttpConnector> connector
     *     = SchemeRoutingClientHttpConnector.withoutCleartextUpgrade(ClientHttpConnectorBuilder.jdk(), settings);
     * }
     *
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          never {@code null}.
     * @param  settings         the HTTP client settings, applied to both
     *                          connectors, never {@code null}.
     * @return                  the routing connector, or empty when the
     *                          builder does not create JDK connectors and so
     *                          never attempts a cleartext upgrade.
     */
    public static Optional<SchemeRoutingClientHttpConnector> withoutCleartextUpgrade(
        final ClientHttpConnectorBuilder<?> connectorBuilder, final HttpClientSettings settings) {

        Objects.requireNonNull(connectorBuilder, "connectorBuilder");
        Objects.requireNonNull(settings, "settings");

        if (connectorBuilder instanceof final JdkClientHttpConnectorBuilder jdk) {

            final ClientHttpConnector cleartext
                = jdk.withHttpClientCustomizer(client -> client.version(HttpClient.Version.HTTP_1_1)).build(settings);
            return Optional.of(new SchemeRoutingClientHttpConnector(cleartext, jdk.build(settings)));
        }
        return Optional.empty();
    }

    /**
     * Builds the connector the given Spring Boot connector builder creates for
     * the given settings, routed by scheme when that builder creates JDK
     * {@link HttpClient} connectors.
     *
     * {@snippet :
     *
     * HttpClientSettings billing = settings.withTimeouts(Duration.ofSeconds(1), Duration.ofSeconds(5));
     *
     * WebClient client = webClientBuilder.clone()
     *     .clientConnector(SchemeRoutingClientHttpConnector.create(connectorBuilder, billing))
     *     .build();
     * }
     *
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          never {@code null}.
     * @param  settings         the settings the connector is built with,
     *                          never {@code null}.
     * @return                  the connector, never {@code null}.
     */
    public static ClientHttpConnector create(
        final ClientHttpConnectorBuilder<?> connectorBuilder, final HttpClientSettings settings) {

        return withoutCleartextUpgrade(connectorBuilder, settings).<ClientHttpConnector>map(connector -> connector)
            .orElseGet(() -> connectorBuilder.build(settings));
    }

    @Override
    public Mono<ClientHttpResponse> connect(
        final HttpMethod method, final URI uri, final Function<? super ClientHttpRequest, Mono<Void>> requestCallback) {

        return connectorFor(uri).connect(method, uri, requestCallback);
    }

    private ClientHttpConnector connectorFor(final URI uri) {

        if (CLEARTEXT_SCHEME.equalsIgnoreCase(uri.getScheme())) {

            return cleartext;
        }
        return secure;
    }
}
