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

package dev.daymor.ultimanexus.jvm.application.port.input.readable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputPortExistsById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortExistsByIdTest {

    /** ID that exists in the stub. */
    private static final int EXISTING_ID = 1;

    /** ID that does not exist in the stub. */
    private static final int MISSING_ID = 999;

    private static InputPortExistsById<Integer> createPort(final boolean exists) {

        return new InputPortExistsById<>() {

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return id -> exists;
            }
        };
    }

    @Nested
    class ExistsByIdTests {

        @Test
        void shouldReturnTrueWhenEntityExists() {

            // Arrange
            final InputPortExistsById<Integer> port = createPort(true);

            // Act
            final boolean result = port.existsById(EXISTING_ID);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnFalseWhenEntityDoesNotExist() {

            // Arrange
            final InputPortExistsById<Integer> port = createPort(false);

            // Act
            final boolean result = port.existsById(MISSING_ID);

            // Assert
            assertThat(result).isFalse();
        }
    }
}
