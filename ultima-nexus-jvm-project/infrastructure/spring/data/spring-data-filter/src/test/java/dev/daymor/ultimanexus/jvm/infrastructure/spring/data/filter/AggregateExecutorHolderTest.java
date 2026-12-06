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
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests covering the unwired-holder diagnostic on
 * {@link AggregateExecutorHolder#execute}.
 *
 * <p>
 * The bridge is a static singleton: its sole error branch fires
 * when an aggregate read is issued before the framework's filter
 * auto-configuration has captured an
 * {@code EntityManagerFactory}. The class keeps its wiring in two static
 * fields — the set of captured factories and the newest of them — so both are
 * cleared via reflection in {@link #clearHolder()} and restored in
 * {@link #restoreHolder()}, making the unwired state deterministic without
 * leaking it into another test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Reflective field access is the intended technique for resetting the static holder between tests.
@SuppressWarnings("PMD.AvoidAccessibilityAlteration")
class AggregateExecutorHolderTest {

    /** The set of captured factories on the class under test. */
    private static final String FACTORIES_FIELD = "FACTORIES";

    /** The most recently captured factory on the class under test. */
    private static final String NEWEST_FIELD = "newest";

    /** Sample entity class the aggregate targets — only its simple name is used in the diagnostic. */
    private static final Class<Object> ENTITY_CLASS = Object.class;

    /** The captured factories, saved before each test and restored after. */
    private final Set<Object> originalFactories = new LinkedHashSet<>();

    /** The newest captured factory, saved before each test and restored after. */
    private @Nullable Object originalNewest;

    @BeforeEach
    void clearHolder() throws ReflectiveOperationException {

        originalFactories.addAll(factories());
        originalNewest = read(NEWEST_FIELD);
        factories().clear();
        write(NEWEST_FIELD, null);
    }

    @AfterEach
    void restoreHolder() throws ReflectiveOperationException {

        factories().clear();
        factories().addAll(originalFactories);
        write(NEWEST_FIELD, originalNewest);
    }

    @Test
    void shouldThrowDiagnosticIllegalStateWhenHolderIsUnwired() {

        // Arrange
        final AggregateRequest aggregate
            = AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of());
        final FilterRequest filter = FilterRequest.empty();
        final InverseRelationshipRegistry registry = InverseRelationshipRegistry.empty();

        // Act / Assert
        assertThatThrownBy(() -> AggregateExecutorHolder.execute(ENTITY_CLASS, aggregate, filter, registry, null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("AggregateExecutorHolder is not wired")
            .hasMessageContaining(ENTITY_CLASS.getSimpleName())
            .hasMessageContaining("configuration-spring-filter");
    }

    @SuppressWarnings("unchecked")
    private static Collection<Object> factories() throws ReflectiveOperationException {

        return (Collection<Object>) read(FACTORIES_FIELD);
    }

    private static @Nullable Object read(final String name) throws ReflectiveOperationException {

        final Field field = AggregateExecutorHolder.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static void write(final String name, final @Nullable Object value) throws ReflectiveOperationException {

        final Field field = AggregateExecutorHolder.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }
}
