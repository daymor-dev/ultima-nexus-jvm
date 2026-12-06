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

package dev.daymor.ultimanexus.jvm.configuration.spring.batch;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BatchRuntimePostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchRuntimePostProcessorTest {

    /** The literal {@code ultima-nexus.batch.launch-on-startup}. */
    private static final String WRAPPED_1 = "ultima-nexus.batch.launch-on-startup";

    /** The literal {@code false}. */
    private static final String INPUT_1 = "false";

    /** The literal {@code spring.batch.job.enabled}. */
    private static final String NATIVE_1 = "spring.batch.job.enabled";

    /** The literal {@code ultima-nexus.batch.initialize-schema}. */
    private static final String WRAPPED_2 = "ultima-nexus.batch.initialize-schema";

    /** The literal {@code always}. */
    private static final String INPUT_2 = "always";

    /** The literal {@code spring.batch.jdbc.initialize-schema}. */
    private static final String NATIVE_2 = "spring.batch.jdbc.initialize-schema";

    /** The literal {@code native-value}. */
    private static final String NATIVE_VALUE = "native-value";

    /** System under test. */
    private final BatchRuntimePostProcessor postProcessor = new BatchRuntimePostProcessor();

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldTranslateTheWrappedKeysIntoTheNativeOnes() {

        final MockEnvironment environment = environment(Map.of(WRAPPED_1, INPUT_1, WRAPPED_2, INPUT_2));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(NATIVE_1)).isEqualTo(INPUT_1);
        assertThat(environment.getProperty(NATIVE_2)).isEqualTo(INPUT_2);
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

        assertThat(environment.getPropertySources().contains(BatchRuntimePostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }
}
