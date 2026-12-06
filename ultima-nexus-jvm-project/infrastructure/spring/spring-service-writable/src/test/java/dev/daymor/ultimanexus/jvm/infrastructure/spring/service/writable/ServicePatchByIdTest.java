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

import java.util.Optional;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ServicePatchById} default-method delegation:
 * the transactional {@code applyPatchById} bundle that loads the
 * target, evaluates the precondition, applies the patch via the
 * supplied {@link PatchApplier}, and persists the merged result.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServicePatchByIdTest {

    /** Test ID value. */
    private static final Integer TEST_ID = 1;

    /** Sentinel name carried by the loaded target. */
    private static final String LOADED_NAME = "Loaded";

    /** Sentinel name produced by the applier branches. */
    private static final String MERGED_NAME = "Merged";

    /** Mock output port for find-by-id. */
    @Mock
    private OutputPortFindById<Integer, TestIdentifiable<Integer>> mockOutputPortFindById;

    /** Mock output port for save. */
    @Mock
    private OutputPortSave<TestIdentifiable<Integer>> mockOutputPortSave;

    /** The service under test. */
    private StubServicePatchById service;

    @BeforeEach
    void setUp() {

        service = new StubServicePatchById(mockOutputPortFindById, mockOutputPortSave);
    }

    @Nested
    class ApplyPatchByIdTests {

        // A caller reaching the port's own default would call the four-argument form on the target itself,
        // past the proxy that opens the transaction.
        @Test
        void shouldOpenWritableTransactionWhenCalledWithoutPrecondition() throws NoSuchMethodException {

            // Act
            final Transactional transactional
                = ServicePatchById.class.getMethod("applyPatchById", Comparable.class, Patch.class, PatchApplier.class)
                    .getAnnotation(Transactional.class);

            // Assert
            assertThat(transactional).isNotNull().returns(false, Transactional::readOnly);
        }

        @Test
        void shouldLoadDispatchAndPersistInOneSequence() {

            final TestIdentifiable<Integer> loaded = new TestIdentifiable<>(TEST_ID, LOADED_NAME);
            final TestIdentifiable<Integer> merged = new TestIdentifiable<>(TEST_ID, MERGED_NAME);
            final Patch patch = new MergeDtoPatch<>(new TestIdentifiable<>(TEST_ID, MERGED_NAME));
            final PatchApplier<TestIdentifiable<Integer>> applier = renamingApplier();

            given(mockOutputPortFindById.findById(TEST_ID)).willReturn(Optional.of(loaded));
            given(mockOutputPortSave.save(merged)).willReturn(merged);

            final TestIdentifiable<Integer> result = service.applyPatchById(TEST_ID, patch, applier);

            assertThat(result).isSameAs(merged);
            then(mockOutputPortFindById).should().findById(TEST_ID);
            then(mockOutputPortSave).should().save(merged);
        }

        @Test
        void shouldThrowNotFoundWhenTargetMissing() {

            final Patch patch = new MergeDtoPatch<>(new TestIdentifiable<>(TEST_ID));
            final PatchApplier<TestIdentifiable<Integer>> applier = renamingApplier();
            given(mockOutputPortFindById.findById(TEST_ID)).willReturn(Optional.empty());

            assertThatThrownBy(() -> service.applyPatchById(TEST_ID, patch, applier))
                .isInstanceOf(NotFoundException.class);
        }

        @Test
        void shouldThrowPreconditionFailedWhenPredicateRejectsLoadedTarget() {

            final TestIdentifiable<Integer> loaded = new TestIdentifiable<>(TEST_ID, LOADED_NAME);
            final Patch patch = new MergeDtoPatch<>(new TestIdentifiable<>(TEST_ID, MERGED_NAME));
            final PatchApplier<TestIdentifiable<Integer>> applier = renamingApplier();
            final Predicate<VersionSnapshot> failing = snapshot -> false;

            given(mockOutputPortFindById.findById(TEST_ID)).willReturn(Optional.of(loaded));

            assertThatThrownBy(() -> service.applyPatchById(TEST_ID, patch, applier, failing))
                .isInstanceOf(PreconditionFailedException.class);
            then(mockOutputPortSave).shouldHaveNoInteractions();
        }

        private PatchApplier<TestIdentifiable<Integer>> renamingApplier() {

            return new PatchApplier<>() {

                @Override
                public <P> TestIdentifiable<Integer> applyMergeDto(
                    final TestIdentifiable<Integer> target, final P partial) {

                    return new TestIdentifiable<>(target.id(), ((TestIdentifiable<?>) partial).name());
                }

                @Override
                public TestIdentifiable<Integer> applyMergePatch(
                    final TestIdentifiable<Integer> target, final MergePatch patch) {

                    return new TestIdentifiable<>(target.id(), MERGED_NAME);
                }

                @Override
                public TestIdentifiable<Integer> applyJsonPatch(
                    final TestIdentifiable<Integer> target, final JsonPatch patch) {

                    return new TestIdentifiable<>(target.id(), MERGED_NAME);
                }
            };
        }
    }

    /**
     * Stub implementation of ServicePatchById for testing.
     */
    private static final class StubServicePatchById implements ServicePatchById<Integer, TestIdentifiable<Integer>> {

        /** The output port for find-by-id. */
        private final OutputPortFindById<Integer, TestIdentifiable<Integer>> outputPortFindById;

        /** The output port for save. */
        private final OutputPortSave<TestIdentifiable<Integer>> outputPortSave;

        StubServicePatchById(
            final OutputPortFindById<Integer, TestIdentifiable<Integer>> outputPortFindById,
            final OutputPortSave<TestIdentifiable<Integer>> outputPortSave) {

            this.outputPortFindById = outputPortFindById;
            this.outputPortSave = outputPortSave;
        }

        @Override
        public OutputPortFindById<Integer, TestIdentifiable<Integer>> getOutputPortFindById() {

            return outputPortFindById;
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
