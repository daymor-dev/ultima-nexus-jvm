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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link Patch} sealed interface verifying
 * exhaustive pattern-match dispatch across the three permitted
 * variants.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchTest {

    @Nested
    class SealedHierarchyTests {

        @Test
        void shouldPermitExactlyThreeVariants() {

            assertThat(Patch.class.getPermittedSubclasses()).containsExactlyInAnyOrder(MergeDtoPatch.class,
                MergePatch.class, JsonPatch.class);
        }

        @Test
        void shouldDispatchExhaustivelyAcrossAllVariants() {

            assertThat(strategyOf(MergeDtoPatch.of("Acme"))).isEqualTo(PatchStrategy.MERGE_DTO);
            assertThat(strategyOf(MergePatch.empty())).isEqualTo(PatchStrategy.MERGE_PATCH);
            assertThat(strategyOf(JsonPatch.empty())).isEqualTo(PatchStrategy.JSON_PATCH);
        }

        private static PatchStrategy strategyOf(final Patch patch) {

            return switch (patch) {

                case MergeDtoPatch<?> dto -> dto.strategy();
                case MergePatch merge -> merge.strategy();
                case JsonPatch json -> json.strategy();
            };
        }
    }
}
