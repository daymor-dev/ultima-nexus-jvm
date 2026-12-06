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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PropertyDescriptor} record holding field metadata
 * used during annotation processing code generation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PropertyDescriptorTest {

    /** Type used for property descriptors in all tests. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** Common field name used across tests. */
    private static final String FIELD_NAME = "name";

    @Test
    void shouldStoreFieldNameAndType() {

        // Arrange & Act
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, List.of(), false, false, false, null);

        // Assert
        assertThat(descriptor.fieldName()).isEqualTo(FIELD_NAME);
        assertThat(descriptor.type()).isEqualTo(STRING_TYPE);
    }

    @Test
    void shouldMakeDefensiveCopyOfAnnotations() {

        // Arrange
        final List<AnnotationSpec> mutableAnnotations = new ArrayList<>();
        mutableAnnotations.add(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());

        // Act
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, mutableAnnotations, false, false, false, null);
        mutableAnnotations.clear();

        // Assert
        assertThat(descriptor.annotations()).hasSize(1);
    }

    @Test
    void shouldReturnUnmodifiableAnnotationList() {

        // Arrange
        final PropertyDescriptor descriptor = new PropertyDescriptor(FIELD_NAME, STRING_TYPE,
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null);

        // Act & Assert
        assertThatThrownBy(() -> descriptor.annotations().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldReturnTrueWhenAnnotationsContainNullable() {

        // Arrange
        final AnnotationSpec nullableAnnotation = AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build();
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, List.of(nullableAnnotation), false, false, false, null);

        // Act
        final boolean result = descriptor.isNullable();

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    void shouldReturnFalseWhenAnnotationsDoNotContainNullable() {

        // Arrange
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, List.of(), false, false, false, null);

        // Act
        final boolean result = descriptor.isNullable();

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    void shouldReturnTrueWhenPropertyIsEnum() {

        // Arrange
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, List.of(), true, false, false, null);

        // Act & Assert
        assertThat(descriptor.isEnum()).isTrue();
    }

    @Test
    void shouldReturnFalseWhenPropertyIsNotEnum() {

        // Arrange
        final PropertyDescriptor descriptor
            = new PropertyDescriptor(FIELD_NAME, STRING_TYPE, List.of(), false, false, false, null);

        // Act & Assert
        assertThat(descriptor.isEnum()).isFalse();
    }
}
