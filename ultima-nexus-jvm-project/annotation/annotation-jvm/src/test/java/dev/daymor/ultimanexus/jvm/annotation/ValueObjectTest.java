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
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ValueObject} and {@link ValueObjects}
 * verifying annotation metadata, repeatability, targets, and
 * attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ValueObjectTest {

    /** AssertJ extractor property for method name. */
    private static final String NAME_EXTRACTOR = "name";

    /** Attribute name constant. */
    private static final String ATTR_VALUE = "value";

    /** Attribute name constant. */
    private static final String ATTR_CLASS_NAME = "className";

    /** Attribute name constant. */
    private static final String ATTR_FIELD_ANNOTATIONS = "fieldAnnotations";

    /** Attribute name constant. */
    private static final String ATTR_CLASS_ANNOTATIONS = "classAnnotations";

    /** Attribute name constant. */
    private static final String ATTR_FIELD_NAME = "fieldName";

    @Nested
    class ValueObjectMetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = ValueObject.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeFieldAndRecordComponent() {

            final Target target = ValueObject.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.TYPE, ElementType.FIELD,
                ElementType.RECORD_COMPONENT);
        }

        @Test
        void shouldBeRepeatableWithValueObjects() {

            final Repeatable repeatable = ValueObject.class.getAnnotation(Repeatable.class);
            assertThat(repeatable).isNotNull();
            assertThat(repeatable.value()).isEqualTo(ValueObjects.class);
        }
    }

    @Nested
    class ValueObjectDefaultTests {

        @Test
        void shouldDefaultValueToEmpty() throws NoSuchMethodException {

            assertThat(ValueObject.class.getDeclaredMethod(ATTR_VALUE).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultClassNameToEmpty() throws NoSuchMethodException {

            assertThat(ValueObject.class.getDeclaredMethod(ATTR_CLASS_NAME).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultFieldAnnotationsToEmptyArray() throws NoSuchMethodException {

            final Object defaultValue = ValueObject.class.getDeclaredMethod(ATTR_FIELD_ANNOTATIONS).getDefaultValue();
            assertThat((Class<?>[]) defaultValue).isEmpty();
        }

        @Test
        void shouldDefaultClassAnnotationsToEmptyArray() throws NoSuchMethodException {

            final Object defaultValue = ValueObject.class.getDeclaredMethod(ATTR_CLASS_ANNOTATIONS).getDefaultValue();
            assertThat((Class<?>[]) defaultValue).isEmpty();
        }

        @Test
        void shouldDefaultFieldNameToEmpty() throws NoSuchMethodException {

            assertThat(ValueObject.class.getDeclaredMethod(ATTR_FIELD_NAME).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDeclareExpectedAttributes() {

            assertThat(ValueObject.class.getDeclaredMethods()).extracting(NAME_EXTRACTOR)
                .containsExactlyInAnyOrder(ATTR_VALUE, ATTR_CLASS_NAME, ATTR_FIELD_ANNOTATIONS, ATTR_CLASS_ANNOTATIONS,
                    ATTR_FIELD_NAME);
        }
    }

    @Nested
    class ValueObjectsContainerTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = ValueObjects.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = ValueObjects.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareSingleValueAttribute() {

            assertThat(ValueObjects.class.getDeclaredMethods()).extracting(NAME_EXTRACTOR).containsExactly(ATTR_VALUE);
        }

        @Test
        void shouldReturnValueObjectArray() throws NoSuchMethodException {

            final Method method = ValueObjects.class.getDeclaredMethod(ATTR_VALUE);
            assertThat(method.getReturnType()).isEqualTo(ValueObject[].class);
        }
    }
}
