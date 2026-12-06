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

import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortFindById} delegation and not-found
 * handling.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFindByIdTest {

    /** ID of the existing stub entity. */
    private static final int EXISTING_ID = 1;

    /** Name of the existing stub entity. */
    private static final String ENTITY_NAME = "Test";

    /** ID that does not exist. */
    private static final int MISSING_ID = 999;

    private static OutputPortFindById<Integer, TestIdentifiable<Integer>> createOutputPort() {

        return id -> {

            if (id == EXISTING_ID) {

                return Optional.of(new TestIdentifiable<>(EXISTING_ID, ENTITY_NAME));
            }
            return Optional.empty();
        };
    }

    private static InputPortFindById<Integer, TestIdentifiable<Integer>> createPort() {

        return new InputPortFindById<>() {

            @Override
            public OutputPortFindById<Integer, TestIdentifiable<Integer>> getOutputPortFindById() {

                return createOutputPort();
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }
        };
    }

    @Nested
    class FindByIdTests {

        @Test
        void shouldReturnEntityWhenFound() {

            // Arrange
            final InputPortFindById<Integer, TestIdentifiable<Integer>> port = createPort();

            // Act
            final TestIdentifiable<Integer> result = port.findById(EXISTING_ID);

            // Assert
            assertThat(result.getId()).isEqualTo(EXISTING_ID);
            assertThat(result.name()).isEqualTo(ENTITY_NAME);
        }

        @Test
        void shouldThrowNotFoundExceptionWhenMissing() {

            // Arrange
            final InputPortFindById<Integer, TestIdentifiable<Integer>> port = createPort();

            // Act / Assert
            assertThatThrownBy(() -> port.findById(MISSING_ID)).isInstanceOf(NotFoundException.class)
                .hasMessageContaining("TestIdentifiable")
                .hasMessageContaining(String.valueOf(MISSING_ID));
        }
    }
}
