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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AnnotationSpecs} factory methods that create
 * JavaPoet {@link AnnotationSpec} instances for common annotations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AnnotationSpecsTest {

    /** Simple name of the Nullable annotation. */
    private static final String NULLABLE_NAME = "Nullable";

    /** The Nullable annotation class name used across tests. */
    private static final ClassName NULLABLE = ClassName.get("org.jspecify.annotations", NULLABLE_NAME);

    /** The Override annotation class name used across tests. */
    private static final ClassName OVERRIDE = ClassName.get("java.lang", "Override");

    /** A non-string member value, written unquoted. */
    private static final int NUMERIC_VALUE = 42;

    /** The name of the single-element annotation member. */
    private static final String VALUE = "value";

    /** A secondary-table name used as a string member value. */
    private static final String DETAILS_TABLE = "employee_details";

    @Test
    void shouldReturnTrueWhenSimpleNameMatches() {

        // Arrange
        final AnnotationSpec spec = AnnotationSpec.builder(NULLABLE).build();

        // Act
        final boolean result = AnnotationSpecs.hasSimpleName(spec, NULLABLE);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    void shouldReturnFalseWhenSimpleNameDoesNotMatch() {

        // Arrange
        final AnnotationSpec spec = AnnotationSpec.builder(OVERRIDE).build();

        // Act
        final boolean result = AnnotationSpecs.hasSimpleName(spec, NULLABLE);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    void shouldMatchBySimpleNameEvenWhenPackageDiffers() {

        // Arrange
        final ClassName nullableOtherPackage = ClassName.get("com.other.annotations", NULLABLE_NAME);
        final AnnotationSpec spec = AnnotationSpec.builder(nullableOtherPackage).build();

        // Act
        final boolean result = AnnotationSpecs.hasSimpleName(spec, NULLABLE);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    void shouldReturnTrueWhenAnnotationListContainsMatch() {

        // Arrange
        final AnnotationSpec nullableSpec = AnnotationSpec.builder(NULLABLE).build();
        final AnnotationSpec overrideSpec = AnnotationSpec.builder(OVERRIDE).build();
        final List<AnnotationSpec> annotations = List.of(overrideSpec, nullableSpec);

        // Act
        final boolean result = AnnotationSpecs.containsAnnotation(annotations, NULLABLE);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    void shouldReturnFalseWhenAnnotationListDoesNotContainMatch() {

        // Arrange
        final AnnotationSpec overrideSpec = AnnotationSpec.builder(OVERRIDE).build();
        final List<AnnotationSpec> annotations = List.of(overrideSpec);

        // Act
        final boolean result = AnnotationSpecs.containsAnnotation(annotations, NULLABLE);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    void shouldReturnFalseWhenAnnotationListIsEmpty() {

        // Arrange
        final List<AnnotationSpec> annotations = List.of();

        // Act
        final boolean result = AnnotationSpecs.containsAnnotation(annotations, NULLABLE);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    void shouldReturnUnquotedValueWhenValueMemberIsStringLiteral() {

        // Arrange
        final AnnotationSpec spec = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
            .addMember(VALUE, "$S", DETAILS_TABLE)
            .build();

        // Act
        final String result = AnnotationSpecs.stringValue(spec);

        // Assert
        assertThat(result).isEqualTo(DETAILS_TABLE);
    }

    @Test
    void shouldReturnRawValueWhenValueMemberIsNotStringLiteral() {

        // Arrange
        final AnnotationSpec spec = AnnotationSpec.builder(OVERRIDE).addMember(VALUE, "$L", NUMERIC_VALUE).build();

        // Act
        final String result = AnnotationSpecs.stringValue(spec);

        // Assert
        assertThat(result).isEqualTo("42");
    }

    @Test
    void shouldReturnEmptyStringWhenValueMemberIsAbsent() {

        // Arrange
        final AnnotationSpec spec = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE).build();

        // Act
        final String result = AnnotationSpecs.stringValue(spec);

        // Assert
        assertThat(result).isEmpty();
    }
}
