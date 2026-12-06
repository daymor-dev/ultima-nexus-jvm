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
import java.lang.reflect.Method;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GenerateStack} verifying annotation metadata,
 * attribute defaults, and operation defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateStackTest {

    /** Attribute name constant. */
    private static final String ATTR_PATH = "path";

    /** Attribute name constant. */
    private static final String ATTR_OPERATIONS = "operations";

    /** Attribute name constant. */
    private static final String ATTR_ENTITY = "entity";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            // Source retention would erase this trigger from the class file of any bundling
            // annotation carrying it, leaving a jar-shipped bundle with no trigger to find.
            final Retention retention = GenerateStack.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypesAndAnnotations() {

            // A bundling annotation carries this trigger, so it must be applicable to one.
            final Target target = GenerateStack.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.TYPE, ElementType.ANNOTATION_TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultPathToEmpty() throws NoSuchMethodException {

            assertThat(GenerateStack.class.getDeclaredMethod(ATTR_PATH).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultOperationsToAllOperations() throws NoSuchMethodException {

            final Object defaultValue = GenerateStack.class.getDeclaredMethod(ATTR_OPERATIONS).getDefaultValue();
            assertThat((CrudOperation[]) defaultValue).containsExactly(CrudOperation.SAVE, CrudOperation.FIND_BY_ID,
                CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID, CrudOperation.UPDATE_BY_ID,
                CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID);
        }

        @Test
        void shouldDefaultEntityToEntityConfig() throws NoSuchMethodException {

            final Method method = GenerateStack.class.getDeclaredMethod(ATTR_ENTITY);
            assertThat(method.getReturnType()).isEqualTo(EntityConfig.class);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExpectedAttributes() {

            assertThat(GenerateStack.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_PATH, ATTR_OPERATIONS, ATTR_ENTITY);
        }
    }
}
