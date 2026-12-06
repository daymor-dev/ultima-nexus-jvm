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
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ServiceSave} default method delegation to the
 * output port.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServiceSaveTest {

    /** Mock output port for save operations. */
    @Mock
    private OutputPortSave<TestIdentifiable<Integer>> mockOutputPortSave;

    /** The service under test. */
    private StubServiceSave service;

    @BeforeEach
    void setUp() {

        service = new StubServiceSave(mockOutputPortSave);
    }

    @Nested
    class SaveTests {

        @Test
        void shouldSaveWhenModelHasNoId() {

            // Arrange — the service writes through saveVersioned, which is the single seam every
            // write takes so the freshness headers can be read from the same transaction.
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(null);
            final TestIdentifiable<Integer> saved = new TestIdentifiable<>(1);
            given(mockOutputPortSave.saveVersioned(model)).willReturn(VersionedResult.of(saved));

            // Act
            final TestIdentifiable<Integer> result = service.save(model);

            // Assert
            assertThat(result).isSameAs(saved);
            then(mockOutputPortSave).should().saveVersioned(model);
        }

        @Test
        void shouldThrowInvalidInputWhenModelAlreadyHasId() {

            // Arrange
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(1);

            // Act / Assert
            assertThatThrownBy(() -> service.save(model)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("TestIdentifiable");
        }
    }

    @Nested
    class PreparationTests {

        @Test
        void shouldStorePreparedModelWhenServiceSetsServerManagedValues() {

            // Arrange
            final TestIdentifiable<Integer> requested = new TestIdentifiable<>(null, "requested");
            final TestIdentifiable<Integer> prepared = new TestIdentifiable<>(null, "prepared");
            final TestIdentifiable<Integer> saved = new TestIdentifiable<>(1);
            final ServiceSave<Integer, TestIdentifiable<Integer>> preparing
                = new PreparingServiceSave(mockOutputPortSave, prepared);
            given(mockOutputPortSave.saveVersioned(prepared)).willReturn(VersionedResult.of(saved));

            // Act
            final TestIdentifiable<Integer> result = preparing.save(requested);

            // Assert
            assertThat(result).isSameAs(saved);
            then(mockOutputPortSave).should().saveVersioned(prepared);
        }

        @Test
        void shouldAcceptSuppliedIdWhenStoreDoesNotAssignIt() {

            // Arrange
            final TestIdentifiable<Integer> model = new TestIdentifiable<>(7);
            final ServiceSave<Integer, TestIdentifiable<Integer>> suppliedId
                = new SuppliedIdServiceSave(mockOutputPortSave);
            given(mockOutputPortSave.saveVersioned(model)).willReturn(VersionedResult.of(model));

            // Act
            final TestIdentifiable<Integer> result = suppliedId.save(model);

            // Assert
            assertThat(result).isSameAs(model);
        }
    }

    /**
     * Stub service whose create stores a fixed prepared model.
     */
    private static final class PreparingServiceSave extends StubServiceSave {

        /** The model every create is prepared into. */
        private final TestIdentifiable<Integer> prepared;

        PreparingServiceSave(
            final OutputPortSave<TestIdentifiable<Integer>> outputPortSave, final TestIdentifiable<Integer> prepared) {

            super(outputPortSave);
            this.prepared = prepared;
        }

        @Override
        public TestIdentifiable<Integer> prepareCreate(final TestIdentifiable<Integer> model) {

            return prepared;
        }
    }

    /**
     * Stub service for an entity whose client supplies the identifier.
     */
    private static final class SuppliedIdServiceSave extends StubServiceSave {

        SuppliedIdServiceSave(final OutputPortSave<TestIdentifiable<Integer>> outputPortSave) {

            super(outputPortSave);
        }

        @Override
        public boolean storeAssignsId() {

            return false;
        }
    }

    /**
     * Stub implementation of ServiceSave for testing.
     */
    private static class StubServiceSave implements ServiceSave<Integer, TestIdentifiable<Integer>> {

        /** The output port. */
        private final OutputPortSave<TestIdentifiable<Integer>> outputPortSave;

        StubServiceSave(final OutputPortSave<TestIdentifiable<Integer>> outputPortSave) {

            this.outputPortSave = outputPortSave;
        }

        @Override
        public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

            return outputPortSave;
        }

        @SuppressWarnings("unchecked")
        @Override
        public Class<TestIdentifiable<Integer>> getModelClass() {

            return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
        }
    }
}
