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

package dev.daymor.ultimanexus.jvm.infrastructure.http.factory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.Objects;
import java.util.Optional;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.JdkClientHttpRequestFactoryBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;

/**
 * {@link ClientHttpRequestFactory} that sends a cleartext {@code http://}
 * request through one factory and every other request through another.
 *
 * <p>
 * The JDK {@link HttpClient} prefers HTTP/2. Over TLS that is negotiated
 * through ALPN, but on a cleartext URI it means the {@code Upgrade: h2c}
 * handshake of RFC 7540, which RFC 9113 deprecated and which many servers and
 * proxies answer by resetting the stream. {@link #withoutCleartextUpgrade}
 * therefore builds, from the {@link ClientHttpRequestFactoryBuilder} and
 * {@link HttpClientSettings} Spring Boot configured, an HTTP/1.1 factory for
 * {@code http://} and the unchanged factory for {@code https://}, so both
 * carry the same timeouts, SSL bundle, redirect policy and executor.
 * </p>
 *
 * <p>
 * Only the JDK client needs this: Apache HttpClient 5, Jetty and Reactor Netty
 * all speak HTTP/1.1 on a cleartext connection, so for those builders nothing
 * is built and the request factory already configured is left untouched.
 * </p>
 *
 * {@snippet :
 *
 * ClientHttpRequestFactory factory
 *     = SchemeRoutingRequestFactory.create(ClientHttpRequestFactoryBuilder.jdk(), HttpClientSettings.defaults());
 *
 * RestClient client = RestClient.builder().requestFactory(factory).baseUrl("http://billing.internal").build();
 * }
 *
 * @param  cleartext the factory a request to an {@code http://} URI is created
 *                   through, never {@code null}.
 * @param  secure    the factory every other request is created through, never
 *                   {@code null}.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record SchemeRoutingRequestFactory(ClientHttpRequestFactory cleartext, ClientHttpRequestFactory secure)
    implements ClientHttpRequestFactory {

    /** The URI scheme of a request sent without TLS. */
    private static final String CLEARTEXT_SCHEME = "http";

    /**
     * Creates a factory routing between the two given factories.
     *
     * {@snippet :
     *
     * ClientHttpRequestFactory factory
     *     = new SchemeRoutingRequestFactory(new SimpleClientHttpRequestFactory(), new JdkClientHttpRequestFactory());
     * }
     *
     * @param cleartext the factory for {@code http://} requests, never
     *                  {@code null}.
     * @param secure    the factory for every other request, never
     *                  {@code null}.
     */
    public SchemeRoutingRequestFactory {

        Objects.requireNonNull(cleartext, "cleartext");
        Objects.requireNonNull(secure, "secure");
    }

    /**
     * Builds the routing factory for the given Spring Boot factory builder,
     * when that builder creates JDK {@link HttpClient} factories.
     *
     * {@snippet :
     *
     * HttpClientSettings settings = HttpClientSettings.defaults().withReadTimeout(Duration.ofSeconds(5));
     *
     * Optional<SchemeRoutingRequestFactory> factory
     *     = SchemeRoutingRequestFactory.withoutCleartextUpgrade(ClientHttpRequestFactoryBuilder.jdk(), settings);
     * }
     *
     * @param  factoryBuilder the factory builder Spring Boot configured, never
     *                        {@code null}.
     * @param  settings       the HTTP client settings Spring Boot configured,
     *                        applied to both factories, never {@code null}.
     * @return                the routing factory, or empty when the builder
     *                        does not create JDK factories and so never
     *                        attempts a cleartext upgrade.
     */
    public static Optional<SchemeRoutingRequestFactory> withoutCleartextUpgrade(
        final ClientHttpRequestFactoryBuilder<?> factoryBuilder, final HttpClientSettings settings) {

        Objects.requireNonNull(factoryBuilder, "factoryBuilder");
        Objects.requireNonNull(settings, "settings");

        if (factoryBuilder instanceof final JdkClientHttpRequestFactoryBuilder jdk) {

            final ClientHttpRequestFactory cleartext
                = jdk.withHttpClientCustomizer(client -> client.version(HttpClient.Version.HTTP_1_1)).build(settings);
            return Optional.of(new SchemeRoutingRequestFactory(cleartext, jdk.build(settings)));
        }
        return Optional.empty();
    }

    /**
     * Builds the request factory the given Spring Boot factory builder
     * creates for the given settings, routed by scheme when that builder
     * creates JDK {@link HttpClient} factories.
     *
     * <p>
     * {@link RestClientBuilders} starts every framework client from it, with
     * Spring Boot's settings or a downstream service's own connect and read
     * timeouts.
     * </p>
     *
     * {@snippet :
     *
     * HttpClientSettings billing = settings.withTimeouts(Duration.ofSeconds(1), Duration.ofSeconds(5));
     *
     * ClientHttpRequestFactory factory = SchemeRoutingRequestFactory.create(factoryBuilder, billing);
     *
     * RestClient client = RestClient.builder().requestFactory(factory).build();
     * }
     *
     * @param  factoryBuilder the factory builder Spring Boot configured, never
     *                        {@code null}.
     * @param  settings       the settings the factory is built with, never
     *                        {@code null}.
     * @return                the request factory, never {@code null}.
     */
    public static ClientHttpRequestFactory create(
        final ClientHttpRequestFactoryBuilder<?> factoryBuilder, final HttpClientSettings settings) {

        return withoutCleartextUpgrade(factoryBuilder, settings).<ClientHttpRequestFactory>map(factory -> factory)
            .orElseGet(() -> factoryBuilder.build(settings));
    }

    @Override
    public ClientHttpRequest createRequest(final URI uri, final HttpMethod httpMethod) throws IOException {

        return factoryFor(uri).createRequest(uri, httpMethod);
    }

    private ClientHttpRequestFactory factoryFor(final URI uri) {

        if (CLEARTEXT_SCHEME.equalsIgnoreCase(uri.getScheme())) {

            return cleartext;
        }
        return secure;
    }
}
