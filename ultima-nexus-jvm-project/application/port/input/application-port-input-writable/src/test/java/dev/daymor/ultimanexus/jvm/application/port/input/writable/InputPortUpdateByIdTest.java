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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortUpdateById} ID validation and
 * existence check.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortUpdateByIdTest {

    /** ID of the existing entity. */
    private static final int EXISTING_ID = 1;

    /** ID that does not exist. */
    private static final int MISSING_ID = 999;

    /** A different ID to trigger mismatch. */
    private static final int OTHER_ID = 2;

    /** Name of the test entity. */
    private static final String ENTITY_NAME = "Updated";

    private static InputPortUpdateById<Integer, TestIdentifiable<Integer>> createPort(final boolean exists) {

        return new InputPortUpdateById<>() {

            @Override
            public OutputPortUpdateById<Integer, TestIdentifiable<Integer>> getOutputPortUpdateById() {

                return (id, model) -> model;
            }

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return id -> exists;
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }
        };
    }

    @Nested
    class UpdateByIdTests {

        @Test
        void shouldUpdateWhenIdMatchesAndEntityExists() {

            // Arrange
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(true);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(EXISTING_ID, ENTITY_NAME);

            // Act
            final TestIdentifiable<Integer> result = port.updateById(EXISTING_ID, model);

            // Assert
            assertThat(result.getId()).isEqualTo(EXISTING_ID);
            assertThat(result.name()).isEqualTo(ENTITY_NAME);
        }

        @Test
        void shouldReplaceWhenTheBodyOmitsItsIdBecauseTheAddressedIdIsAuthoritative() {

            // Arrange
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(true);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(null, ENTITY_NAME);

            // Act
            final TestIdentifiable<Integer> result = port.updateById(EXISTING_ID, model);

            // Assert
            assertThat(result.name()).isEqualTo(ENTITY_NAME);
        }

        @Test
        void shouldAnswerNotFoundWhenTheBodyOmitsItsIdAndTheAddressedRowIsAbsent() {

            // Arrange
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(false);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(null, ENTITY_NAME);

            // Act / Assert
            assertThatThrownBy(() -> port.updateById(MISSING_ID, model)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void shouldThrowInvalidInputWhenIdsMismatch() {

            // Arrange
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(true);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(OTHER_ID, ENTITY_NAME);

            // Act / Assert
            assertThatThrownBy(() -> port.updateById(EXISTING_ID, model)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("different ID");
        }

        @Test
        void shouldAnswerNotFoundNotInvalidInputWhenTheRowIsHiddenFromTheCallerAndTheBodyCarriesAnotherId() {

            // Arrange: a row of another tenant or subject is absent for the port, whatever the body says
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(false);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(OTHER_ID, ENTITY_NAME);

            // Act / Assert
            assertThatThrownBy(() -> port.updateById(EXISTING_ID, model)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void shouldThrowNotFoundWhenEntityDoesNotExist() {

            // Arrange
            final InputPortUpdateById<Integer, TestIdentifiable<Integer>> port = createPort(false);
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(MISSING_ID, ENTITY_NAME);

            // Act / Assert
            assertThatThrownBy(() -> port.updateById(MISSING_ID, model)).isInstanceOf(NotFoundException.class)
                .hasMessageContaining(String.valueOf(MISSING_ID));
        }
    }
}
