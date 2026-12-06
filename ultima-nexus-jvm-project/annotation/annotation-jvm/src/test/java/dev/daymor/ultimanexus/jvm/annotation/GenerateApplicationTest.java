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
 * Unit tests for {@link GenerateApplication} verifying annotation
 * metadata, attribute defaults, and operation defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateApplicationTest {

    /** Attribute name constant. */
    private static final String ATTR_VALUE = "value";

    /** Attribute name constant. */
    private static final String ATTR_DEFAULT_OPERATIONS = "defaultOperations";

    /** Attribute name constant. */
    private static final String ATTR_APPLICATION_NAME = "applicationName";

    /** Attribute name constant. */
    private static final String ATTR_DEFAULT_PATH = "defaultPath";

    /** Attribute name constant. */
    private static final String ATTR_DEFAULT_TABLE_PREFIX = "defaultTablePrefix";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = GenerateApplication.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = GenerateApplication.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultDefaultOperationsToAllSix() throws NoSuchMethodException {

            final Object defaultValue
                = GenerateApplication.class.getDeclaredMethod(ATTR_DEFAULT_OPERATIONS).getDefaultValue();
            assertThat((CrudOperation[]) defaultValue).containsExactly(CrudOperation.SAVE, CrudOperation.FIND_BY_ID,
                CrudOperation.EXISTS_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID,
                CrudOperation.DELETE_BY_ID);
        }

        @Test
        void shouldDefaultApplicationNameToEmpty() throws NoSuchMethodException {

            assertThat(GenerateApplication.class.getDeclaredMethod(ATTR_APPLICATION_NAME).getDefaultValue())
                .isEqualTo("");
        }

        @Test
        void shouldDefaultDefaultPathToEmpty() throws NoSuchMethodException {

            assertThat(GenerateApplication.class.getDeclaredMethod(ATTR_DEFAULT_PATH).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultDefaultTablePrefixToEmpty() throws NoSuchMethodException {

            assertThat(GenerateApplication.class.getDeclaredMethod(ATTR_DEFAULT_TABLE_PREFIX).getDefaultValue())
                .isEqualTo("");
        }

        @Test
        void shouldDefaultValueToEntityConfig() throws NoSuchMethodException {

            final Method method = GenerateApplication.class.getDeclaredMethod(ATTR_VALUE);
            assertThat(method.getReturnType()).isEqualTo(EntityConfig.class);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExpectedAttributes() {

            assertThat(GenerateApplication.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_VALUE, ATTR_DEFAULT_OPERATIONS, ATTR_APPLICATION_NAME,
                    ATTR_DEFAULT_PATH, ATTR_DEFAULT_TABLE_PREFIX);
        }
    }
}
