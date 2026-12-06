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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link MappingPatchApplier} verifying that each
 * apply path round-trips through the entity↔domain converters while
 * delegating the merge to the domain-bound applier, that the
 * rebuilt entity carries the original row's identity, and that
 * {@link MappingPatchApplier#asScalarAssignments(Patch)} is
 * forwarded straight through.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappingPatchApplierTest {

    /** Identity carried by the original entity row. */
    private static final int ROW_ID = 7;

    /** Value carried by the original entity row. */
    private static final String ROW_VALUE = "before";

    /** Value the domain applier returns from every merge. */
    private static final String MERGED_VALUE = "after";

    private static PatchApplier<Box> newBridge(final RecordingDomainApplier delegate) {

        return MappingPatchApplier.bridge(delegate, Box::value, (merged, row) -> new Box(row.id(), merged));
    }

    @Nested
    class ApplyTests {

        @Test
        void shouldBridgeMergeDtoThroughDomainApplierAndCarryIdentity() {

            final RecordingDomainApplier delegate = new RecordingDomainApplier();
            final PatchApplier<Box> bridge = newBridge(delegate);

            final Box result = bridge.applyMergeDto(new Box(ROW_ID, ROW_VALUE), "partial");

            assertThat(delegate.lastDomainTarget).isEqualTo(ROW_VALUE);
            assertThat(result).isEqualTo(new Box(ROW_ID, MERGED_VALUE));
        }

        @Test
        void shouldBridgeMergePatchThroughDomainApplierAndCarryIdentity() {

            final RecordingDomainApplier delegate = new RecordingDomainApplier();
            final PatchApplier<Box> bridge = newBridge(delegate);

            final Box result = bridge.applyMergePatch(new Box(ROW_ID, ROW_VALUE), MergePatch.of(Map.of()));

            assertThat(delegate.lastDomainTarget).isEqualTo(ROW_VALUE);
            assertThat(result).isEqualTo(new Box(ROW_ID, MERGED_VALUE));
        }

        @Test
        void shouldBridgeJsonPatchThroughDomainApplierAndCarryIdentity() {

            final RecordingDomainApplier delegate = new RecordingDomainApplier();
            final PatchApplier<Box> bridge = newBridge(delegate);

            final Box result = bridge.applyJsonPatch(new Box(ROW_ID, ROW_VALUE), JsonPatch.of());

            assertThat(delegate.lastDomainTarget).isEqualTo(ROW_VALUE);
            assertThat(result).isEqualTo(new Box(ROW_ID, MERGED_VALUE));
        }

        @Test
        void shouldForwardScalarAssignmentsStraightToDelegate() {

            final RecordingDomainApplier delegate = new RecordingDomainApplier();
            final PatchApplier<Box> bridge = newBridge(delegate);

            final Optional<List<ScalarAssignment>> assignments = bridge.asScalarAssignments(MergeDtoPatch.of("p"));

            assertThat(assignments).containsSame(delegate.scalarAssignments);
        }
    }

    @Nested
    class NullValidationTests {

        @Test
        void shouldRejectNullDelegate() {

            assertThatNullPointerException()
                .isThrownBy(() -> MappingPatchApplier.bridge(null, Box::value, (merged, row) -> row))
                .withMessage("delegate");
        }

        @Test
        void shouldRejectNullToDomain() {

            assertThatNullPointerException()
                .isThrownBy(
                    () -> MappingPatchApplier.bridge(new RecordingDomainApplier(), null, (merged, row) -> (Box) row))
                .withMessage("toDomain");
        }

        @Test
        void shouldRejectNullRebuild() {

            assertThatNullPointerException()
                .isThrownBy(() -> MappingPatchApplier.bridge(new RecordingDomainApplier(), Box::value, null))
                .withMessage("rebuild");
        }
    }

    /**
     * Minimal entity stand-in carrying an identity and a value.
     *
     * @param id    the entity identity.
     * @param value the mutable scalar value.
     */
    private record Box(int id, String value) {}

    /**
     * Domain-bound applier that records the domain target it
     * received and returns a fixed merged value, plus a fixed
     * scalar-assignment result, so tests can assert the bridge's
     * delegation without a mocking framework.
     */
    private static final class RecordingDomainApplier implements PatchApplier<String> {

        /** Fixed scalar-assignment result returned by every call. */
        private final List<ScalarAssignment> scalarAssignments
            = List.of(ScalarAssignment.scalar("value", MERGED_VALUE));

        /** Domain target seen on the last apply call. */
        private String lastDomainTarget;

        @Override
        public <P> String applyMergeDto(final String target, final P partial) {

            lastDomainTarget = target;
            return MERGED_VALUE;
        }

        @Override
        public String applyMergePatch(final String target, final MergePatch patch) {

            lastDomainTarget = target;
            return MERGED_VALUE;
        }

        @Override
        public String applyJsonPatch(final String target, final JsonPatch patch) {

            lastDomainTarget = target;
            return MERGED_VALUE;
        }

        @Override
        public Optional<List<ScalarAssignment>> asScalarAssignments(final Patch patch) {

            return Optional.of(scalarAssignments);
        }
    }
}
