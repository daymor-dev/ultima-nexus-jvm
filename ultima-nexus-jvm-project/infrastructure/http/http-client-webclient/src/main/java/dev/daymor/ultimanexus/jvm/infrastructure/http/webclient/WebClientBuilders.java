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

import java.util.List;
import java.util.Objects;

import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Creates the {@link WebClient.Builder}s the framework's reactive HTTP clients
 * are built from, so an application's own customization always wins.
 *
 * <p>
 * Each builder is set up in layers, the later overriding the earlier:
 * </p>
 * <ol>
 * <li>the framework's {@link ClientHttpConnector} — the one Spring Boot's
 * {@link ClientHttpConnectorBuilder} creates from the given
 * {@link HttpClientSettings} ({@code spring.http.clients.*}, with a downstream
 * service's own connect and read timeouts on top), routed by scheme through
 * {@link SchemeRoutingClientHttpConnector} when the JDK client backs it;</li>
 * <li>every given {@link WebClientCustomizer}, in order: Boot's own (codecs,
 * observation) and the application's.</li>
 * </ol>
 *
 * <p>
 * This is the order Spring Boot's own auto-configured builder follows, except
 * that the connector is the framework's. Boot applies its shared connector
 * through a customizer of its own; that one must not be among the given
 * customizers, or it would replace a service's connector — and its timeouts —
 * with the shared one. Every other customizer runs last and can replace
 * anything, the connector included: an exchange function a test binds, or a
 * connector of another library, reaches the framework's clients exactly as it
 * reaches Boot's.
 * </p>
 *
 * {@snippet :
 *
 * WebClient.Builder billing = WebClientBuilders.create(ClientHttpConnectorBuilder.jdk(),
 *     HttpClientSettings.defaults().withTimeouts(Duration.ofSeconds(1), Duration.ofSeconds(5)), customizers);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemeRoutingClientHttpConnector
 * @since  0.9.0
 */
public final class WebClientBuilders {

    private WebClientBuilders() {

        // Not instantiable
    }

    /**
     * Creates a builder on the connector the given connector builder creates
     * for the given settings, then applies every given customizer in order.
     *
     * {@snippet :
     *
     * WebClient client = WebClientBuilders.create(connectorBuilder, settings, customizers).build();
     * }
     *
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          never {@code null}.
     * @param  settings         the settings the connector is built with,
     *                          never {@code null}.
     * @param  customizers      the customizers applied last, in the order
     *                          given, never {@code null}.
     * @return                  a new builder, never {@code null}.
     */
    public static WebClient.Builder create(
        final ClientHttpConnectorBuilder<?> connectorBuilder, final HttpClientSettings settings,
        final List<WebClientCustomizer> customizers) {

        return create(SchemeRoutingClientHttpConnector.create(connectorBuilder, settings), customizers);
    }

    /**
     * Creates a builder on the given connector, then applies every given
     * customizer in order.
     *
     * {@snippet :
     *
     * WebClient client = WebClientBuilders.create(new ReactorClientHttpConnector(), customizers).build();
     * }
     *
     * @param  connector   the connector the builder starts from, never
     *                     {@code null}.
     * @param  customizers the customizers applied last, in the order given,
     *                     never {@code null}.
     * @return             a new builder, never {@code null}.
     */
    public static
        WebClient.Builder create(final ClientHttpConnector connector, final List<WebClientCustomizer> customizers) {

        Objects.requireNonNull(connector, "connector");
        Objects.requireNonNull(customizers, "customizers");
        final WebClient.Builder builder = WebClient.builder().clientConnector(connector);
        customizers.forEach(customizer -> customizer.customize(builder));
        return builder;
    }
}
