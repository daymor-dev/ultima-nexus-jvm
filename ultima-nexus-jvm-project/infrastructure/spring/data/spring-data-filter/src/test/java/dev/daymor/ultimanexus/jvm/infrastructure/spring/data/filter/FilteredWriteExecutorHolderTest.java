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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.function.Function;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests covering the unwired-registry diagnostic on
 * {@link FilteredWriteExecutorHolder#execute}.
 *
 * <p>
 * The bridge keeps every registered {@link EntityManagerFactory} in a
 * static registry. Its error branch fires when a predicate-driven bulk
 * write is issued before the framework's filter auto-configuration has
 * registered one. The registry is emptied via reflection in
 * {@link #clearRegistry()} and restored in {@link #restoreRegistry()}
 * so the unwired state is deterministic and other tests are unaffected.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Reflective field access is the intended technique for resetting the static registry between tests.
@SuppressWarnings("PMD.AvoidAccessibilityAlteration")
class FilteredWriteExecutorHolderTest {

    /** Static registry field on the class under test. */
    private static final String FACTORIES_FIELD = "FACTORIES";

    /** Factories registered before each test, restored after. */
    private final Collection<EntityManagerFactory> saved = new ArrayList<>();

    @BeforeEach
    void clearRegistry() throws ReflectiveOperationException {

        final Collection<EntityManagerFactory> registry = registry();
        saved.addAll(registry);
        registry.clear();
    }

    @AfterEach
    void restoreRegistry() throws ReflectiveOperationException {

        registry().addAll(saved);
    }

    @Test
    void shouldThrowDiagnosticIllegalStateWhenNoFactoryIsRegistered() {

        // Arrange
        final Function<EntityManager, Integer> work = entityManager -> 1;

        // Act / Assert
        assertThatThrownBy(() -> FilteredWriteExecutorHolder.execute(work)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("FilteredWriteExecutorHolder is not wired")
            .hasMessageContaining("configuration-spring-filter");
    }

    @SuppressWarnings("unchecked")
    private static Collection<EntityManagerFactory> registry() throws ReflectiveOperationException {

        final Field field = FilteredWriteExecutorHolder.class.getDeclaredField(FACTORIES_FIELD);
        field.setAccessible(true);
        return (Collection<EntityManagerFactory>) field.get(null);
    }
}
