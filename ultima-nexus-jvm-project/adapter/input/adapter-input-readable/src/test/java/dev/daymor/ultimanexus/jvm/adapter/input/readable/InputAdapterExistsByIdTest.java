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
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterExistsById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterExistsByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "42";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 42;

    /** Output prefix for the adapted boolean result. */
    private static final String RESULT_PREFIX = "exists:";

    /** Expected output when entity exists. */
    private static final String EXISTS_TRUE = RESULT_PREFIX + true;

    /** Expected output when entity does not exist. */
    private static final String EXISTS_FALSE = RESULT_PREFIX + false;

    private static InputAdapterExistsById<String, Integer, String> createAdapter(final boolean exists) {

        return new InputAdapterExistsById<>() {

            @Override
            public InputPortExistsById<Integer> getInputPortExistsById() {

                return new InputPortExistsById<>() {

                    @Override
                    public OutputPortExistsById<Integer> getOutputPortExistsById() {

                        return null;
                    }

                    @Override
                    public boolean existsById(final Integer id) {

                        return exists;
                    }
                };
            }

            @Override
            public Adaptable<String, Integer, String> existsByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<Boolean, String, String> existsByIdOutputAdapters() {

                return Adaptable.from(b -> RESULT_PREFIX + b);
            }
        };
    }

    @Nested
    class ExistsByIdTests {

        @Test
        void shouldReturnTrueOutputWhenEntityExists() {

            // Arrange
            final InputAdapterExistsById<String, Integer, String> adapter = createAdapter(true);

            // Act
            final String result = adapter.existsById(STRING_ID);

            // Assert
            assertThat(result).isEqualTo(EXISTS_TRUE);
        }

        @Test
        void shouldReturnFalseOutputWhenEntityDoesNotExist() {

            // Arrange
            final InputAdapterExistsById<String, Integer, String> adapter = createAdapter(false);

            // Act
            final String result = adapter.existsById(STRING_ID);

            // Assert
            assertThat(result).isEqualTo(EXISTS_FALSE);
        }
    }

    @Nested
    class IsModelPresentByIdTests {

        @Test
        void shouldDelegateToInputPortWhenCalled() {

            // Arrange
            final InputAdapterExistsById<String, Integer, String> adapter = createAdapter(true);

            // Act
            final boolean result = adapter.isModelPresentById(ADAPTED_ID);

            // Assert
            assertThat(result).isTrue();
        }
    }
}
