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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Patch} verifying annotation metadata and
 * attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchTest {

    /** Attribute name constant. */
    private static final String ATTR_VALUE = "value";

    /** Attribute name constant. */
    private static final String ATTR_ALLOWED = "allowed";

    /** Attribute name constant. */
    private static final String ATTR_MERGE_NULL_SEMANTIC = "mergeNullSemantic";

    /** Attribute name constant. */
    private static final String ATTR_POINTER_CHECK = "pointerCheck";

    /** Attribute name constant. */
    private static final String ATTR_ROOT_POINTER = "rootPointer";

    /** Attribute name constant. */
    private static final String ATTR_MAX_OPERATIONS = "maxOperationsPerRequest";

    /** Attribute name constant. */
    private static final String ATTR_MAX_ARRAY_GROWTH = "maxArrayGrowthPerRequest";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = Patch.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = Patch.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultValueToMergeDto() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_VALUE).getDefaultValue()).isEqualTo(PatchStrategy.MERGE_DTO);
        }

        @Test
        void shouldDefaultAllowedToAllThreeStrategies() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_ALLOWED).getDefaultValue()).isEqualTo(new PatchStrategy[] {
                PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH
            });
        }

        @Test
        void shouldDefaultMergeNullSemanticToDelete() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_MERGE_NULL_SEMANTIC).getDefaultValue())
                .isEqualTo(MergeNullSemantic.DELETE);
        }

        @Test
        void shouldDefaultPointerCheckToStrict() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_POINTER_CHECK).getDefaultValue())
                .isEqualTo(PointerCheck.STRICT);
        }

        @Test
        void shouldDefaultRootPointerReplaceToMerge() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_ROOT_POINTER).getDefaultValue())
                .isEqualTo(RootPointerPolicy.MERGE);
        }

        @Test
        void shouldDefaultMaxOperationsPerRequestToInheritSentinel() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_MAX_OPERATIONS).getDefaultValue()).isEqualTo(-1);
        }

        @Test
        void shouldDefaultMaxArrayGrowthPerRequestToInheritSentinel() throws NoSuchMethodException {

            assertThat(Patch.class.getDeclaredMethod(ATTR_MAX_ARRAY_GROWTH).getDefaultValue()).isEqualTo(-1);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(Patch.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_VALUE, ATTR_ALLOWED, ATTR_MERGE_NULL_SEMANTIC, ATTR_POINTER_CHECK,
                    ATTR_ROOT_POINTER, ATTR_MAX_OPERATIONS, ATTR_MAX_ARRAY_GROWTH);
        }
    }
}
