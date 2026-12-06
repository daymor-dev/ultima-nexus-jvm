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

package dev.daymor.ultimanexus.jvm.adapter.input.readable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterFindById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterFindByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "7";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 7;

    /** Name of the stub entity returned by the port. */
    private static final String ENTITY_NAME = "TestEntity";

    /** Output prefix for the adapted model result. */
    private static final String OUTPUT_PREFIX = "found:";

    /** Expected output after the full pipeline. */
    private static final String EXPECTED_OUTPUT = OUTPUT_PREFIX + ENTITY_NAME;

    private static
        InputPortFindById<Integer, TestIdentifiable<Integer>> createInputPort(final TestIdentifiable<Integer> entity) {

        return new InputPortFindById<>() {

            @Override
            public OutputPortFindById<Integer, TestIdentifiable<Integer>> getOutputPortFindById() {

                return null;
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }

            @Override
            public TestIdentifiable<Integer> findById(final Integer id) {

                return entity;
            }
        };
    }

    private static InputAdapterFindById<String, Integer, TestIdentifiable<Integer>, String> createAdapter(
        final TestIdentifiable<Integer> entity) {

        return new InputAdapterFindById<>() {

            @Override
            public InputPortFindById<Integer, TestIdentifiable<Integer>> getInputPortFindById() {

                return createInputPort(entity);
            }

            @Override
            public Adaptable<String, Integer, String> findByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<TestIdentifiable<Integer>, String, String> findByIdOutputAdapters() {

                return Adaptable.from(e -> OUTPUT_PREFIX + e.name());
            }
        };
    }

    @Nested
    class FindByIdTests {

        @Test
        void shouldReturnAdaptedOutputWhenEntityFound() {

            // Arrange
            final TestIdentifiable<Integer> entity = new TestIdentifiable<>(ADAPTED_ID, ENTITY_NAME);
            final InputAdapterFindById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(entity);

            // Act
            final String result = adapter.findById(STRING_ID);

            // Assert
            assertThat(result).isEqualTo(EXPECTED_OUTPUT);
        }
    }

    @Nested
    class FindModelByIdTests {

        @Test
        void shouldDelegateToInputPortWhenCalled() {

            // Arrange
            final TestIdentifiable<Integer> entity = new TestIdentifiable<>(ADAPTED_ID, ENTITY_NAME);
            final InputAdapterFindById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(entity);

            // Act
            final TestIdentifiable<Integer> result = adapter.findModelById(ADAPTED_ID);

            // Assert
            assertThat(result).isEqualTo(entity);
        }
    }
}
