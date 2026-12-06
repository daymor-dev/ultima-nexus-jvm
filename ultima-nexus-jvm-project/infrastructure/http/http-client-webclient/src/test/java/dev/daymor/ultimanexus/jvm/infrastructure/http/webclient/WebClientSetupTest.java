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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.core.ResolvableType;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests proving {@link WebClientSetup} starts its builders from Spring
 * Boot's connector and settings, leaves out the customizer Boot applies its
 * shared connector through, and lets the application's customizers have the
 * last word.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebClientSetupTest {

    /** The URI every call targets; never reached, the stub connectors refuse first. */
    private static final String TARGET = "http://billing.internal/invoices";

    /** The name Spring Boot registers the customizer applying its shared connector under. */
    private static final String BOOT_CONNECTOR_CUSTOMIZER = "webClientHttpConnectorCustomizer";

    /** The read timeout Spring Boot's settings carry. */
    private static final Duration BOOT_READ_TIMEOUT = Duration.ofSeconds(7);

    /** The connect timeout a downstream service configures. */
    private static final Duration SERVICE_CONNECT_TIMEOUT = Duration.ofSeconds(1);

    /** The read timeout a downstream service configures. */
    private static final Duration SERVICE_READ_TIMEOUT = Duration.ofSeconds(5);

    /** The label a connector the labelling builder creates refuses with, ahead of its read timeout. */
    private static final String BUILT = "built ";

    /** Separates a refusing connector's label from the URI it refuses. */
    private static final String SEPARATOR = " ";

    /** The label a connector registered as a bean refuses with. */
    private static final String REGISTERED = "registered ";

    /** The label the connector an application customizer sets refuses with. */
    private static final String CUSTOMIZED = "customized ";

    /** The settings Spring Boot registered. */
    private static final HttpClientSettings BOOT_SETTINGS
        = HttpClientSettings.defaults().withReadTimeout(BOOT_READ_TIMEOUT);

    @Test
    void shouldBuildSharedConnectorFromBootSettingsWhenNoConnectorIsRegistered() {

        final WebClient client
            = new WebClientSetup(labellingBuilder(), BOOT_SETTINGS, null, List.of()).sharedBuilder().build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(BUILT + BOOT_READ_TIMEOUT + SEPARATOR + TARGET);
    }

    @Test
    void shouldCallThroughRegisteredConnectorWhenItIsNotJdk() {

        final WebClient client
            = new WebClientSetup(labellingBuilder(), BOOT_SETTINGS, refusingConnector(REGISTERED), List.of())
                .sharedBuilder()
                .build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(REGISTERED + TARGET);
    }

    @Test
    void shouldBuildServiceConnectorWithGivenTimeoutsWhenServiceSetsThem() {

        final WebClient client = new WebClientSetup(labellingBuilder(), BOOT_SETTINGS, null, List.of())
            .builder(SERVICE_CONNECT_TIMEOUT, SERVICE_READ_TIMEOUT)
            .build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(BUILT + SERVICE_READ_TIMEOUT + SEPARATOR + TARGET);
    }

    @Test
    void shouldCallThroughCustomizerConnectorWhenCustomizerSetsOne() {

        final WebClient client = new WebClientSetup(labellingBuilder(), BOOT_SETTINGS, refusingConnector(REGISTERED),
            List.of(refusingCustomizer())).sharedBuilder().build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(CUSTOMIZED + TARGET);
    }

    @Test
    void shouldLeaveOutBootConnectorCustomizerWhenResolving() {

        final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        final WebClientCustomizer bootCustomizer = builder -> builder.clientConnector(refusingConnector(BUILT));
        final WebClientCustomizer applicationCustomizer = refusingCustomizer();
        beanFactory.registerSingleton(BOOT_CONNECTOR_CUSTOMIZER, bootCustomizer);
        beanFactory.registerSingleton("applicationCustomizer", applicationCustomizer);

        final WebClientSetup setup = WebClientSetup.resolve(connectorBuilders(beanFactory),
            beanFactory.getBeanProvider(ClientHttpConnector.class),
            beanFactory.getBeanProvider(HttpClientSettings.class),
            beanFactory.getBeanProvider(WebClientCustomizer.class), beanFactory);

        assertThat(setup.customizers()).containsExactly(applicationCustomizer);
    }

    private static
        ObjectProvider<ClientHttpConnectorBuilder<?>> connectorBuilders(final DefaultListableBeanFactory beanFactory) {

        return beanFactory.getBeanProvider(ResolvableType.forClass(ClientHttpConnectorBuilder.class));
    }

    private static void fetch(final WebClient client) {

        client.get().uri(TARGET).retrieve().toBodilessEntity().block();
    }

    private static ClientHttpConnector refusingConnector(final String label) {

        return (method, uri, requestCallback) -> Mono.error(new IllegalStateException(label + uri));
    }

    private static WebClientCustomizer refusingCustomizer() {

        return builder -> builder.clientConnector(refusingConnector(CUSTOMIZED));
    }

    private static ClientHttpConnectorBuilder<ClientHttpConnector> labellingBuilder() {

        return settings -> refusingConnector(BUILT + settings.readTimeout() + SEPARATOR);
    }
}
