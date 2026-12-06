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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MergeNullSemantic} verifying enum
 * constants and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MergeNullSemanticTest {

    @Nested
    class EnumConstantTests {

        @Test
        void shouldContainAllExpectedSemanticsInOrder() {

            assertThat(MergeNullSemantic.values()).containsExactly(MergeNullSemantic.DELETE, MergeNullSemantic.IGNORE,
                MergeNullSemantic.REJECT);
        }

        @Test
        void shouldResolveFromNameWhenIgnore() {

            assertThat(MergeNullSemantic.valueOf("IGNORE")).isEqualTo(MergeNullSemantic.IGNORE);
        }

        @Test
        void shouldResolveFromNameWhenDelete() {

            assertThat(MergeNullSemantic.valueOf("DELETE")).isEqualTo(MergeNullSemantic.DELETE);
        }

        @Test
        void shouldResolveFromNameWhenReject() {

            assertThat(MergeNullSemantic.valueOf("REJECT")).isEqualTo(MergeNullSemantic.REJECT);
        }
    }
}
