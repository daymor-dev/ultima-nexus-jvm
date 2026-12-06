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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterUpdateById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterUpdateByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "10";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 10;

    /** Input body name for the update. */
    private static final String INPUT_NAME = "Updated";

    /** Name returned after the update operation. */
    private static final String UPDATED_NAME = "Updated-10";

    /** Output prefix for the adapted result. */
    private static final String OUTPUT_PREFIX = "updated:";

    /** Expected output after the full pipeline. */
    private static final String EXPECTED_OUTPUT = OUTPUT_PREFIX + UPDATED_NAME;

    private static InputPortUpdateById<Integer, TestIdentifiable<Integer>> createPort() {

        return new InputPortUpdateById<>() {

            @Override
            public OutputPortUpdateById<Integer, TestIdentifiable<Integer>> getOutputPortUpdateById() {

                return null;
            }

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return null;
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }

            @Override
            public TestIdentifiable<Integer> updateById(final Integer id, final TestIdentifiable<Integer> model) {

                return new TestIdentifiable<>(id, model.name() + "-" + id);
            }
        };
    }

    private static InputAdapterUpdateById<String, Integer, String, TestIdentifiable<Integer>, String> createAdapter() {

        return new InputAdapterUpdateById<>() {

            @Override
            public InputPortUpdateById<Integer, TestIdentifiable<Integer>> getInputPortUpdateById() {

                return createPort();
            }

            @Override
            public BiAdaptable<String, String, Integer, TestIdentifiable<Integer>, String> updateByIdInputAdapters() {

                return BiAdaptable.from(Integer::parseInt, name -> new TestIdentifiable<>(ADAPTED_ID, name));
            }

            @Override
            public Adaptable<TestIdentifiable<Integer>, String, String> updateByIdOutputAdapters() {

                return Adaptable.from(e -> OUTPUT_PREFIX + e.name());
            }
        };
    }

    @Nested
    class UpdateByIdTests {

        @Test
        void shouldReturnAdaptedOutputWhenUpdateSucceeds() {

            // Arrange
            final InputAdapterUpdateById<String, Integer, String, TestIdentifiable<Integer>, String> adapter
                = createAdapter();

            // Act
            final String result = adapter.updateById(STRING_ID, INPUT_NAME);

            // Assert
            assertThat(result).isEqualTo(EXPECTED_OUTPUT);
        }
    }

    @Nested
    class UpdateModelByIdTests {

        @Test
        void shouldDelegateToInputPortWhenCalled() {

            // Arrange
            final InputAdapterUpdateById<String, Integer, String, TestIdentifiable<Integer>, String> adapter
                = createAdapter();
            final TestIdentifiable<Integer> entity = new TestIdentifiable<>(ADAPTED_ID, INPUT_NAME);

            // Act
            final TestIdentifiable<Integer> result = adapter.updateModelById(ADAPTED_ID, entity);

            // Assert
            assertThat(result.name()).isEqualTo(UPDATED_NAME);
        }
    }
}
