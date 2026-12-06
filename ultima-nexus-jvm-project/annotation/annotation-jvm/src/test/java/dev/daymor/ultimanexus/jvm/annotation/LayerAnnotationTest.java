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

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Tier 1 layer annotations
 * ({@link GenerateController}, {@link GenerateRepository},
 * {@link GenerateService}, {@link GenerateInputAdapter},
 * {@link GenerateOutputPort}) verifying shared structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LayerAnnotationTest {

    /** Number of attributes on controller annotation (value, path, entity, operations, packageName). */
    private static final int CONTROLLER_ATTRIBUTE_COUNT = 4;

    /** Number of attributes on repository/service/inputAdapter/outputPort (entity, operations, packageName). */
    private static final int LAYER_ATTRIBUTE_COUNT = 3;

    /** Attribute name for entity. */
    private static final String ENTITY_ATTR = "entity";

    /** Attribute name for packageName. */
    private static final String PACKAGE_NAME_ATTR = "packageName";

    private static <A extends Annotation> void assertDefaultOperations(final Class<A> annotationType)
        throws NoSuchMethodException {

        final Object defaultValue = annotationType.getDeclaredMethod("operations").getDefaultValue();
        assertThat((CrudOperation[]) defaultValue).containsExactly(CrudOperation.SAVE, CrudOperation.FIND_BY_ID,
            CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID,
            CrudOperation.DELETE_BY_ID);
    }

    /**
     * Tests for {@link GenerateController}.
     */
    @Nested
    class GenerateControllerTests {

        /** The annotation type under test. */
        private static final Class<GenerateController> ANNOTATION_TYPE = GenerateController.class;

        @Test
        void shouldHaveClassRetention() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(ANNOTATION_TYPE.getDeclaredMethods()).hasSize(CONTROLLER_ATTRIBUTE_COUNT);
        }

        @Test
        void shouldDefaultValueToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod("value").getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultEntityToVoidClass() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(ENTITY_ATTR).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultOperationsToAllSix() throws NoSuchMethodException {

            assertDefaultOperations(ANNOTATION_TYPE);
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(PACKAGE_NAME_ATTR).getDefaultValue()).isEqualTo("");
        }
    }

    /**
     * Tests for {@link GenerateRepository}.
     */
    @Nested
    class GenerateRepositoryTests {

        /** The annotation type under test. */
        private static final Class<GenerateRepository> ANNOTATION_TYPE = GenerateRepository.class;

        @Test
        void shouldHaveClassRetention() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(ANNOTATION_TYPE.getDeclaredMethods()).hasSize(LAYER_ATTRIBUTE_COUNT);
        }

        @Test
        void shouldDefaultEntityToVoidClass() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(ENTITY_ATTR).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultOperationsToAllSix() throws NoSuchMethodException {

            assertDefaultOperations(ANNOTATION_TYPE);
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(PACKAGE_NAME_ATTR).getDefaultValue()).isEqualTo("");
        }
    }

    /**
     * Tests for {@link GenerateService}.
     */
    @Nested
    class GenerateServiceTests {

        /** The annotation type under test. */
        private static final Class<GenerateService> ANNOTATION_TYPE = GenerateService.class;

        @Test
        void shouldHaveClassRetention() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(ANNOTATION_TYPE.getDeclaredMethods()).hasSize(LAYER_ATTRIBUTE_COUNT);
        }

        @Test
        void shouldDefaultEntityToVoidClass() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(ENTITY_ATTR).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultOperationsToAllSix() throws NoSuchMethodException {

            assertDefaultOperations(ANNOTATION_TYPE);
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(PACKAGE_NAME_ATTR).getDefaultValue()).isEqualTo("");
        }
    }

    /**
     * Tests for {@link GenerateInputAdapter}.
     */
    @Nested
    class GenerateInputAdapterTests {

        /** The annotation type under test. */
        private static final Class<GenerateInputAdapter> ANNOTATION_TYPE = GenerateInputAdapter.class;

        @Test
        void shouldHaveClassRetention() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(ANNOTATION_TYPE.getDeclaredMethods()).hasSize(LAYER_ATTRIBUTE_COUNT);
        }

        @Test
        void shouldDefaultEntityToVoidClass() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(ENTITY_ATTR).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultOperationsToAllSix() throws NoSuchMethodException {

            assertDefaultOperations(ANNOTATION_TYPE);
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(PACKAGE_NAME_ATTR).getDefaultValue()).isEqualTo("");
        }
    }

    /**
     * Tests for {@link GenerateOutputPort}.
     */
    @Nested
    class GenerateOutputPortTests {

        /** The annotation type under test. */
        private static final Class<GenerateOutputPort> ANNOTATION_TYPE = GenerateOutputPort.class;

        @Test
        void shouldHaveClassRetention() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            assertThat(ANNOTATION_TYPE.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(ANNOTATION_TYPE.getDeclaredMethods()).hasSize(LAYER_ATTRIBUTE_COUNT);
        }

        @Test
        void shouldDefaultEntityToVoidClass() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(ENTITY_ATTR).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultOperationsToAllSix() throws NoSuchMethodException {

            assertDefaultOperations(ANNOTATION_TYPE);
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(ANNOTATION_TYPE.getDeclaredMethod(PACKAGE_NAME_ATTR).getDefaultValue()).isEqualTo("");
        }
    }
}
