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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HibernateIdentityMethodBuilder} generation of
 * Hibernate-proxy-aware equals, hashCode, and compareTo methods.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateIdentityMethodBuilderTest {

    /** The HibernateProxy fully-qualified name in generated code. */
    private static final String HIBERNATE_PROXY_FQN = "org.hibernate.proxy.HibernateProxy";

    /** The lazy initializer call chain in generated code. */
    private static final String LAZY_INITIALIZER_CHAIN = "getHibernateLazyInitializer().getPersistentClass()";

    /** The instanceof pattern for proxy detection. */
    private static final String INSTANCEOF_PROXY = "instanceof final " + HIBERNATE_PROXY_FQN + " hibernateProxy";

    /** The effective class variable for "this". */
    private static final String THIS_EFFECTIVE_CLASS = "thisEffectiveClass";

    /** The effective class variable for the other object. */
    private static final String OTHER_EFFECTIVE_CLASS = "oEffectiveClass";

    /** The proxy assignment fragment in generated code. */
    private static final String ASSIGN_PROXY = " = hibernateProxy.";

    /** The "if (this " prefix in generated code. */
    private static final String IF_THIS = "if (this ";

    /** The "this.getClass()" assignment in generated code. */
    private static final String ASSIGN_THIS_CLASS = " = this.getClass()";

    /** The "obj.getClass()" assignment in generated code. */
    private static final String ASSIGN_OBJ_CLASS = " = obj.getClass()";

    /** The "if (" prefix in generated code. */
    private static final String IF_OPEN = "if (";

    /** The " != " operator in generated code. */
    private static final String NOT_EQUAL = " != ";

    /** The effective class type declaration in generated code. */
    private static final String CLASS_DECLARATION = "final java.lang.Class<?> ";

    /** Identifiable parameterized type for compareTo. */
    private static final ParameterizedTypeName IDENTIFIABLE_UUID = ParameterizedTypeName
        .get(ClassName.get("dev.daymor.ultimanexus.jvm.domain.identifiable", "Identifiable"), TypeName.get(UUID.class));

    /** The builder under test. */
    private final HibernateIdentityMethodBuilder builder = new HibernateIdentityMethodBuilder();

    @Nested
    class BuildEqualsTests {

        @Test
        void shouldReturnFalseWhenObjIsNull() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains("if (obj == null)");
            assertThat(code).contains("return false");
        }

        @Test
        void shouldResolveEffectiveClassForThis() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains(IF_THIS + INSTANCEOF_PROXY);
            assertThat(code).contains(THIS_EFFECTIVE_CLASS + ASSIGN_PROXY + LAZY_INITIALIZER_CHAIN);
            assertThat(code).contains(THIS_EFFECTIVE_CLASS + ASSIGN_THIS_CLASS);
        }

        @Test
        void shouldResolveEffectiveClassForObj() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains("if (obj " + INSTANCEOF_PROXY);
            assertThat(code).contains(OTHER_EFFECTIVE_CLASS + ASSIGN_PROXY + LAZY_INITIALIZER_CHAIN);
            assertThat(code).contains(OTHER_EFFECTIVE_CLASS + ASSIGN_OBJ_CLASS);
        }

        @Test
        void shouldCompareEffectiveClassesForMismatch() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains(IF_OPEN + THIS_EFFECTIVE_CLASS + NOT_EQUAL + OTHER_EFFECTIVE_CLASS + ")");
        }

        @Test
        void shouldFallBackToIdComparison() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains("return this == obj");
            assertThat(code).contains("getId() != null");
            assertThat(code).contains("getId().equals(");
            assertThat(code).contains("Identifiable<?>");
        }

        @Test
        void shouldHaveCorrectMethodSignature() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            assertThat(equals.name).isEqualTo("equals");
            assertThat(equals.returnType).isEqualTo(TypeName.BOOLEAN);
            assertThat(equals.annotations).hasSize(1);
            assertThat(equals.annotations.get(0).type).isEqualTo(ClassName.get(Override.class));
        }
    }

    @Nested
    class BuildHashCodeTests {

        @Test
        void shouldTrackIdNullState() {

            // Arrange & Act
            final MethodSpec hashCode = builder.buildHashCode();

            // Assert
            final String code = hashCode.toString();
            assertThat(code).contains("int notNull = 0");
            assertThat(code).contains("if (getId() != null)");
            assertThat(code).contains("notNull = 1");
        }

        @Test
        void shouldUsePersistentClassHashWhenProxy() {

            // Arrange & Act
            final MethodSpec hashCode = builder.buildHashCode();

            // Assert
            final String code = hashCode.toString();
            assertThat(code).contains(IF_THIS + INSTANCEOF_PROXY);
            assertThat(code).contains("Objects.hash(getId()");
            assertThat(code).contains("getHibernateLazyInitializer()");
            assertThat(code).contains(".getPersistentClass()");
            assertThat(code).contains(".hashCode()");
        }

        @Test
        void shouldUseGetClassHashWhenNotProxy() {

            // Arrange & Act
            final MethodSpec hashCode = builder.buildHashCode();

            // Assert
            final String code = hashCode.toString();
            assertThat(code).contains("Objects.hash(getId()," + " getClass().hashCode(), notNull)");
        }

        @Test
        void shouldHaveCorrectMethodSignature() {

            // Arrange & Act
            final MethodSpec hashCode = builder.buildHashCode();

            // Assert
            assertThat(hashCode.name).isEqualTo("hashCode");
            assertThat(hashCode.returnType).isEqualTo(TypeName.INT);
            assertThat(hashCode.annotations).hasSize(1);
            assertThat(hashCode.annotations.get(0).type).isEqualTo(ClassName.get(Override.class));
        }
    }

    @Nested
    class BuildCompareToTests {

        @Test
        void shouldRequireNonNullObject() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains("Objects.requireNonNull(object");
            assertThat(code).contains("mustn't be null");
        }

        @Test
        void shouldResolveEffectiveClassForThis() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains(IF_THIS + INSTANCEOF_PROXY);
            assertThat(code).contains(THIS_EFFECTIVE_CLASS + ASSIGN_PROXY + LAZY_INITIALIZER_CHAIN);
        }

        @Test
        void shouldResolveEffectiveClassForObject() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains("if (object " + INSTANCEOF_PROXY);
            assertThat(code).contains(OTHER_EFFECTIVE_CLASS + ASSIGN_PROXY + LAZY_INITIALIZER_CHAIN);
        }

        @Test
        void shouldThrowClassCastExceptionWhenTypesMismatch() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains(IF_OPEN + THIS_EFFECTIVE_CLASS + NOT_EQUAL + OTHER_EFFECTIVE_CLASS + ")");
            assertThat(code).contains("throw new java.lang.ClassCastException");
            assertThat(code).contains("must be of the same type");
        }

        @Test
        void shouldRequireNonNullObjectId() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains("Objects.requireNonNull(object.getId()");
            assertThat(code).contains("must have an ID");
        }

        @Test
        void shouldReturnNegativeOneWhenThisIdIsNull() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains("if (getId() == null)");
            assertThat(code).contains("return -1");
        }

        @Test
        void shouldCompareIdsWhenBothPresent() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            final String code = compareTo.toString();
            assertThat(code).contains("return getId().compareTo(object.getId())");
        }

        @Test
        void shouldHaveCorrectMethodSignature() {

            // Arrange & Act
            final MethodSpec compareTo = builder.buildCompareTo(IDENTIFIABLE_UUID);

            // Assert
            assertThat(compareTo.name).isEqualTo("compareTo");
            assertThat(compareTo.returnType).isEqualTo(TypeName.INT);
            assertThat(compareTo.annotations).hasSize(1);
            assertThat(compareTo.annotations.get(0).type).isEqualTo(ClassName.get(Override.class));
        }
    }

    @Nested
    class EffectiveClassBlockTests {

        @Test
        void shouldDeclareEffectiveClassVariable() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains(CLASS_DECLARATION + THIS_EFFECTIVE_CLASS);
            assertThat(code).contains(CLASS_DECLARATION + OTHER_EFFECTIVE_CLASS);
        }

        @Test
        void shouldUseInstanceofPatternMatching() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains(INSTANCEOF_PROXY);
        }

        @Test
        void shouldFallBackToGetClassWhenNotProxy() {

            // Arrange & Act
            final MethodSpec equals = builder.buildEquals();

            // Assert
            final String code = equals.toString();
            assertThat(code).contains("} else {");
            assertThat(code).contains(THIS_EFFECTIVE_CLASS + ASSIGN_THIS_CLASS);
            assertThat(code).contains(OTHER_EFFECTIVE_CLASS + ASSIGN_OBJ_CLASS);
        }
    }
}
