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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link JsonPatch} verifying defensive copying,
 * factory shapes, and {@link Patch} sealed-contract overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonPatchTest {

    /** A reusable test operation. */
    private static final JsonPatchOperation REPLACE_NAME = JsonPatchOperation.replace("/name", "Acme");

    /** A second reusable test operation. */
    private static final JsonPatchOperation REMOVE_DESC = JsonPatchOperation.remove("/description");

    @Nested
    class CanonicalConstructorTests {

        @Test
        void shouldRejectNullOperations() {

            assertThatNullPointerException().isThrownBy(() -> new JsonPatch(null)).withMessage("operations");
        }

        @Test
        void shouldDefensivelyCopySoCallerMutationDoesNotLeak() {

            final List<JsonPatchOperation> source = new ArrayList<>(List.of(REPLACE_NAME));
            final JsonPatch patch = JsonPatch.of(source);

            source.add(REMOVE_DESC);

            assertThat(patch.operations()).containsExactly(REPLACE_NAME);
        }

        @Test
        void shouldReturnUnmodifiableList() {

            final JsonPatch patch = JsonPatch.of(REPLACE_NAME);

            assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> patch.operations().add(REMOVE_DESC));
        }
    }

    @Nested
    class FactoryTests {

        @Test
        void shouldExposeSharedEmptyInstance() {

            assertThat(JsonPatch.empty()).isSameAs(JsonPatch.empty());
            assertThat(JsonPatch.empty().operations()).isEmpty();
        }

        @Test
        void shouldBuildFromVarargs() {

            final JsonPatch patch = JsonPatch.of(REPLACE_NAME, REMOVE_DESC);

            assertThat(patch.operations()).containsExactly(REPLACE_NAME, REMOVE_DESC);
        }

        @Test
        void shouldBuildFromList() {

            final JsonPatch patch = JsonPatch.of(List.of(REPLACE_NAME, REMOVE_DESC));

            assertThat(patch.operations()).containsExactly(REPLACE_NAME, REMOVE_DESC);
        }

        @Test
        void shouldPreserveOperationOrder() {

            final JsonPatch patch = JsonPatch.of(REMOVE_DESC, REPLACE_NAME);

            assertThat(patch.operations()).containsExactly(REMOVE_DESC, REPLACE_NAME);
        }
    }

    @Nested
    class PatchContractTests {

        @Test
        void shouldExposeJsonPatchStrategy() {

            assertThat(JsonPatch.empty().strategy()).isEqualTo(PatchStrategy.JSON_PATCH);
        }

        @Test
        void shouldReportEmptyWhenNoOperations() {

            assertThat(JsonPatch.empty().isEmpty()).isTrue();
        }

        @Test
        void shouldReportNonEmptyWhenAtLeastOneOperation() {

            assertThat(JsonPatch.of(REPLACE_NAME).isEmpty()).isFalse();
        }
    }
}
