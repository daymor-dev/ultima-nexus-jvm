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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link PatchProperties} canonical constructor
 * validation and the {@link PatchProperties#defaults()} factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchPropertiesTest {

    /** A non-default cap used to verify constructor wiring. */
    private static final int CUSTOM_CAP = 25;

    @Nested
    class CanonicalConstructorTests {

        @Test
        void shouldRejectZeroOrNegativeOperationCap() {

            assertThatIllegalArgumentException()
                .isThrownBy(() -> new PatchProperties(PatchStrategy.MERGE_DTO, MergeNullSemantic.IGNORE,
                    PointerCheck.STRICT, 0, PatchProperties.DEFAULT_MAX_ARRAY_GROWTH))
                .withMessageContaining("maxOperationsPerRequest must be > 0");
        }

        @Test
        void shouldRejectZeroOrNegativeArrayGrowthCap() {

            assertThatIllegalArgumentException()
                .isThrownBy(() -> new PatchProperties(PatchStrategy.MERGE_DTO, MergeNullSemantic.IGNORE,
                    PointerCheck.STRICT, PatchProperties.DEFAULT_MAX_OPERATIONS, 0))
                .withMessageContaining("maxArrayGrowthPerRequest must be > 0");
        }

        @Test
        void shouldExposeAllFieldsWhenConstructed() {

            final PatchProperties properties = new PatchProperties(PatchStrategy.JSON_PATCH, MergeNullSemantic.DELETE,
                PointerCheck.LENIENT, CUSTOM_CAP, CUSTOM_CAP);

            assertThat(properties.defaultStrategy()).isEqualTo(PatchStrategy.JSON_PATCH);
            assertThat(properties.mergeNullSemantic()).isEqualTo(MergeNullSemantic.DELETE);
            assertThat(properties.pointerCheck()).isEqualTo(PointerCheck.LENIENT);
            assertThat(properties.maxOperationsPerRequest()).isEqualTo(CUSTOM_CAP);
            assertThat(properties.maxArrayGrowthPerRequest()).isEqualTo(CUSTOM_CAP);
        }
    }

    @Nested
    class DefaultsTests {

        @Test
        void shouldReturnFrameworkDefaults() {

            final PatchProperties defaults = PatchProperties.defaults();

            assertThat(defaults.defaultStrategy()).isEqualTo(PatchStrategy.MERGE_DTO);
            assertThat(defaults.mergeNullSemantic()).isEqualTo(MergeNullSemantic.DELETE);
            assertThat(defaults.pointerCheck()).isEqualTo(PointerCheck.STRICT);
            assertThat(defaults.maxOperationsPerRequest()).isEqualTo(PatchProperties.DEFAULT_MAX_OPERATIONS);
            assertThat(defaults.maxArrayGrowthPerRequest()).isEqualTo(PatchProperties.DEFAULT_MAX_ARRAY_GROWTH);
        }
    }
}
