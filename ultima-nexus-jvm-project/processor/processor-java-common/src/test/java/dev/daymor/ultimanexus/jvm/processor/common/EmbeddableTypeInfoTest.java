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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmbeddableTypeInfo} verifying defensive
 * copying of mutable list parameters.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddableTypeInfoTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Generated class name constant. */
    private static final ClassName GENERATED_NAME = ClassName.get(PACKAGE_NAME, "AddressEmbeddable");

    /** Source type constant. */
    private static final ClassName SOURCE_NAME = ClassName.get(PACKAGE_NAME, "Address");

    /** Embedded field name constant. */
    private static final String FIELD_NAME = "address";

    /** Street field name used in tests. */
    private static final String STREET_FIELD = "street";

    @Nested
    class DefensiveCopyTests {

        @Test
        void shouldDefensivelyCopyPropertiesList() {

            // Arrange
            final List<PropertyDescriptor> mutableProps = new ArrayList<>();
            mutableProps.add(
                new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class), List.of(), false, false, false, null));

            // Act
            final EmbeddableTypeInfo info = new EmbeddableTypeInfo(GENERATED_NAME, SOURCE_NAME, mutableProps, List.of(),
                false, List.of(), FIELD_NAME, GetterNames.OwnerShape.BEAN);
            mutableProps.clear();

            // Assert
            assertThat(info.properties()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopyClassAnnotationsList() {

            // Arrange
            final List<AnnotationSpec> mutableAnnotations = new ArrayList<>();
            mutableAnnotations.add(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());

            // Act
            final EmbeddableTypeInfo info = new EmbeddableTypeInfo(GENERATED_NAME, SOURCE_NAME, List.of(),
                mutableAnnotations, false, List.of(), FIELD_NAME, GetterNames.OwnerShape.BEAN);
            mutableAnnotations.clear();

            // Assert
            assertThat(info.classAnnotations()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopySourceFieldNamesList() {

            // Arrange
            final List<String> mutableNames = new ArrayList<>();
            mutableNames.add(STREET_FIELD);
            mutableNames.add("city");

            // Act
            final EmbeddableTypeInfo info = new EmbeddableTypeInfo(GENERATED_NAME, SOURCE_NAME, List.of(), List.of(),
                true, mutableNames, FIELD_NAME, GetterNames.OwnerShape.BEAN);
            mutableNames.clear();

            // Assert
            assertThat(info.sourceFieldNames()).hasSize(2);
        }
    }
}
