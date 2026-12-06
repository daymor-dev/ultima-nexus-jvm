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
 * Unit tests for {@link DtoField} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoFieldTest {

    /** Attribute name constant. */
    private static final String ATTR_ONLY = "only";

    /** Attribute name constant. */
    private static final String ATTR_EXCLUDE = "exclude";

    /** Attribute name constant. */
    private static final String ATTR_READ_ONLY = "readOnly";

    /** Attribute name constant. */
    private static final String ATTR_WRITE_ONLY = "writeOnly";

    /** Attribute name constant. */
    private static final String ATTR_RENAME = "rename";

    /** Attribute name constant. */
    private static final String ATTR_IN = "in";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = DtoField.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetRecordComponentAndField() {

            final Target target = DtoField.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.RECORD_COMPONENT, ElementType.FIELD);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultOnlyToAll() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_ONLY).getDefaultValue()).isEqualTo(new DtoTarget[] {
                DtoTarget.ALL
            });
        }

        @Test
        void shouldDefaultExcludeToEmptyArray() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_EXCLUDE).getDefaultValue()).isEqualTo(new DtoTarget[0]);
        }

        @Test
        void shouldDefaultReadOnlyToFalse() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_READ_ONLY).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultWriteOnlyToFalse() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_WRITE_ONLY).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultRenameToEmpty() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_RENAME).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultInToAll() throws NoSuchMethodException {

            assertThat(DtoField.class.getDeclaredMethod(ATTR_IN).getDefaultValue()).isEqualTo(new DtoTarget[] {
                DtoTarget.ALL
            });
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(DtoField.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_ONLY, ATTR_EXCLUDE, ATTR_READ_ONLY, ATTR_WRITE_ONLY, ATTR_RENAME,
                    ATTR_IN);
        }
    }
}
