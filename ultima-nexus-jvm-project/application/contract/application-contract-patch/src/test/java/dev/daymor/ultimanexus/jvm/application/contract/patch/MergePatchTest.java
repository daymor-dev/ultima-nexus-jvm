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

import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link MergePatch} verifying null tolerance,
 * insertion-order preservation, defensive copying, and
 * {@link Patch} sealed-contract overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MergePatchTest {

    /** Field name used across the merge-patch tests. */
    private static final String NAME_FIELD = "name";

    /** Field name used for deletion / mutation tests. */
    private static final String DESCRIPTION_FIELD = "description";

    /** Sample value paired with {@link #NAME_FIELD}. */
    private static final String NAME_VALUE = "Acme";

    /** Three field names used by the order-preservation test. */
    private static final String[] ORDERED_FIELDS = {
        "z-last", "a-first", "m-middle"
    };

    /** Magic-number-free triplet of small values paired with {@link #ORDERED_FIELDS}. */
    private static final int[] ORDERED_VALUES = {
        1, 2, ORDERED_FIELDS.length
    };

    @Nested
    class CanonicalConstructorTests {

        @Test
        void shouldRejectNullFields() {

            assertThatNullPointerException().isThrownBy(() -> new MergePatch(null)).withMessage("fields");
        }

        @Test
        void shouldAcceptNullValuesInsideFields() {

            final Map<String, @Nullable Object> tree = new LinkedHashMap<>();
            tree.put(DESCRIPTION_FIELD, null);
            tree.put(NAME_FIELD, NAME_VALUE);

            final MergePatch patch = new MergePatch(tree);

            assertThat(patch.fields()).containsEntry(DESCRIPTION_FIELD, null).containsEntry(NAME_FIELD, NAME_VALUE);
        }

        @Test
        void shouldPreserveInsertionOrderAcrossDefensiveCopy() {

            final Map<String, @Nullable Object> tree = new LinkedHashMap<>();

            for (int index = 0; index < ORDERED_FIELDS.length; index++) {

                tree.put(ORDERED_FIELDS[index], ORDERED_VALUES[index]);
            }

            final MergePatch patch = MergePatch.of(tree);

            assertThat(patch.fields().keySet()).containsExactly(ORDERED_FIELDS);
        }

        @Test
        void shouldDefensivelyCopySoCallerMutationDoesNotLeak() {

            final Map<String, @Nullable Object> tree = new LinkedHashMap<>();
            tree.put(NAME_FIELD, NAME_VALUE);
            final MergePatch patch = MergePatch.of(tree);

            tree.put(DESCRIPTION_FIELD, "added after construction");

            assertThat(patch.fields()).containsOnlyKeys(NAME_FIELD);
        }

        @Test
        void shouldReturnUnmodifiableView() {

            final MergePatch patch = MergePatch.of(new LinkedHashMap<>(Map.of(NAME_FIELD, NAME_VALUE)));

            assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> patch.fields().put(DESCRIPTION_FIELD, "no"));
        }
    }

    @Nested
    class FactoryTests {

        @Test
        void shouldExposeSharedEmptyInstance() {

            assertThat(MergePatch.empty()).isSameAs(MergePatch.empty());
            assertThat(MergePatch.empty().fields()).isEmpty();
        }
    }

    @Nested
    class PatchContractTests {

        @Test
        void shouldExposeMergePatchStrategy() {

            assertThat(MergePatch.empty().strategy()).isEqualTo(PatchStrategy.MERGE_PATCH);
        }

        @Test
        void shouldReportEmptyWhenNoFields() {

            assertThat(MergePatch.empty().isEmpty()).isTrue();
        }

        @Test
        void shouldReportNonEmptyWhenAtLeastOneField() {

            assertThat(MergePatch.of(new LinkedHashMap<>(Map.of(NAME_FIELD, NAME_VALUE))).isEmpty()).isFalse();
        }
    }
}
