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

package dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StrictDeserializationEnvironmentPostProcessor}
 * verifying it ships a strict default that the application can still
 * override.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StrictDeserializationEnvironmentPostProcessorTest {

    /** The Jackson property the processor toggles. */
    private static final String PROPERTY = "spring.jackson.deserialization.fail-on-unknown-properties";

    /** The lenient value an application supplies to override the framework default. */
    private static final String LENIENT = "false";

    /** The processor under test. */
    private final StrictDeserializationEnvironmentPostProcessor processor
        = new StrictDeserializationEnvironmentPostProcessor();

    @Test
    void shouldDefaultFailOnUnknownPropertiesToTrue() {

        final MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(PROPERTY)).isEqualTo("true");
    }

    @Test
    void shouldNotOverrideAnApplicationSuppliedValue() {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("app", Map.of(PROPERTY, LENIENT)));

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(PROPERTY)).isEqualTo(LENIENT);
    }

    @Test
    void shouldRunAtLowestPrecedenceSoApplicationPropertiesWin() {

        assertThat(processor.getOrder()).isEqualTo(Integer.MAX_VALUE);
    }
}
