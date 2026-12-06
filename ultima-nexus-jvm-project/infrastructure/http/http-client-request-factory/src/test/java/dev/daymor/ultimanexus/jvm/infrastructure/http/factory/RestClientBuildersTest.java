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
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests proving {@link RestClientBuilders} applies the application's
 * customizers after the framework's request factory, so theirs wins.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestClientBuildersTest {

    /** The URI every call targets; never reached, the stub factories refuse first. */
    private static final String TARGET = "http://billing.internal/invoices";

    /** The label the factory set by the first customizer refuses with. */
    private static final String FIRST = "first ";

    /** The label the factory set by the second customizer refuses with. */
    private static final String SECOND = "second ";

    @Test
    void shouldCallThroughCustomizerRequestFactoryWhenCustomizerSetsOne() {

        final RestClientCustomizer customizer = builder -> builder.requestFactory(refusingFactory(FIRST));

        final RestClient client = RestClientBuilders
            .create(ClientHttpRequestFactoryBuilder.jdk(), HttpClientSettings.defaults(), List.of(customizer))
            .build();

        assertThatThrownBy(() -> client.get().uri(TARGET).retrieve().toBodilessEntity())
            .hasRootCauseMessage(FIRST + TARGET);
    }

    @Test
    void shouldApplyCustomizersInGivenOrderWhenSeveralSetRequestFactory() {

        final List<RestClientCustomizer> customizers
            = List.of(builder -> builder.requestFactory(refusingFactory(FIRST)),
                builder -> builder.requestFactory(refusingFactory(SECOND)));

        final RestClient client = RestClientBuilders
            .create(ClientHttpRequestFactoryBuilder.jdk(), HttpClientSettings.defaults(), customizers)
            .build();

        assertThatThrownBy(() -> client.get().uri(TARGET).retrieve().toBodilessEntity())
            .hasRootCauseMessage(SECOND + TARGET);
    }

    private static ClientHttpRequestFactory refusingFactory(final String label) {

        return (uri, method) -> {

            throw new IOException(label + uri);
        };
    }
}
