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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willAnswer;

/**
 * Unit tests for {@link ServiceDeleteById} default method delegation
 * including existence checks and delete operations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServiceDeleteByIdTest {

    /** Test ID value. */
    private static final Integer TEST_ID = 1;

    /** The step the row delete records. */
    private static final String DELETE = "delete";

    /** The step recorded when the cascade begins. */
    private static final String BEGINS = "cascade begins";

    /** The step recorded when the cascade ends. */
    private static final String ENDS = "cascade ends";

    /** Mock output port for delete operations. */
    @Mock
    private OutputPortDeleteById<Integer> mockOutputPortDeleteById;

    /** Mock output port for existence checks. */
    @Mock
    private OutputPortExistsById<Integer> mockOutputPortExistsById;

    /** The service under test. */
    private StubServiceDeleteById service;

    @BeforeEach
    void setUp() {

        service = new StubServiceDeleteById(mockOutputPortDeleteById, mockOutputPortExistsById);
    }

    @Nested
    class DeleteByIdTests {

        @Test
        void shouldDeleteWhenEntityExists() {

            // Arrange
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);

            // Act / Assert
            assertThatCode(() -> service.deleteById(TEST_ID)).doesNotThrowAnyException();
            then(mockOutputPortDeleteById).should().deleteById(TEST_ID);
        }

        @Test
        void shouldThrowNotFoundWhenEntityDoesNotExist() {

            // Arrange
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(false);

            // Act / Assert
            assertThatThrownBy(() -> service.deleteById(TEST_ID)).isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class CascadeTests {

        @Test
        void shouldPerformTheDeleteInsideTheCascadeWhenEntityExists() {

            // Arrange
            final List<String> steps = new ArrayList<>();
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(true);
            willAnswer(invocation -> steps.add(DELETE)).given(mockOutputPortDeleteById).deleteById(TEST_ID);
            final StubServiceDeleteById cascading
                = new StubServiceDeleteById(mockOutputPortDeleteById, mockOutputPortExistsById) {

                    @Override
                    public void cascadeDelete(final Integer id, final Runnable delete) {

                        steps.add(BEGINS);
                        delete.run();
                        steps.add(ENDS);
                    }
                };

            // Act
            cascading.deleteById(TEST_ID);

            // Assert
            assertThat(steps).containsExactly(BEGINS, DELETE, ENDS);
        }

        @Test
        void shouldSkipWhatFollowsTheDeleteWhenEntityDoesNotExist() {

            // Arrange
            final List<Integer> followed = new ArrayList<>();
            given(mockOutputPortExistsById.existsById(TEST_ID)).willReturn(false);
            final StubServiceDeleteById cascading
                = new StubServiceDeleteById(mockOutputPortDeleteById, mockOutputPortExistsById) {

                    @Override
                    public void cascadeDelete(final Integer id, final Runnable delete) {

                        delete.run();
                        followed.add(id);
                    }
                };

            // Act / Assert
            assertThatThrownBy(() -> cascading.deleteById(TEST_ID)).isInstanceOf(NotFoundException.class);
            then(mockOutputPortDeleteById).shouldHaveNoInteractions();
            assertThat(followed).isEmpty();
        }
    }

    /**
     * Stub implementation of ServiceDeleteById for testing.
     */
    private static class StubServiceDeleteById implements ServiceDeleteById<Integer, TestIdentifiable<Integer>> {

        /** The output port for deleting. */
        private final OutputPortDeleteById<Integer> outputPortDeleteById;

        /** The output port for existence checks. */
        private final OutputPortExistsById<Integer> outputPortExistsById;

        StubServiceDeleteById(
            final OutputPortDeleteById<Integer> outputPortDeleteById,
            final OutputPortExistsById<Integer> outputPortExistsById) {

            this.outputPortDeleteById = outputPortDeleteById;
            this.outputPortExistsById = outputPortExistsById;
        }

        @Override
        public OutputPortDeleteById<Integer> getOutputPortDeleteById() {

            return outputPortDeleteById;
        }

        @Override
        public OutputPortExistsById<Integer> getOutputPortExistsById() {

            return outputPortExistsById;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Class<TestIdentifiable<Integer>> getModelClass() {

            return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
        }
    }
}
