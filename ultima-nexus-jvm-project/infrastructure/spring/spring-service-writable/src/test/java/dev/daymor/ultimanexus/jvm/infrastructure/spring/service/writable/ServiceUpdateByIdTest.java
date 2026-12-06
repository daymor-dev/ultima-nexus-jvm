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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ServiceUpdateById} default method delegation
 * including existence checks and update operations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServiceUpdateByIdTest {

    /** Test ID value. */
    private static final Integer TEST_ID = 1;

    /** The expected entity class name in error messages. */
    private static final String ENTITY_NAME = "TestIdentifiable";

    /** Mock output port for update operations. */
    @Mock
    private OutputPortUpdateById<Integer, TestIdentifiable<Integer>> mockOutputPortUpdateById;

    /** Mock output port for existence checks. */
    @Mock
    private OutputPortExistsById<Integer> mockOutputPortExistsById;

    /** The service under test. */
    private StubServiceUpdateById service;

    @BeforeEach
    void setUp() {

        service = new StubServiceUpdateById(mockOutputPortUpdateById, mockOutputPortExistsById);
    }

    @Nested
    class UpdateByIdTests {

        @Test
        void shouldUpdateWhenValidIdAndEntityExists() {

            // Arrange — the service writes through updateByIdVersioned, which is the single seam every
            // write takes so the freshness headers can be read from the same transaction.
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(TEST_ID);
            final TestIdentifiable<Integer> updated = new TestIdentifiable<>(TEST_ID);
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);
            given(mockOutputPortUpdateById.updateByIdVersioned(TEST_ID, model)).willReturn(VersionedResult.of(updated));

            // Act
            final TestIdentifiable<Integer> result = service.updateById(TEST_ID, model);

            // Assert
            assertThat(result).isSameAs(updated);
            then(mockOutputPortUpdateById).should().updateByIdVersioned(TEST_ID, model);
        }

        @Test
        void shouldUpdateTheAddressedRowWhenTheModelOmitsItsId() {

            // Arrange — the addressed id is authoritative, so a model without its own id replaces the addressed row
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(null);
            final TestIdentifiable<Integer> updated = new TestIdentifiable<>(TEST_ID);
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);
            given(mockOutputPortUpdateById.updateByIdVersioned(TEST_ID, model)).willReturn(VersionedResult.of(updated));

            // Act
            final TestIdentifiable<Integer> result = service.updateById(TEST_ID, model);

            // Assert
            assertThat(result).isSameAs(updated);
        }

        @Test
        void shouldThrowInvalidInputWhenIdsMismatch() {

            // Arrange
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(2);
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);

            // Act / Assert
            assertThatThrownBy(() -> service.updateById(TEST_ID, model)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining(ENTITY_NAME);
        }

        @Test
        void shouldThrowNotFoundWhenEntityDoesNotExist() {

            // Arrange
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(TEST_ID);
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(false);

            // Act / Assert
            assertThatThrownBy(() -> service.updateById(TEST_ID, model)).isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class PreparationTests {

        @Test
        void shouldStorePreparedReplacementWhenServiceCarriesServerManagedValuesOver() {

            // Arrange
            final TestIdentifiable<Integer> requested = new TestIdentifiable<>(TEST_ID, "requested");
            final TestIdentifiable<Integer> prepared = new TestIdentifiable<>(TEST_ID, "prepared");
            final TestIdentifiable<Integer> updated = new TestIdentifiable<>(TEST_ID);
            final ServiceUpdateById<Integer, TestIdentifiable<Integer>> preparing
                = new PreparingServiceUpdateById(mockOutputPortUpdateById, mockOutputPortExistsById, prepared);
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);
            given(mockOutputPortUpdateById.updateByIdVersioned(TEST_ID, prepared))
                .willReturn(VersionedResult.of(updated));

            // Act
            final TestIdentifiable<Integer> result = preparing.updateById(TEST_ID, requested);

            // Assert
            assertThat(result).isSameAs(updated);
            then(mockOutputPortUpdateById).should().updateByIdVersioned(TEST_ID, prepared);
        }
    }

    /**
     * Stub service whose replacement stores a fixed prepared model.
     */
    private static final class PreparingServiceUpdateById extends StubServiceUpdateById {

        /** The model every replacement is prepared into. */
        private final TestIdentifiable<Integer> prepared;

        PreparingServiceUpdateById(
            final OutputPortUpdateById<Integer, TestIdentifiable<Integer>> outputPortUpdateById,
            final OutputPortExistsById<Integer> outputPortExistsById, final TestIdentifiable<Integer> prepared) {

            super(outputPortUpdateById, outputPortExistsById);
            this.prepared = prepared;
        }

        @Override
        public TestIdentifiable<Integer> prepareUpdate(final Integer id, final TestIdentifiable<Integer> model) {

            return prepared;
        }
    }

    /**
     * Stub implementation of ServiceUpdateById for testing.
     */
    private static class StubServiceUpdateById implements ServiceUpdateById<Integer, TestIdentifiable<Integer>> {

        /** The output port for updating. */
        private final OutputPortUpdateById<Integer, TestIdentifiable<Integer>> outputPortUpdateById;

        /** The output port for existence checks. */
        private final OutputPortExistsById<Integer> outputPortExistsById;

        StubServiceUpdateById(
            final OutputPortUpdateById<Integer, TestIdentifiable<Integer>> outputPortUpdateById,
            final OutputPortExistsById<Integer> outputPortExistsById) {

            this.outputPortUpdateById = outputPortUpdateById;
            this.outputPortExistsById = outputPortExistsById;
        }

        @Override
        public OutputPortUpdateById<Integer, TestIdentifiable<Integer>> getOutputPortUpdateById() {

            return outputPortUpdateById;
        }

        @Override
        public OutputPortExistsById<Integer> getOutputPortExistsById() {

            return outputPortExistsById;
        }

        @SuppressWarnings("unchecked")
        @Override
        public Class<TestIdentifiable<Integer>> getModelClass() {

            return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
        }
    }
}
