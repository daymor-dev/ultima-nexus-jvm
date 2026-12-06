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

import javax.lang.model.element.Modifier;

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
 * Unit tests for {@link AbstractIdentityMethodBuilder} shared behavior
 * of identity method generation including equals, hashCode, and compareTo.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdentityMethodBuilderBaseTest {

    /** Expected Override annotation type string. */
    private static final String OVERRIDE_QUALIFIED = "java.lang.Override";

    /** Builder under test. */
    private AbstractIdentityMethodBuilder builder;

    private static ParameterizedTypeName createIdentifiableType() {

        return ParameterizedTypeName.get(ClassName.get(Identifiable.class), WildcardTypeName.subtypeOf(Object.class));
    }

    @BeforeEach
    void setUp() {

        builder = new DefaultIdentityMethodBuilder();
    }

    @Nested
    class BuildEqualsSignatureTests {

        @Test
        void shouldHaveCorrectMethodName() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            assertThat(method.name).isEqualTo("equals");
        }

        @Test
        void shouldBePublicAndFinal() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            assertThat(method.modifiers).contains(Modifier.PUBLIC, Modifier.FINAL);
        }

        @Test
        void shouldHaveOverrideAnnotation() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            assertThat(method.annotations).hasSize(1);
            assertThat(method.annotations.get(0).type.toString()).isEqualTo(OVERRIDE_QUALIFIED);
        }

        @Test
        void shouldReturnBoolean() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            assertThat(method.returnType).isEqualTo(com.squareup.javapoet.TypeName.BOOLEAN);
        }

        @Test
        void shouldAcceptObjectParameter() {

            // Act
            final MethodSpec method = builder.buildEquals();

            // Assert
            assertThat(method.parameters).hasSize(1);
            assertThat(method.parameters.get(0).name).isEqualTo("obj");
            assertThat(method.parameters.get(0).type.toString()).isEqualTo("java.lang.Object");
        }
    }

    @Nested
    class BuildHashCodeSignatureTests {

        @Test
        void shouldHaveCorrectMethodName() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            assertThat(method.name).isEqualTo("hashCode");
        }

        @Test
        void shouldBePublicAndFinal() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            assertThat(method.modifiers).contains(Modifier.PUBLIC, Modifier.FINAL);
        }

        @Test
        void shouldHaveOverrideAnnotation() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            assertThat(method.annotations).hasSize(1);
            assertThat(method.annotations.get(0).type.toString()).isEqualTo(OVERRIDE_QUALIFIED);
        }

        @Test
        void shouldReturnInt() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            assertThat(method.returnType).isEqualTo(com.squareup.javapoet.TypeName.INT);
        }

        @Test
        void shouldHaveNoParameters() {

            // Act
            final MethodSpec method = builder.buildHashCode();

            // Assert
            assertThat(method.parameters).isEmpty();
        }
    }

    @Nested
    class BuildCompareToSignatureTests {

        @Test
        void shouldHaveCorrectMethodName() {

            // Arrange
            final ParameterizedTypeName identifiableType = createIdentifiableType();

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            assertThat(method.name).isEqualTo("compareTo");
        }

        @Test
        void shouldBePublicAndFinal() {

            // Arrange
            final ParameterizedTypeName identifiableType = createIdentifiableType();

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            assertThat(method.modifiers).contains(Modifier.PUBLIC, Modifier.FINAL);
        }

        @Test
        void shouldHaveOverrideAnnotation() {

            // Arrange
            final ParameterizedTypeName identifiableType = createIdentifiableType();

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            assertThat(method.annotations).hasSize(1);
            assertThat(method.annotations.get(0).type.toString()).isEqualTo(OVERRIDE_QUALIFIED);
        }

        @Test
        void shouldReturnInt() {

            // Arrange
            final ParameterizedTypeName identifiableType = createIdentifiableType();

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            assertThat(method.returnType).isEqualTo(com.squareup.javapoet.TypeName.INT);
        }

        @Test
        void shouldAcceptIdentifiableParameter() {

            // Arrange
            final ParameterizedTypeName identifiableType = createIdentifiableType();

            // Act
            final MethodSpec method = builder.buildCompareTo(identifiableType);

            // Assert
            assertThat(method.parameters).hasSize(1);
            assertThat(method.parameters.get(0).name).isEqualTo("object");
            assertThat(method.parameters.get(0).type).isEqualTo(identifiableType);
        }
    }
}
