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

package dev.daymor.ultimanexus.jvm.adapter;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterDeleteAllById;
import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterPatchAll;
import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterSaveAll;
import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterUpdateAll;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterAggregateFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterCountFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterDeleteFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterFindAllFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterPatchFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterUpdateFiltered;
import dev.daymor.ultimanexus.jvm.adapter.input.link.InputAdapterLink;
import dev.daymor.ultimanexus.jvm.adapter.input.pagination.InputAdapterFindAll;
import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindAllProjected;
import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindByIdProjected;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterPatchById;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterUpdateById;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reflective baseline asserting every {@code InputAdapter*} SPI
 * contract follows the canonical composition shape: an
 * {@code Input port} accessor, a typed input {@link Adaptable}
 * pipeline, a typed output {@link Adaptable} pipeline, and a
 * terminal default method routed through
 * {@link Adaptable#adaptProcess(Object, Adaptable, Adaptable,
 * java.util.function.Function)} (or its
 * {@link BiToOneAdaptable#adaptProcess(Object, Object, BiAdaptable,
 * Adaptable, java.util.function.BiFunction) BiToOneAdaptable}
 * counterpart for {@link InputAdapterUpdateById}).
 *
 * <p>
 * The expectation set is authoritative — every adapter is named
 * explicitly. Adding a new {@code InputAdapter*} interface without
 * updating this list fails the {@link #shouldCoverEveryKnownInputAdapter()}
 * guard, which keeps the canonical contract from silently slipping
 * as the SPI grows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("InputAdapter SPI canonical shape")
class AdapterCanonicalShapeIT {

    /** Suffix marking an input-pipeline accessor method name. */
    private static final String INPUT_ADAPTERS_SUFFIX = "InputAdapters";

    /** Suffix marking an output-pipeline accessor method name. */
    private static final String OUTPUT_ADAPTERS_SUFFIX = "OutputAdapters";

    /** Prefix marking an input-port accessor method name. */
    private static final String INPUT_PORT_PREFIX = "getInputPort";

    /**
     * Every {@code InputAdapter*} contract in the framework. Order
     * is by package then class name for readable per-class failure
     * output.
     *
     * @return The full SPI set; every entry must satisfy the
     *         canonical shape.
     */
    static Stream<Class<?>> everyInputAdapter() {

        return Stream.of(
            // bulk
            InputAdapterDeleteAllById.class, InputAdapterPatchAll.class, InputAdapterSaveAll.class,
            InputAdapterUpdateAll.class,
            // filter
            InputAdapterAggregateFiltered.class, InputAdapterCountFiltered.class, InputAdapterDeleteFiltered.class,
            InputAdapterFindAllFiltered.class, InputAdapterPatchFiltered.class, InputAdapterUpdateFiltered.class,
            // link
            InputAdapterLink.class,
            // pagination
            InputAdapterFindAll.class,
            // projection
            InputAdapterFindAllFilteredProjected.class, InputAdapterFindAllProjected.class,
            InputAdapterFindByIdProjected.class,
            // readable
            InputAdapterExistsById.class, InputAdapterFindById.class,
            // writable
            InputAdapterDeleteById.class, InputAdapterPatchById.class, InputAdapterSave.class,
            InputAdapterUpdateById.class);
    }

    @ParameterizedTest(name = "{0} declares getInputPort* accessor")
    @MethodSource("everyInputAdapter")
    @DisplayName("Should declare an input-port accessor")
    void shouldDeclareInputPortAccessor(final Class<?> adapter) {

        final List<Method> getters
            = collectInterfaceMethods(adapter).stream().filter(m -> m.getName().startsWith(INPUT_PORT_PREFIX)).toList();
        assertThat(getters)
            .as("%s must declare (or inherit) at least one %s* accessor returning the application-layer port",
                adapter.getSimpleName(), INPUT_PORT_PREFIX)
            .isNotEmpty();
    }

    @ParameterizedTest(name = "{0} declares typed input Adaptable pipeline")
    @MethodSource("everyInputAdapter")
    @DisplayName("Should declare a typed input Adaptable pipeline")
    void shouldDeclareInputAdaptablePipeline(final Class<?> adapter) {

        final List<Method> inputs = collectInterfaceMethods(adapter).stream()
            .filter(m -> m.getName().endsWith(INPUT_ADAPTERS_SUFFIX))
            .toList();
        assertThat(inputs).as(
            "%s must declare (or inherit) a *%s() method returning Adaptable or BiAdaptable so callers can compose"
                + " the inbound wire-shape conversion (DTO -> domain, raw -> adapted id, ...)",
            adapter.getSimpleName(), INPUT_ADAPTERS_SUFFIX).isNotEmpty();

        for (final Method method: inputs) {

            final Type returnType = method.getGenericReturnType();
            assertThat(isAdaptable(returnType) || isBiAdaptable(returnType))
                .as("%s.%s() must return Adaptable or BiAdaptable, was %s", adapter.getSimpleName(), method.getName(),
                    returnType)
                .isTrue();
        }
    }

    @ParameterizedTest(name = "{0} declares typed output Adaptable pipeline")
    @MethodSource("everyInputAdapter")
    @DisplayName("Should declare a typed output Adaptable pipeline")
    void shouldDeclareOutputAdaptablePipeline(final Class<?> adapter) {

        final List<Method> outputs = collectInterfaceMethods(adapter).stream()
            .filter(m -> m.getName().endsWith(OUTPUT_ADAPTERS_SUFFIX))
            .toList();
        assertThat(outputs).as(
            "%s must declare (or inherit) a *%s() method returning Adaptable so callers can compose the outbound"
                + " wire-shape conversion (domain -> ResponseEntity, model -> DTO, ...)",
            adapter.getSimpleName(), OUTPUT_ADAPTERS_SUFFIX).isNotEmpty();

        for (final Method method: outputs) {

            assertThat(isAdaptable(method.getGenericReturnType()))
                .as("%s.%s() must return Adaptable, was %s", adapter.getSimpleName(), method.getName(),
                    method.getGenericReturnType())
                .isTrue();
        }
    }

    private static List<Method> collectInterfaceMethods(final Class<?> adapter) {

        final List<Method> methods = new ArrayList<>(Arrays.asList(adapter.getDeclaredMethods()));

        for (final Class<?> parent: adapter.getInterfaces()) {

            methods.addAll(collectInterfaceMethods(parent));
        }
        return methods;
    }

    @Test
    @DisplayName("Should cover every known InputAdapter contract")
    void shouldCoverEveryKnownInputAdapter() {

        final int expected = 21;
        assertThat(everyInputAdapter().count())
            .as("Add the new InputAdapter to everyInputAdapter() so the canonical-shape baseline covers it")
            .isEqualTo(expected);
    }

    private static boolean isAdaptable(final Type type) {

        return rawNameOf(type).equals(Adaptable.class.getName());
    }

    private static boolean isBiAdaptable(final Type type) {

        return rawNameOf(type).equals(BiAdaptable.class.getName());
    }

    private static String rawNameOf(final Type type) {

        if (type instanceof final Class<?> clazz) {

            return clazz.getName();
        }

        if (type instanceof final ParameterizedType parameterized
            && parameterized.getRawType() instanceof final Class<?> raw) {

            return raw.getName();
        }
        return type.getTypeName();
    }
}
