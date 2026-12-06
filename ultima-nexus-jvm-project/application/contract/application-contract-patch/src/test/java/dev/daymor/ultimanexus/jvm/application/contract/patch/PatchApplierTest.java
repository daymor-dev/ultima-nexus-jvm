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
import java.util.Optional;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PatchApplier}'s default
 * {@link PatchApplier#asScalarAssignments(Patch)} behaviour and
 * that an override is honoured.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchApplierTest {

    @Test
    void shouldReturnEmptyOptionalFromTheDefaultImplementation() {

        final PatchApplier<String> applier = new MinimalApplier();

        assertThat(applier.asScalarAssignments(MergeDtoPatch.of("partial"))).isEmpty();
        assertThat(applier.asScalarAssignments(MergePatch.empty())).isEmpty();
        assertThat(applier.asScalarAssignments(JsonPatch.empty())).isEmpty();
    }

    @Test
    void shouldUseAnOverriddenImplementationWhenProvided() {

        final ScalarAssignment assignment = ScalarAssignment.scalar("status", "ARCHIVED");
        final PatchApplier<String> applier = new OverridingApplier(List.of(assignment));

        assertThat(applier.asScalarAssignments(MergePatch.empty())).contains(List.of(assignment));
    }

    /** A bare applier that does not override {@code asScalarAssignments}. */
    private static final class MinimalApplier implements PatchApplier<String> {

        @Override
        public <P> String applyMergeDto(final String target, final P partial) {

            return target;
        }

        @Override
        public String applyMergePatch(final String target, final MergePatch patch) {

            return target;
        }

        @Override
        public String applyJsonPatch(final String target, final JsonPatch patch) {

            return target;
        }
    }

    /** An applier that overrides {@code asScalarAssignments} with a fixed result. */
    private static final class OverridingApplier implements PatchApplier<String> {

        /** The fixed assignment list returned by every call. */
        private final List<ScalarAssignment> assignments;

        /**
         * Creates an applier returning the given fixed list.
         *
         * @param assignments the fixed assignment list to return.
         */
        private OverridingApplier(final List<ScalarAssignment> assignments) {

            this.assignments = assignments;
        }

        @Override
        public <P> String applyMergeDto(final String target, final P partial) {

            return target;
        }

        @Override
        public String applyMergePatch(final String target, final MergePatch patch) {

            return target;
        }

        @Override
        public String applyJsonPatch(final String target, final JsonPatch patch) {

            return target;
        }

        @Override
        public Optional<List<ScalarAssignment>> asScalarAssignments(final Patch patch) {

            return Optional.of(assignments);
        }
    }
}
