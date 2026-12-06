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

package dev.daymor.ultimanexus.jvm.configuration.spring.discovery;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DiscoveryInstancesPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DiscoveryInstancesPostProcessorTest {

    /** The literal {@code ultima-nexus.discovery.instances.billing}. */
    private static final String WRAPPED_1 = "ultima-nexus.discovery.instances.billing";

    /** The literal {@code http://localhost:9201}. */
    private static final String INPUT_1 = "http://localhost:9201";

    /** The literal {@code spring.cloud.discovery.client.simple.instances.billing[0].uri}. */
    private static final String NATIVE_1 = "spring.cloud.discovery.client.simple.instances.billing[0].uri";

    /** The literal {@code native-value}. */
    private static final String NATIVE_VALUE = "native-value";

    /** System under test. */
    private final DiscoveryInstancesPostProcessor postProcessor = new DiscoveryInstancesPostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateTheWrappedKeysIntoTheNativeOnes() {

        final MockEnvironment environment = environment(Map.of(WRAPPED_1, INPUT_1));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(NATIVE_1)).isEqualTo(INPUT_1);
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

        assertThat(environment.getPropertySources().contains(DiscoveryInstancesPostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }
}
