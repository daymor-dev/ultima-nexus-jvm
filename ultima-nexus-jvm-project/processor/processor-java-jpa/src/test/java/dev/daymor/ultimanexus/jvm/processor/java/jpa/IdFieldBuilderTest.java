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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link IdFieldBuilder} generation of JPA ID field
 * specifications with appropriate annotations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdFieldBuilderTest {

    /** The JPA persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The Long type used as ID. */
    private static final TypeName LONG_TYPE = TypeName.get(Long.class);

    /** The Integer type used as ID. */
    private static final TypeName INTEGER_TYPE = TypeName.get(Integer.class);

    /** The String type used as a non-standard ID. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The simple name of the @GeneratedValue annotation. */
    private static final String GENERATED_VALUE_NAME = "GeneratedValue";

    /** The simple name of the @Column annotation. */
    private static final String COLUMN_NAME = "Column";

    /** The simple name of the @Nullable annotation. */
    private static final String NULLABLE_NAME = "Nullable";

    /** The IDENTITY generation strategy literal. */
    private static final String GENERATION_TYPE_IDENTITY = "GenerationType.IDENTITY";

    /** The JPA @GeneratedValue class name. */
    private static final ClassName JPA_GENERATED_VALUE = ClassName.get(JAKARTA_PERSISTENCE, GENERATED_VALUE_NAME);

    /** The JPA @Column class name. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, COLUMN_NAME);

    /** The Nullable class name. */
    private static final ClassName NULLABLE = ClassName.get("org.jspecify.annotations", NULLABLE_NAME);

    /** The SEQUENCE strategy name. */
    private static final String STRATEGY_SEQUENCE = "SEQUENCE";

    /** Test sequence name. */
    private static final String COMPANY_SEQ = "company_seq";

    /** The full @GeneratedValue annotation string. */
    private static final String GENERATED_VALUE_ANNOTATION = "@jakarta.persistence.GeneratedValue";

    @Nested
    class DefaultAnnotationTests {

        @Test
        void shouldAlwaysAddIdAnnotation() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            assertThat(field.name).isEqualTo("id");
            assertThat(field.annotations.toString()).contains("@jakarta.persistence.Id");
        }

        @Test
        void shouldAddGeneratedValueWhenNotSupplied() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATED_VALUE_ANNOTATION);
        }

        @Test
        void shouldAddColumnNullableFalseWhenNotSupplied() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains("@jakarta.persistence.Column(nullable = false)");
        }

        @Test
        void shouldAddNullableAnnotationWhenNotSupplied() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains("@org.jspecify.annotations.Nullable");
        }

        @Test
        void shouldCreatePrivateField() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            assertThat(field.modifiers).containsExactly(Modifier.PRIVATE);
        }
    }

    @Nested
    class UserAnnotationPreservationTests {

        @Test
        void shouldNotAddGeneratedValueWhenAlreadySupplied() {

            // Arrange
            final AnnotationSpec userGenValue = AnnotationSpec.builder(JPA_GENERATED_VALUE).build();

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(userGenValue));

            // Assert
            final long count
                = field.annotations.stream().filter(a -> a.toString().contains(GENERATED_VALUE_NAME)).count();
            assertThat(count).isEqualTo(1);
        }

        @Test
        void shouldNotAddColumnWhenAlreadySupplied() {

            // Arrange
            final AnnotationSpec userColumn
                = AnnotationSpec.builder(JPA_COLUMN).addMember("name", "$S", "entity_id").build();

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(userColumn));

            // Assert
            final long count = field.annotations.stream().filter(a -> a.toString().contains(COLUMN_NAME)).count();
            assertThat(count).isEqualTo(1);
        }

        @Test
        void shouldNotAddNullableWhenAlreadySupplied() {

            // Arrange
            final AnnotationSpec userNullable = AnnotationSpec.builder(NULLABLE).build();

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(userNullable));

            // Assert
            final long count = field.annotations.stream().filter(a -> a.toString().contains(NULLABLE_NAME)).count();
            assertThat(count).isEqualTo(1);
        }

        @Test
        void shouldPreserveAllUserAnnotations() {

            // Arrange
            final AnnotationSpec userGenValue = AnnotationSpec.builder(JPA_GENERATED_VALUE).build();
            final AnnotationSpec userColumn = AnnotationSpec.builder(JPA_COLUMN).build();
            final AnnotationSpec userNullable = AnnotationSpec.builder(NULLABLE).build();

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(userGenValue, userColumn, userNullable));

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).contains(GENERATED_VALUE_NAME);
            assertThat(annotations).contains(COLUMN_NAME);
            assertThat(annotations).contains(NULLABLE_NAME);
        }
    }

    @Nested
    class GenerationTypeInferenceTests {

        @Test
        void shouldEmitPlainGeneratedValueWhenUuidStrategyIsInferred() {

            // Arrange & Act — plain-JPA emission only; the Hibernate
            // SPI extension appends @UuidGenerator in a separate
            // test in the hibernate module.
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert — UUID inference emits no-arg @GeneratedValue
            // ready for the Hibernate extension to decorate.
            final String annotations = field.annotations.toString();
            assertThat(annotations).contains(GENERATED_VALUE_ANNOTATION);
            assertThat(annotations).doesNotContain("org.hibernate");
        }

        @Test
        void shouldInferIdentityStrategyWhenTypeIsLong() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(LONG_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }

        @Test
        void shouldInferIdentityStrategyWhenTypeIsPrimitiveLong() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(TypeName.LONG, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }

        @Test
        void shouldInferIdentityStrategyWhenTypeIsInteger() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(INTEGER_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }

        @Test
        void shouldInferIdentityStrategyWhenTypeIsPrimitiveInt() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(TypeName.INT, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }

        @Test
        void shouldInferIdentityStrategyWhenTypeIsUnknown() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(STRING_TYPE, List.of());

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }
    }

    @Nested
    class ExplicitStrategyTests {

        @Test
        void shouldEmitUuidV4WhenStrategyIsUuidV4() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig("UUIDv4", "", 50, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            assertThat(field.annotations.toString()).contains("GenerationType.UUID");
        }

        @Test
        void shouldEmitSequenceAnnotationsWhenStrategyIsSequence() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig(STRATEGY_SEQUENCE, COMPANY_SEQ, 50, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(LONG_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).contains("GenerationType.SEQUENCE");
            assertThat(annotations).contains("@jakarta.persistence.SequenceGenerator");
            assertThat(annotations).contains(COMPANY_SEQ);
        }

        @Test
        void shouldNameSequenceAfterGeneratorWhenSequenceIsNotDeclared() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig(STRATEGY_SEQUENCE, "", 50, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(LONG_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            assertThat(field.annotations.toString()).contains("generator = \"id_seq_gen\"")
                .contains("sequenceName = \"id_seq_gen\"");
        }

        @Test
        void shouldEmitSequenceWithCustomAllocationSize() {

            // Arrange
            final int allocationSize = 100;
            final IdStrategyConfig config
                = new IdStrategyConfig(STRATEGY_SEQUENCE, "my_seq", allocationSize, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(LONG_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).contains("allocationSize = 100");
        }

        @Test
        void shouldOverrideColumnNameWhenSpecified() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig("AUTO", "", 50, "company_id", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).contains("name = \"company_id\"");
        }

        @Test
        void shouldNotAddColumnNameWhenEmpty() {

            // Arrange & Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of());

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).doesNotContain("name = ");
        }

        @Test
        void shouldEmitIdentityWhenExplicitlyRequested() {

            // Arrange
            final IdStrategyConfig config = new IdStrategyConfig("IDENTITY", "", 50, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(UUID_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            assertThat(field.annotations.toString()).contains(GENERATION_TYPE_IDENTITY);
        }

        @Test
        void shouldSkipGeneratedValueWhenStrategyIsTsid() {

            // Arrange — TSID is a vendor (Hypersistence) strategy;
            // JPA emits nothing and the Hibernate SPI extension
            // contributes @Tsid in a separate hibernate-module test.
            final IdStrategyConfig config = new IdStrategyConfig("TSID", "", 50, "", false);

            // Act
            final FieldSpec field = IdFieldBuilder.build(LONG_TYPE, List.of(), Modifier.PRIVATE, config);

            // Assert
            final String annotations = field.annotations.toString();
            assertThat(annotations).doesNotContain(GENERATED_VALUE_ANNOTATION);
            assertThat(annotations).doesNotContain("hibernate");
            assertThat(annotations).doesNotContain("hypersistence");
        }
    }
}
