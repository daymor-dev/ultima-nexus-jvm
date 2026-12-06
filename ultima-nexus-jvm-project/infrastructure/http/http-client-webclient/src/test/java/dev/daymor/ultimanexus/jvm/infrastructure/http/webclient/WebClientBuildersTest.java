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

import org.junit.jupiter.api.Test;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests proving {@link WebClientBuilders} applies the application's
 * customizers after the framework's connector, so theirs wins.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebClientBuildersTest {

    /** The URI every call targets; never reached, the stub connectors refuse first. */
    private static final String TARGET = "http://billing.internal/invoices";

    /** The label the framework's connector refuses with. */
    private static final String FRAMEWORK = "framework ";

    /** The label the connector set by the first customizer refuses with. */
    private static final String FIRST = "first ";

    /** The label the connector set by the second customizer refuses with. */
    private static final String SECOND = "second ";

    @Test
    void shouldCallThroughFrameworkConnectorWhenNoCustomizerSetsOne() {

        final WebClient client = WebClientBuilders.create(refusingConnector(FRAMEWORK), List.of()).build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(FRAMEWORK + TARGET);
    }

    @Test
    void shouldCallThroughCustomizerConnectorWhenCustomizerSetsOne() {

        final WebClientCustomizer customizer = builder -> builder.clientConnector(refusingConnector(FIRST));

        final WebClient client = WebClientBuilders
            .create(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults(), List.of(customizer))
            .build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(FIRST + TARGET);
    }

    @Test
    void shouldCallThroughCustomizerExchangeFunctionWhenCustomizerSetsOne() {

        final WebClientCustomizer customizer = builder -> builder.exchangeFunction(refusingExchange());

        final WebClient client = WebClientBuilders.create(refusingConnector(FRAMEWORK), List.of(customizer)).build();

        assertThatThrownBy(() -> fetch(client)).hasMessage(FIRST + TARGET);
    }

    @Test
    void shouldApplyCustomizersInGivenOrderWhenSeveralSetConnector() {

        final List<WebClientCustomizer> customizers
            = List.of(builder -> builder.clientConnector(refusingConnector(FIRST)),
                builder -> builder.clientConnector(refusingConnector(SECOND)));

        final WebClient client = WebClientBuilders.create(refusingConnector(FRAMEWORK), customizers).build();

        assertThatThrownBy(() -> fetch(client)).hasRootCauseMessage(SECOND + TARGET);
    }

    private static void fetch(final WebClient client) {

        client.get().uri(TARGET).retrieve().toBodilessEntity().block();
    }

    private static ClientHttpConnector refusingConnector(final String label) {

        return (method, uri, requestCallback) -> Mono.error(new IllegalStateException(label + uri));
    }

    private static ExchangeFunction refusingExchange() {

        return request -> Mono.error(new IllegalStateException(FIRST + request.url()));
    }
}
