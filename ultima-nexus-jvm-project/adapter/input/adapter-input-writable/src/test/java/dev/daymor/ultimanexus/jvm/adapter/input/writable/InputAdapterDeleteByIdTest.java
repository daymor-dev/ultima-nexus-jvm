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

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterDeleteById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterDeleteByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "55";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 55;

    /** Output value returned after deletion. */
    private static final String DELETED_OUTPUT = "deleted";

    private static InputPortDeleteById<Integer, TestIdentifiable<Integer>> createPort(final AtomicInteger deletedId) {

        return new InputPortDeleteById<>() {

            @Override
            public OutputPortDeleteById<Integer> getOutputPortDeleteById() {

                return null;
            }

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return null;
            }

            @Override
            @SuppressWarnings("unchecked")
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }

            @Override
            public void deleteById(final Integer id) {

                deletedId.set(id);
            }
        };
    }

    private static InputAdapterDeleteById<String, Integer, TestIdentifiable<Integer>, String> createAdapter(
        final AtomicInteger deletedId) {

        return new InputAdapterDeleteById<>() {

            @Override
            public InputPortDeleteById<Integer, TestIdentifiable<Integer>> getInputPortDeleteById() {

                return createPort(deletedId);
            }

            @Override
            public Adaptable<String, Integer, String> deleteByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<Void, String, String> deleteByIdOutputAdapters() {

                return Adaptable.from(v -> DELETED_OUTPUT);
            }
        };
    }

    @Nested
    class DeleteByIdTests {

        @Test
        void shouldReturnAdaptedOutputWhenDeleteSucceeds() {

            // Arrange
            final AtomicInteger deletedId = new AtomicInteger(-1);
            final InputAdapterDeleteById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(deletedId);

            // Act
            final String result = adapter.deleteById(STRING_ID);

            // Assert
            assertThat(result).isEqualTo(DELETED_OUTPUT);
            assertThat(deletedId.get()).isEqualTo(ADAPTED_ID);
        }
    }

    @Nested
    class DeleteModelByIdTests {

        @Test
        void shouldDelegateToInputPortAndReturnNullWhenCalled() {

            // Arrange
            final AtomicInteger deletedId = new AtomicInteger(-1);
            final InputAdapterDeleteById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(deletedId);

            // Act
            final Void result = adapter.deleteModelById(ADAPTED_ID);

            // Assert
            assertThat(result).isNull();
            assertThat(deletedId.get()).isEqualTo(ADAPTED_ID);
        }
    }
}
