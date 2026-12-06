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

import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link PatchDispatcher} verifying that each
 * {@link Patch} variant routes to the correct
 * {@link PatchApplier} entry point and that null arguments are
 * rejected.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchDispatcherTest {

    /** Sample target model used across tests. */
    private static final String TARGET = "current";

    /** Sample merged-model marker returned by the recording applier. */
    private static final String MERGED = "merged";

    /** Sample partial DTO used across tests. */
    private static final String PARTIAL = "partial";

    /** Method-name marker for the {@link PatchApplier#applyMergeDto(Object, Object)} branch. */
    private static final String APPLY_MERGE_DTO = "applyMergeDto";

    /** Method-name marker for the {@link PatchApplier#applyMergePatch(Object, MergePatch)} branch. */
    private static final String APPLY_MERGE_PATCH = "applyMergePatch";

    /** Method-name marker for the {@link PatchApplier#applyJsonPatch(Object, JsonPatch)} branch. */
    private static final String APPLY_JSON_PATCH = "applyJsonPatch";

    /** Sample MergePatch field name. */
    private static final String FIELD_NAME = "name";

    /** Sample MergePatch field value. */
    private static final String FIELD_VALUE = "value";

    @Nested
    class DispatchTests {

        @Test
        void shouldRouteMergeDtoPatchToApplyMergeDto() {

            final RecordingApplier applier = new RecordingApplier();
            final MergeDtoPatch<String> patch = MergeDtoPatch.of(PARTIAL);

            final String result = PatchDispatcher.dispatch(patch, TARGET, applier);

            assertThat(result).isEqualTo(MERGED);
            assertThat(applier.invokedMethod).isEqualTo(APPLY_MERGE_DTO);
            assertThat(applier.targetSeen).isEqualTo(TARGET);
            assertThat(applier.partialSeen).isEqualTo(PARTIAL);
        }

        @Test
        void shouldRouteMergePatchToApplyMergePatch() {

            final RecordingApplier applier = new RecordingApplier();
            final MergePatch patch = MergePatch.of(Map.of(FIELD_NAME, FIELD_VALUE));

            final String result = PatchDispatcher.dispatch(patch, TARGET, applier);

            assertThat(result).isEqualTo(MERGED);
            assertThat(applier.invokedMethod).isEqualTo(APPLY_MERGE_PATCH);
            assertThat(applier.targetSeen).isEqualTo(TARGET);
            assertThat(applier.mergePatch).isSameAs(patch);
        }

        @Test
        void shouldRouteJsonPatchToApplyJsonPatch() {

            final RecordingApplier applier = new RecordingApplier();
            final JsonPatch patch = JsonPatch.of(JsonPatchOperation.replace("/" + FIELD_NAME, FIELD_VALUE));

            final String result = PatchDispatcher.dispatch(patch, TARGET, applier);

            assertThat(result).isEqualTo(MERGED);
            assertThat(applier.invokedMethod).isEqualTo(APPLY_JSON_PATCH);
            assertThat(applier.targetSeen).isEqualTo(TARGET);
            assertThat(applier.jsonPatch).isSameAs(patch);
        }
    }

    @Nested
    class NullValidationTests {

        @Test
        void shouldRejectNullPatch() {

            assertThatNullPointerException()
                .isThrownBy(() -> PatchDispatcher.dispatch(null, TARGET, new RecordingApplier()))
                .withMessage("patch");
        }

        @Test
        void shouldRejectNullTarget() {

            assertThatNullPointerException()
                .isThrownBy(() -> PatchDispatcher.dispatch(MergeDtoPatch.of("p"), null, new RecordingApplier()))
                .withMessage("target");
        }

        @Test
        void shouldRejectNullApplier() {

            assertThatNullPointerException()
                .isThrownBy(() -> PatchDispatcher.dispatch(MergeDtoPatch.of("p"), TARGET, null))
                .withMessage("applier");
        }
    }

    /**
     * Test-only {@link PatchApplier} that records which method was
     * invoked and with which arguments, so tests can assert routing
     * without bringing in a mocking framework.
     */
    private static final class RecordingApplier implements PatchApplier<String> {

        /** Name of the method last invoked, or {@code null} if none. */
        private String invokedMethod;

        /** Target argument from the last invocation. */
        private String targetSeen;

        /** Partial argument from the {@code applyMergeDto} invocation. */
        private Object partialSeen;

        /** Patch argument from the {@code applyMergePatch} invocation. */
        private MergePatch mergePatch;

        /** Patch argument from the {@code applyJsonPatch} invocation. */
        private JsonPatch jsonPatch;

        @Override
        public <P> String applyMergeDto(final String currentTarget, final P currentPartial) {

            invokedMethod = APPLY_MERGE_DTO;
            targetSeen = currentTarget;
            partialSeen = currentPartial;
            return MERGED;
        }

        @Override
        public String applyMergePatch(final String currentTarget, final MergePatch currentPatch) {

            invokedMethod = APPLY_MERGE_PATCH;
            targetSeen = currentTarget;
            mergePatch = currentPatch;
            return MERGED;
        }

        @Override
        public String applyJsonPatch(final String currentTarget, final JsonPatch currentPatch) {

            invokedMethod = APPLY_JSON_PATCH;
            targetSeen = currentTarget;
            jsonPatch = currentPatch;
            return MERGED;
        }
    }
}
