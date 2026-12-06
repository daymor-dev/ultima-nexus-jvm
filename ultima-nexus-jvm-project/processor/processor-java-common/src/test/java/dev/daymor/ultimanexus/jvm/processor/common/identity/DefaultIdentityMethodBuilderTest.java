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

package dev.daymor.ultimanexus.jvm.processor.common.identity;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DefaultIdentityMethodBuilder} generation of
 * equals, hashCode, and compareTo methods for identifiable entities.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultIdentityMethodBuilderTest {

    /** Builder under test. */
    private DefaultIdentityMethodBuilder builder;

    @BeforeEach
    void setUp() {

        builder = new DefaultIdentityMethodBuilder();
    }

    @Nested
    class BuildEqualsTests {

        @Test
        void shouldGenerateEqualsWithNullCheck() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            final String code = method.toString();
            assertThat(code).contains("if (obj == null)");
            assertThat(code).contains("return false");
        }

        @Test
        void shouldGenerateEqualsWithClassComparison() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            final String code = method.toString();
            assertThat(code).contains("this.getClass() != obj.getClass()");
        }

        @Test
        void shouldGenerateEqualsWithIdComparison() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            final String code = method.toString();
            assertThat(code).contains("getId()");
            assertThat(code).contains("this == obj");
        }
    }

    @Nested
    class BuildHashCodeTests {

        @Test
        void shouldGenerateHashCodeWithIdNullCheck() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            final String code = method.toString();
            assertThat(code).contains("if (getId() != null)");
        }

        @Test
        void shouldGenerateHashCodeUsingObjectsHash() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            final String code = method.toString();
            assertThat(code).contains("Objects.hash(");
            assertThat(code).contains("getClass().hashCode()");
        }
    }

    @Nested
    class BuildCompareToTests {

        @Test
        void shouldGenerateCompareToWithNullCheck() {

            // Arrange
            final ParameterizedTypeName identifiableType = ParameterizedTypeName.get(ClassName.get(Identifiable.class),
                WildcardTypeName.subtypeOf(Object.class));

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            final String code = method.toString();
            assertThat(code).contains("Objects.requireNonNull(object");
        }

        @Test
        void shouldGenerateCompareToWithClassCastCheck() {

            // Arrange
            final ParameterizedTypeName identifiableType = ParameterizedTypeName.get(ClassName.get(Identifiable.class),
                WildcardTypeName.subtypeOf(Object.class));

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            final String code = method.toString();
            assertThat(code).contains("object.getClass() != this.getClass()");
            assertThat(code).contains("ClassCastException");
        }

        @Test
        void shouldGenerateCompareToWithIdComparison() {

            // Arrange
            final ParameterizedTypeName identifiableType = ParameterizedTypeName.get(ClassName.get(Identifiable.class),
                WildcardTypeName.subtypeOf(Object.class));

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            final String code = method.toString();
            assertThat(code).contains("getId().compareTo(object.getId())");
        }

        @Test
        void shouldReturnNegativeOneWhenIdIsNull() {

            // Arrange
            final ParameterizedTypeName identifiableType = ParameterizedTypeName.get(ClassName.get(Identifiable.class),
                WildcardTypeName.subtypeOf(Object.class));

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            final String code = method.toString();
            assertThat(code).contains("if (getId() == null)");
            assertThat(code).contains("return -1");
        }
    }
}
