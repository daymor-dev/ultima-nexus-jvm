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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link InputAdapterPatchById}.
 *
 * <p>
 * Verifies that the adapter correctly applies the input-id and
 * output-shape adaptation chains around its delegation to
 * {@link InputPortApplyPatchById#applyPatchById}, and propagates
 * {@link NotFoundException} from the port unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterPatchByIdTest {

    /** Raw inbound id used as the source of the id-adapter chain. */
    private static final String STRING_ID = "5";

    /** Adapted id reaching the port. */
    private static final int ADAPTED_ID = 5;

    /** Partial-DTO name carried by a {@link MergeDtoPatch}. */
    private static final String DTO_NAME = "From-DTO";

    /** Output prefix used by the response-shape adapter. */
    private static final String OUTPUT_PREFIX = "merged:";

    /** Sentinel returned by the stub port for the {@link MergePatch} branch. */
    private static final String MERGE_PATCH_RESULT = "merge-patch";

    /** Sentinel returned by the stub port for the {@link JsonPatch} branch. */
    private static final String JSON_PATCH_RESULT = "json-patch";

    /**
     * No-op applier passed to the adapter — every test exercises the
     * port's choice of patch shape, not the applier itself, so the
     * applier identity is opaque here.
     */
    private static final PatchApplier<TestIdentifiable<Integer>> NOOP_APPLIER = new PatchApplier<>() {

        @Override
        public <P> TestIdentifiable<Integer> applyMergeDto(final TestIdentifiable<Integer> target, final P partial) {

            return target;
        }

        @Override
        public
            TestIdentifiable<Integer> applyMergePatch(final TestIdentifiable<Integer> target, final MergePatch patch) {

            return target;
        }

        @Override
        public TestIdentifiable<Integer> applyJsonPatch(final TestIdentifiable<Integer> target, final JsonPatch patch) {

            return target;
        }
    };

    private static InputPortApplyPatchById<Integer, TestIdentifiable<Integer>> stubPort() {

        return (id, patch, applier, precondition) -> switch (patch) {

            case MergeDtoPatch<?> dto -> new TestIdentifiable<>(id, ((TestIdentifiable<?>) dto.partial()).name());
            case MergePatch ignored -> new TestIdentifiable<>(id, MERGE_PATCH_RESULT);
            case JsonPatch ignored -> new TestIdentifiable<>(id, JSON_PATCH_RESULT);
        };
    }

    private static InputPortApplyPatchById<Integer, TestIdentifiable<Integer>> notFoundPort() {

        return (id, patch, applier, precondition) -> {

            throw new NotFoundException(TestIdentifiable.class, id);
        };
    }

    private static InputAdapterPatchById<String, Integer, TestIdentifiable<Integer>, String> createAdapter(
        final InputPortApplyPatchById<Integer, TestIdentifiable<Integer>> port) {

        return new InputAdapterPatchById<>() {

            @Override
            public InputPortApplyPatchById<Integer, TestIdentifiable<Integer>> getInputPortApplyPatchById() {

                return port;
            }

            @Override
            public PatchApplier<TestIdentifiable<Integer>> getPatchApplier() {

                return NOOP_APPLIER;
            }

            @Override
            public Adaptable<String, Integer, String> patchByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<TestIdentifiable<Integer>, String, String> patchByIdOutputAdapters() {

                return Adaptable.from(e -> OUTPUT_PREFIX + e.name());
            }
        };
    }

    @Nested
    class PatchByIdTests {

        @Test
        void shouldDelegateMergeDtoPatchAndAdaptOutput() {

            // Arrange
            final InputAdapterPatchById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(stubPort());
            final Patch patch = new MergeDtoPatch<>(new TestIdentifiable<>(ADAPTED_ID, DTO_NAME));

            // Act
            final String result = adapter.patchById(STRING_ID, patch);

            // Assert
            assertThat(result).isEqualTo(OUTPUT_PREFIX + DTO_NAME);
        }

        @Test
        void shouldDelegateMergePatchAndAdaptOutput() {

            // Arrange
            final InputAdapterPatchById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(stubPort());
            final Patch patch = new MergePatch(Map.of());

            // Act
            final String result = adapter.patchById(STRING_ID, patch);

            // Assert
            assertThat(result).isEqualTo(OUTPUT_PREFIX + MERGE_PATCH_RESULT);
        }

        @Test
        void shouldDelegateJsonPatchAndAdaptOutput() {

            // Arrange
            final InputAdapterPatchById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(stubPort());
            final Patch patch = new JsonPatch(List.of());

            // Act
            final String result = adapter.patchById(STRING_ID, patch);

            // Assert
            assertThat(result).isEqualTo(OUTPUT_PREFIX + JSON_PATCH_RESULT);
        }
    }

    @Nested
    class TargetMissingTests {

        @Test
        void shouldPropagateNotFoundExceptionFromPort() {

            // Arrange
            final InputAdapterPatchById<String, Integer, TestIdentifiable<Integer>, String> adapter
                = createAdapter(notFoundPort());
            final Patch patch = new MergeDtoPatch<>(new TestIdentifiable<>(ADAPTED_ID, DTO_NAME));

            // Act / Assert
            assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> adapter.patchModelById(ADAPTED_ID, patch, model -> true));
        }
    }
}
