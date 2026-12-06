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

import java.util.List;
import java.util.Objects;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.web.client.RestClient;

/**
 * Creates the {@link RestClient.Builder}s the framework's blocking HTTP
 * clients are built from, so an application's own customization always wins.
 *
 * <p>
 * Each builder is set up in three layers, the later overriding the earlier:
 * </p>
 * <ol>
 * <li>the request factory Spring Boot's {@link ClientHttpRequestFactoryBuilder}
 * creates from the given {@link HttpClientSettings} — Boot's
 * {@code spring.http.clients.*} settings, with a downstream service's own
 * connect and read timeouts on top — routed by scheme through
 * {@link SchemeRoutingRequestFactory} when the JDK client backs it;</li>
 * <li>every {@link RestClientCustomizer}, in order: Boot's own (message
 * converters, observation) and the application's.</li>
 * </ol>
 *
 * <p>
 * This is the order Spring Boot's own auto-configured builder follows, except
 * that the request factory is the framework's rather than one built from the
 * shared settings alone. A customizer therefore runs last and can replace
 * anything, the request factory included — binding a
 * {@code MockRestServiceServer} in a test, or adding an interceptor, reaches
 * the framework's clients exactly as it reaches Boot's.
 * </p>
 *
 * {@snippet :
 *
 * RestClient.Builder billing = RestClientBuilders.create(ClientHttpRequestFactoryBuilder.jdk(),
 *     HttpClientSettings.defaults().withTimeouts(Duration.ofSeconds(1), Duration.ofSeconds(5)), customizers);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemeRoutingRequestFactory
 * @since  0.9.0
 */
public final class RestClientBuilders {

    private RestClientBuilders() {

        // Not instantiable
    }

    /**
     * Creates a builder on the framework's request factory for the given
     * settings, then applies every given customizer in order.
     *
     * {@snippet :
     *
     * RestClient client
     *     = RestClientBuilders.create(factoryBuilder, settings, customizers.orderedStream().toList()).build();
     * }
     *
     * @param  factoryBuilder the request-factory builder Spring Boot
     *                        configured, never {@code null}.
     * @param  settings       the settings the request factory is built with,
     *                        never {@code null}.
     * @param  customizers    the customizers applied last, in the order
     *                        given, never {@code null}.
     * @return                a new builder, never {@code null}.
     */
    public static RestClient.Builder create(
        final ClientHttpRequestFactoryBuilder<?> factoryBuilder, final HttpClientSettings settings,
        final List<RestClientCustomizer> customizers) {

        Objects.requireNonNull(customizers, "customizers");
        final RestClient.Builder builder
            = RestClient.builder().requestFactory(SchemeRoutingRequestFactory.create(factoryBuilder, settings));
        customizers.forEach(customizer -> customizer.customize(builder));
        return builder;
    }
}
