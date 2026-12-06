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

package dev.daymor.ultimanexus.jvm.configuration.spring.jpa.runtime;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaRuntimeDefaultsPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaRuntimeDefaultsPostProcessorTest {

    /** Property source name for a user-provided override. */
    private static final String USER_PROPERTY_SOURCE = "userDefined";

    /** System under test. */
    private final JpaRuntimeDefaultsPostProcessor postProcessor = new JpaRuntimeDefaultsPostProcessor();

    @Test
    void shouldDisableOpenInViewByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().contains(JpaRuntimeDefaultsPostProcessor.PROPERTY_SOURCE_NAME))
            .isTrue();
        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY, Boolean.class))
            .isFalse();
    }

    @Test
    void shouldBatchLazyAssociationFetchesByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        // A page's lazy references are initialised together rather than one statement per row.
        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.BATCH_FETCH_SIZE_PROPERTY, Integer.class))
            .isGreaterThan(1);
    }

    @Test
    void shouldYieldToUserProvidedProperty() {

        final MockEnvironment environment = new MockEnvironment();
        final MapPropertySource userSource = new MapPropertySource(USER_PROPERTY_SOURCE,
            Map.of(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY, Boolean.TRUE));
        environment.getPropertySources().addFirst(userSource);

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(JpaRuntimeDefaultsPostProcessor.OPEN_IN_VIEW_PROPERTY, Boolean.class))
            .as("User-set value must win over the defaults PropertySource")
            .isTrue();
    }

    @Test
    void shouldRegisterAtLowestPrecedence() {

        final MockEnvironment environment = new MockEnvironment();
        final int initialSize = environment.getPropertySources().size();

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getPropertySources().size()).isEqualTo(initialSize + 1);
        assertThat(environment.getPropertySources()
            .precedenceOf(environment.getPropertySources().get(JpaRuntimeDefaultsPostProcessor.PROPERTY_SOURCE_NAME)))
            .isEqualTo(initialSize);
    }
}
