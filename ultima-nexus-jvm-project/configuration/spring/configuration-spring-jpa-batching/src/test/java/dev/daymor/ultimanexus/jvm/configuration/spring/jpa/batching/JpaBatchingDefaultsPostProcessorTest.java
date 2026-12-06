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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.batching;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaBatchingDefaultsPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaBatchingDefaultsPostProcessorTest {

    /** Property source name for a user-provided override. */
    private static final String USER_PROPERTY_SOURCE = "userDefined";

    /** User-chosen batch size used to exercise the override path. */
    private static final int USER_BATCH_SIZE = 100;

    /** System under test. */
    private final JpaBatchingDefaultsPostProcessor postProcessor = new JpaBatchingDefaultsPostProcessor();

    @Test
    void shouldAddPropertySourceWithDefaultValues() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(JpaBatchingDefaultsPostProcessor.PROPERTY_SOURCE_NAME))
            .isTrue();
        assertThat(environment.getProperty(JpaBatchingDefaultsPostProcessor.BATCH_SIZE_PROPERTY, Integer.class))
            .isEqualTo(JpaBatchingDefaultsPostProcessor.DEFAULT_BATCH_SIZE);
        assertThat(environment.getProperty(JpaBatchingDefaultsPostProcessor.ORDER_INSERTS_PROPERTY, Boolean.class))
            .isTrue();
        assertThat(environment.getProperty(JpaBatchingDefaultsPostProcessor.ORDER_UPDATES_PROPERTY, Boolean.class))
            .isTrue();
        assertThat(
            environment.getProperty(JpaBatchingDefaultsPostProcessor.BATCH_VERSIONED_DATA_PROPERTY, Boolean.class))
            .isTrue();
    }

    @Test
    void shouldYieldToUserProvidedProperty() {

        final MockEnvironment environment = new MockEnvironment();
        final MapPropertySource userSource = new MapPropertySource(USER_PROPERTY_SOURCE,
            Map.of(JpaBatchingDefaultsPostProcessor.BATCH_SIZE_PROPERTY, USER_BATCH_SIZE));
        environment.getPropertySources().addFirst(userSource);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JpaBatchingDefaultsPostProcessor.BATCH_SIZE_PROPERTY, Integer.class))
            .as("User-set value must win over the defaults PropertySource")
            .isEqualTo(USER_BATCH_SIZE);
    }

    @Test
    void shouldRegisterAtLowestPrecedence() {

        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().size()).isEqualTo(initialSize + 1);
        assertThat(environment.getPropertySources()
            .precedenceOf(environment.getPropertySources().get(JpaBatchingDefaultsPostProcessor.PROPERTY_SOURCE_NAME)))
            .isEqualTo(initialSize);
    }
}
