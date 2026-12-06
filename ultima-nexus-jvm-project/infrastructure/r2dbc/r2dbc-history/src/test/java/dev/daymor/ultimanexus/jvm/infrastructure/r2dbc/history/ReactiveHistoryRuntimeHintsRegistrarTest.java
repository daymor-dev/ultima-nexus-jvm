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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies {@link ReactiveHistoryRuntimeHintsRegistrar} registers the schema script
 * {@link ReactiveHistorySchemaInitializer} loads by a {@code classpath:} location.
 *
 * <p>
 * Regression here surfaces only in a native image: the script is loaded through
 * a path built from a string constant, which the closed-world analysis cannot
 * see, so an unregistered script is simply absent and the application fails at
 * start-up with {@code No schema scripts found at location ...} while every
 * JVM test stays green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveHistoryRuntimeHintsRegistrarTest {

    /** The script's path inside the jar. */
    private static final String SCHEMA_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/history/entity-history-schema.sql";

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final ReactiveHistoryRuntimeHintsRegistrar registrar = new ReactiveHistoryRuntimeHintsRegistrar();

    @Test
    void shouldRegisterTheSchemaScriptWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, Thread.currentThread().getContextClassLoader());

        // Assert
        assertThat(RuntimeHintsPredicates.resource().forResource(SCHEMA_RESOURCE)).accepts(hints);
    }

    @Test
    void shouldRegisterOnlyPathsPresentOnTheClasspath() {

        // Arrange -- a hint naming a path that does not exist registers nothing useful and would
        // still satisfy the assertion above, so the path itself is checked against the real jar.
        final ClassPathResource resource = new ClassPathResource(SCHEMA_RESOURCE);

        // Act / Assert
        assertThat(resource.exists()).isTrue();
    }
}
