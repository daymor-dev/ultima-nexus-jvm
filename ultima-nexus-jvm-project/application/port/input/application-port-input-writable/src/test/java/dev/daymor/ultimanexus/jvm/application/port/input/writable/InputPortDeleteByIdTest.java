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

package dev.daymor.ultimanexus.jvm.application.port.input.writable;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortDeleteById} existence check and
 * deletion.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortDeleteByIdTest {

    /** ID that exists. */
    private static final int EXISTING_ID = 1;

    /** ID that does not exist. */
    private static final int MISSING_ID = 999;

    private static InputPortDeleteById<Integer, TestIdentifiable<Integer>> createPort(
        final boolean exists, final AtomicBoolean deleted) {

        return new InputPortDeleteById<>() {

            @Override
            public OutputPortDeleteById<Integer> getOutputPortDeleteById() {

                return id -> deleted.set(true);
            }

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return id -> exists;
            }

            @Override
            @SuppressWarnings("unchecked")
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }
        };
    }

    @Nested
    class DeleteByIdTests {

        @Test
        void shouldDeleteWhenEntityExists() {

            // Arrange
            final AtomicBoolean deleted = new AtomicBoolean(false);
            final InputPortDeleteById<Integer, TestIdentifiable<Integer>> port = createPort(true, deleted);

            // Act
            port.deleteById(EXISTING_ID);

            // Assert
            assertThat(deleted).isTrue();
        }

        @Test
        void shouldThrowNotFoundExceptionWhenMissing() {

            // Arrange
            final AtomicBoolean deleted = new AtomicBoolean(false);
            final InputPortDeleteById<Integer, TestIdentifiable<Integer>> port = createPort(false, deleted);

            // Act / Assert
            assertThatThrownBy(() -> port.deleteById(MISSING_ID)).isInstanceOf(NotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_ID));
            assertThat(deleted).isFalse();
        }
    }
}
