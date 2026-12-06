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
 * Unit tests for {@link RestrictedField} verifying annotation
 * metadata and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldTest {

    /** Attribute name constant. */
    private static final String ATTR_ROLES = "roles";

    /** Attribute name constant. */
    private static final String ATTR_ON_READ = "onRead";

    /** Attribute name constant. */
    private static final String ATTR_ON_WRITE = "onWrite";

    /** Attribute name constant. */
    private static final String ATTR_MASK = "mask";

    /** Attribute name constant. */
    private static final String ATTR_CUSTOM = "custom";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = RestrictedField.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetFieldAndRecordComponent() {

            final Target target = RestrictedField.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.FIELD, ElementType.RECORD_COMPONENT);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldNotDefaultRolesBecauseItIsRequired() throws NoSuchMethodException {

            assertThat(RestrictedField.class.getDeclaredMethod(ATTR_ROLES).getDefaultValue()).isNull();
        }

        @Test
        void shouldDefaultOnReadToTrue() throws NoSuchMethodException {

            assertThat(RestrictedField.class.getDeclaredMethod(ATTR_ON_READ).getDefaultValue()).isEqualTo(true);
        }

        @Test
        void shouldDefaultOnWriteToTrue() throws NoSuchMethodException {

            assertThat(RestrictedField.class.getDeclaredMethod(ATTR_ON_WRITE).getDefaultValue()).isEqualTo(true);
        }

        @Test
        void shouldDefaultMaskToExclude() throws NoSuchMethodException {

            assertThat(RestrictedField.class.getDeclaredMethod(ATTR_MASK).getDefaultValue())
                .isEqualTo(MaskStrategy.EXCLUDE);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(RestrictedField.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_ROLES, ATTR_ON_READ, ATTR_ON_WRITE, ATTR_MASK, ATTR_CUSTOM);
        }
    }
}
