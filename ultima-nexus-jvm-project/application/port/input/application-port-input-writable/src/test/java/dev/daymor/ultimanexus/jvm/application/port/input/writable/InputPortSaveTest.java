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
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortSave} ID-null validation and
 * persistence delegation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortSaveTest {

    /** ID assigned by the output port after save. */
    private static final int SAVED_ID = 42;

    /** Name of the test entity. */
    private static final String ENTITY_NAME = "Test";

    private static InputPortSave<Integer, TestIdentifiable<Integer>> createPort() {

        return new InputPortSave<>() {

            @Override
            public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

                return model -> new TestIdentifiable<>(SAVED_ID, model.name());
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }
        };
    }

    @Nested
    class SaveTests {

        @Test
        void shouldSaveAndReturnEntityWhenIdIsNull() {

            // Arrange
            final InputPortSave<Integer, TestIdentifiable<Integer>> port = createPort();
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(null, ENTITY_NAME);

            // Act
            final TestIdentifiable<Integer> result = port.save(model);

            // Assert
            assertThat(result.getId()).isEqualTo(SAVED_ID);
            assertThat(result.name()).isEqualTo(ENTITY_NAME);
        }

        @Test
        void shouldThrowInvalidInputWhenIdIsNotNull() {

            // Arrange
            final InputPortSave<Integer, TestIdentifiable<Integer>> port = createPort();
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(SAVED_ID, ENTITY_NAME);

            // Act / Assert
            assertThatThrownBy(() -> port.save(model)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("TestIdentifiable")
                .hasMessageContaining("already have an ID");
        }
    }
}
