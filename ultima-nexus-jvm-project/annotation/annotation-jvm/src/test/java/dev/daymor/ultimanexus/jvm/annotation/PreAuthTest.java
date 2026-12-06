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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PreAuth} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PreAuthTest {

    /** Attribute name constant. */
    private static final String ATTR_FIND_BY_ID = "findById";

    /** Attribute name constant. */
    private static final String ATTR_FIND_ALL = "findAll";

    /** Attribute name constant. */
    private static final String ATTR_SAVE = "save";

    /** Attribute name constant. */
    private static final String ATTR_UPDATE_BY_ID = "updateById";

    /** Attribute name constant. */
    private static final String ATTR_PATCH_BY_ID = "patchById";

    /** Attribute name constant. */
    private static final String ATTR_DELETE_BY_ID = "deleteById";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = PreAuth.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldHaveEmptyTargetForNestedAnnotationUseOnly() {

            final Target target = PreAuth.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).isEmpty();
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultFindByIdToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_FIND_BY_ID).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultFindAllToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_FIND_ALL).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultSaveToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_SAVE).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultUpdateByIdToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_UPDATE_BY_ID).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultPatchByIdToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_PATCH_BY_ID).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultDeleteByIdToEmpty() throws NoSuchMethodException {

            assertThat(PreAuth.class.getDeclaredMethod(ATTR_DELETE_BY_ID).getDefaultValue()).isEqualTo("");
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(PreAuth.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_FIND_BY_ID, ATTR_FIND_ALL, ATTR_SAVE, ATTR_UPDATE_BY_ID,
                    ATTR_PATCH_BY_ID, ATTR_DELETE_BY_ID);
        }
    }
}
