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

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.http.client.reactive.JdkClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * The reactive HTTP client configuration Spring Boot holds, resolved once so
 * every framework {@link WebClient} is built from it the same way.
 *
 * <p>
 * {@link #resolve} reads what Boot registered: the
 * {@link ClientHttpConnectorBuilder} (detected from the class path when none
 * is registered), the {@link HttpClientSettings} of
 * {@code spring.http.clients.*} (the defaults when none are registered), the
 * shared {@link ClientHttpConnector} when one is registered, and every
 * {@link WebClientCustomizer} in {@code @Order} order — except the customizer
 * Boot applies its shared connector through. The builders it then creates
 * already start from a connector, and that customizer would replace it,
 * discarding a downstream service's own timeouts.
 * </p>
 *
 * <p>
 * {@link #sharedBuilder()} starts from Boot's shared connector; a JDK one, or
 * one created by a JDK connector builder, is routed by scheme through
 * {@link SchemeRoutingClientHttpConnector} so a cleartext {@code http://} call
 * never attempts the deprecated {@code h2c} upgrade. {@link #builder} starts
 * from a connector of its own carrying the given timeouts. Both then apply the
 * customizers, so the application's own has the last word — see
 * {@link WebClientBuilders}.
 * </p>
 *
 * {@snippet :
 *
 * WebClientSetup setup = WebClientSetup.resolve(connectorBuilder, connector, settings, customizers, beanFactory);
 *
 * WebClient shared = setup.sharedBuilder().build();
 *
 * WebClient billing = setup.builder(Duration.ofSeconds(1), Duration.ofSeconds(5)).build();
 * }
 *
 * @param  connectorBuilder    the connector builder connectors are created
 *                             with, never {@code null}.
 * @param  settings            the HTTP client settings connectors are created
 *                             with, never {@code null}.
 * @param  registeredConnector the shared connector Spring Boot registered, or
 *                             {@code null} when none is registered.
 * @param  customizers         the customizers applied last, in order, never
 *                             {@code null}.
 * @author                     Malcolm Rozé
 * @see                        WebClientBuilders
 * @since                      0.9.0
 */
public record WebClientSetup(
    ClientHttpConnectorBuilder<?> connectorBuilder, HttpClientSettings settings,
    @Nullable ClientHttpConnector registeredConnector, List<WebClientCustomizer> customizers) {

    /**
     * The name Spring Boot's {@code WebClientAutoConfiguration} registers the
     * customizer applying its shared connector under — a lambda, so the name is
     * the only handle on it.
     */
    private static final String BOOT_CONNECTOR_CUSTOMIZER = "webClientHttpConnectorCustomizer";

    /**
     * Creates the setup from already resolved parts.
     *
     * {@snippet :
     *
     * WebClientSetup setup
     *     = new WebClientSetup(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults(), null, List.of());
     * }
     *
     * @param connectorBuilder    the connector builder connectors are created
     *                            with, never {@code null}.
     * @param settings            the HTTP client settings connectors are
     *                            created with, never {@code null}.
     * @param registeredConnector the shared connector Spring Boot registered,
     *                            or {@code null} when none is registered.
     * @param customizers         the customizers applied last, in order, never
     *                            {@code null}.
     */
    public WebClientSetup {

        Objects.requireNonNull(connectorBuilder, "connectorBuilder");
        Objects.requireNonNull(settings, "settings");
        customizers = List.copyOf(customizers);
    }

    /**
     * Resolves the setup from what Spring Boot registered.
     *
     * {@snippet :
     *
     * @Bean
     * ReactiveWebhookDispatchPort dispatcher(
     *     ObjectProvider<ClientHttpConnectorBuilder<?>> builder, ObjectProvider<ClientHttpConnector> connector,
     *     ObjectProvider<HttpClientSettings> settings, ObjectProvider<WebClientCustomizer> customizers,
     *     ConfigurableListableBeanFactory beanFactory) {
     *
     *     WebClientSetup setup = WebClientSetup.resolve(builder, connector, settings, customizers, beanFactory);
     *     return new ReactiveHttpWebhookDispatcher(setup.sharedBuilder(), signer, clock, timeout);
     * }
     * }
     *
     * @param  connectorBuilder the connector builder Spring Boot configured,
     *                          when one is registered.
     * @param  connector        the connector Spring Boot registered, when one
     *                          is.
     * @param  settings         the HTTP client settings Spring Boot
     *                          configured, when registered.
     * @param  customizers      every {@link WebClientCustomizer} bean.
     * @param  beanFactory      the factory whose class loader detects the
     *                          connector builder when none is registered, and
     *                          which identifies Boot's connector customizer.
     * @return                  the resolved setup, never {@code null}.
     */
    public static WebClientSetup resolve(
        final ObjectProvider<ClientHttpConnectorBuilder<?>> connectorBuilder,
        final ObjectProvider<ClientHttpConnector> connector, final ObjectProvider<HttpClientSettings> settings,
        final ObjectProvider<WebClientCustomizer> customizers, final ConfigurableListableBeanFactory beanFactory) {

        final @Nullable ClassLoader classLoader = beanFactory.getBeanClassLoader();
        return new WebClientSetup(connectorBuilder.getIfAvailable(() -> ClientHttpConnectorBuilder.detect(classLoader)),
            settings.getIfAvailable(HttpClientSettings::defaults), connector.getIfAvailable(),
            applicationCustomizers(customizers, beanFactory));
    }

    /**
     * Creates a builder on Spring Boot's shared connector, then applies the
     * customizers.
     *
     * {@snippet :
     *
     * WebClient client = setup.sharedBuilder().build();
     * }
     *
     * @return a new builder, never {@code null}.
     */
    public WebClient.Builder sharedBuilder() {

        return WebClientBuilders.create(sharedConnector(), customizers);
    }

    /**
     * Creates a builder on a connector of its own, created with the given
     * timeouts on top of the settings, then applies the customizers.
     *
     * {@snippet :
     *
     * WebClient billing = setup.builder(Duration.ofSeconds(1), Duration.ofSeconds(5)).build();
     * }
     *
     * @param  connectTimeout how long establishing a connection may take,
     *                        never {@code null}.
     * @param  readTimeout    how long reading the response may take, never
     *                        {@code null}.
     * @return                a new builder, never {@code null}.
     */
    public WebClient.Builder builder(final Duration connectTimeout, final Duration readTimeout) {

        return WebClientBuilders.create(connectorBuilder, settings.withTimeouts(connectTimeout, readTimeout),
            customizers);
    }

    private ClientHttpConnector sharedConnector() {

        final @Nullable ClientHttpConnector registered = registeredConnector;

        if (registered == null) {

            return SchemeRoutingClientHttpConnector.create(connectorBuilder, settings);
        }

        if (registered instanceof JdkClientHttpConnector) {

            return SchemeRoutingClientHttpConnector.withoutCleartextUpgrade(connectorBuilder, settings)
                .map(ClientHttpConnector.class::cast)
                .orElse(registered);
        }
        return registered;
    }

    private static List<WebClientCustomizer> applicationCustomizers(
        final ObjectProvider<WebClientCustomizer> customizers, final ConfigurableListableBeanFactory beanFactory) {

        if (!beanFactory.containsBean(BOOT_CONNECTOR_CUSTOMIZER)) {

            return customizers.orderedStream().toList();
        }
        final Object bootConnectorCustomizer = beanFactory.getBean(BOOT_CONNECTOR_CUSTOMIZER);
        return customizers.orderedStream().filter(customizer -> !bootConnectorCustomizer.equals(customizer)).toList();
    }
}
