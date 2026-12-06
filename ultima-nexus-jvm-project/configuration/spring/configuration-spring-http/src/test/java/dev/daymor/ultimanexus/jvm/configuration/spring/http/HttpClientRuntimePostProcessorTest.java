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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HttpClientRuntimePostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpClientRuntimePostProcessorTest {

    /** The literal {@code ultima-nexus.http.connect-timeout}. */
    private static final String WRAPPED_1 = "ultima-nexus.http.connect-timeout";

    /** The literal {@code 2s}. */
    private static final String INPUT_1 = "2s";

    /** The literal {@code spring.http.clients.connect-timeout}. */
    private static final String NATIVE_1 = "spring.http.clients.connect-timeout";

    /** The literal {@code PT2S}. */
    private static final String OUTPUT_1 = "PT2S";

    /** The literal {@code ultima-nexus.http.read-timeout}. */
    private static final String WRAPPED_2 = "ultima-nexus.http.read-timeout";

    /** The literal {@code 10s}. */
    private static final String INPUT_2 = "10s";

    /** The literal {@code spring.http.clients.read-timeout}. */
    private static final String NATIVE_2 = "spring.http.clients.read-timeout";

    /** The literal {@code PT10S}. */
    private static final String OUTPUT_2 = "PT10S";

    /** The literal {@code ultima-nexus.http.redirects}. */
    private static final String WRAPPED_3 = "ultima-nexus.http.redirects";

    /** The literal {@code dont-follow}. */
    private static final String INPUT_3 = "dont-follow";

    /** The literal {@code spring.http.clients.redirects}. */
    private static final String NATIVE_3 = "spring.http.clients.redirects";

    /** The literal {@code ultima-nexus.http.ssl-bundle}. */
    private static final String WRAPPED_4 = "ultima-nexus.http.ssl-bundle";

    /** The literal {@code partner-client}. */
    private static final String INPUT_4 = "partner-client";

    /** The literal {@code spring.http.clients.ssl.bundle}. */
    private static final String NATIVE_4 = "spring.http.clients.ssl.bundle";

    /** The literal {@code ultima-nexus.http.reactive-connector}. */
    private static final String WRAPPED_5 = "ultima-nexus.http.reactive-connector";

    /** The literal {@code jdk}. */
    private static final String INPUT_5 = "jdk";

    /** The literal {@code spring.http.clients.reactive.connector}. */
    private static final String NATIVE_5 = "spring.http.clients.reactive.connector";

    /** The literal {@code native-value}. */
    private static final String NATIVE_VALUE = "native-value";

    /** System under test. */
    private final HttpClientRuntimePostProcessor postProcessor = new HttpClientRuntimePostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateTheWrappedKeysIntoTheNativeOnes() {

        final MockEnvironment environment = environment(
            Map.of(WRAPPED_1, INPUT_1, WRAPPED_2, INPUT_2, WRAPPED_3, INPUT_3, WRAPPED_4, INPUT_4, WRAPPED_5, INPUT_5));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(NATIVE_1)).isEqualTo(OUTPUT_1);
        assertThat(environment.getProperty(NATIVE_2)).isEqualTo(OUTPUT_2);
        assertThat(environment.getProperty(NATIVE_3)).isEqualTo(INPUT_3);
        assertThat(environment.getProperty(NATIVE_4)).isEqualTo(INPUT_4);
        assertThat(environment.getProperty(NATIVE_5)).isEqualTo(INPUT_5);
    }

    @Test
    void shouldYieldToTheNativeKeyWhenBothAreSet() {

        final MockEnvironment environment = environment(Map.of(WRAPPED_1, INPUT_1, NATIVE_1, NATIVE_VALUE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(NATIVE_1)).isEqualTo(NATIVE_VALUE);
    }

    @Test
    void shouldContributeNothingWhenNoWrappedKeyIsSet() {

        final MockEnvironment environment = environment(Map.of());

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(HttpClientRuntimePostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }
}
