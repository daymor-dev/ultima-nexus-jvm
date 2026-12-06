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
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EmbeddableClassGenerator} verifying the
 * generated {@code @Embeddable} class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmbeddableClassGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Processor name for @Generated. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Default class name for tests. */
    private static final String CLASS_NAME = "AddressEmbeddable";

    /** Default field name for tests. */
    private static final String STREET_FIELD = "street";

    /** Embeddable annotation string. */
    private static final String EMBEDDABLE_ANNOTATION = "@Embeddable";

    /** Generated annotation string. */
    private static final String GENERATED_ANNOTATION = "@Generated";

    /** A field whose derived column name is reserved in PostgreSQL. */
    private static final String PRECISION_FIELD = "precision";

    /** Column annotation string. */
    private static final String COLUMN_ANNOTATION = "@Column";

    /** A physical column name the user declares explicitly. */
    private static final String DECLARED_COLUMN = "precision_value";

    private static String generate(
        final String className, final List<PropertyDescriptor> properties,
        final List<AnnotationSpec> classAnnotations) {

        return new EmbeddableClassGenerator(PACKAGE_NAME, className, properties, PROCESSOR_NAME, classAnnotations,
            Map.of(), null).generate().toString();
    }

    @Test
    void shouldGenerateEmbeddableAnnotation() {

        // Arrange
        final List<PropertyDescriptor> properties = List.of();

        // Act
        final String code = generate(CLASS_NAME, properties, List.of());

        // Assert
        assertThat(code).contains(EMBEDDABLE_ANNOTATION);
        assertThat(code).contains(GENERATED_ANNOTATION);
    }

    @Test
    void shouldGenerateFieldsWithGetters() {

        // Arrange
        final PropertyDescriptor street
            = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class), List.of(), false, false, false, null);
        final PropertyDescriptor city
            = new PropertyDescriptor("city", TypeName.get(String.class), List.of(), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(street, city), List.of());

        // Assert
        assertThat(code).contains("private String street;");
        assertThat(code).contains("private String city;");
        assertThat(code).contains("public String getStreet()");
        assertThat(code).contains("public String getCity()");
    }

    @Test
    void shouldGeneratePublicAllArgsConstructor() {

        // Arrange
        final PropertyDescriptor street
            = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class), List.of(), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(street), List.of());

        // Assert — the type is immutable and exposes no setter, so a mapper in another package can
        // only populate it through the constructor. Package-private left those mappers unable to
        // write the grouped fields at all.
        assertThat(code).contains("public AddressEmbeddable(String street)");
    }

    @Test
    void shouldGenerateNoArgConstructor() {

        // Arrange
        final PropertyDescriptor street
            = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class), List.of(), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(street), List.of());

        // Assert
        assertThat(code).contains("AddressEmbeddable() {");
    }

    @Test
    void shouldApplyClassAnnotations() {

        // Arrange
        final AnnotationSpec extra = AnnotationSpec.builder(ClassName.get(PACKAGE_NAME, "CustomAnnotation")).build();

        // Act
        final String code = generate(CLASS_NAME, List.of(), List.of(extra));

        // Assert
        assertThat(code).contains("@CustomAnnotation");
        assertThat(code).contains(EMBEDDABLE_ANNOTATION);
    }

    @Test
    void shouldPropagateFieldAnnotations() {

        // Arrange
        final AnnotationSpec nullable
            = AnnotationSpec.builder(ClassName.get("org.jspecify.annotations", "Nullable")).build();
        final PropertyDescriptor street = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class),
            List.of(nullable), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(street), List.of());

        // Assert — annotation on both field and getter
        assertThat(code).contains("@Nullable");
    }

    @Test
    void shouldQuoteColumnNamedAfterReservedWord() {

        // Arrange — `precision` is reserved in PostgreSQL, and the generated migration quotes it.
        // An unquoted mapping addresses a different column than the one the migration created.
        final PropertyDescriptor precision
            = new PropertyDescriptor(PRECISION_FIELD, TypeName.INT, List.of(), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(precision), List.of());

        // Assert
        // Asserted on the quoted name rather than the whole annotation: JavaPoet wraps a
        // single-member annotation across lines, and pinning that layout would fail on a
        // formatting change that does not alter the mapping.
        assertThat(code).contains(COLUMN_ANNOTATION).contains("name = \"`precision`\"");
    }

    @Test
    void shouldLeaveAnOrdinaryColumnUnannotated() {

        // Arrange
        final PropertyDescriptor street
            = new PropertyDescriptor(STREET_FIELD, TypeName.get(String.class), List.of(), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(street), List.of());

        // Assert
        assertThat(code).doesNotContain(COLUMN_ANNOTATION);
    }

    @Test
    void shouldNotOverrideColumnTheUserDeclared() {

        // Arrange — a declared mapping is the user's decision about the physical name; adding a
        // second @Column would not compile.
        final AnnotationSpec declared = AnnotationSpec.builder(ClassName.get("jakarta.persistence", "Column"))
            .addMember("name", "$S", DECLARED_COLUMN)
            .build();
        final PropertyDescriptor precision
            = new PropertyDescriptor(PRECISION_FIELD, TypeName.INT, List.of(declared), false, false, false, null);

        // Act
        final String code = generate(CLASS_NAME, List.of(precision), List.of());

        // Assert
        assertThat(code).contains(DECLARED_COLUMN);
        assertThat(code).doesNotContain("`precision`");
    }

    @Test
    void shouldNotGenerateAllArgsConstructorWhenNoProperties() {

        // Act
        final String code = generate("EmptyEmbeddable", List.of(), List.of());

        // Assert — only no-arg constructor
        final long constructorCount = code.lines().filter(l -> l.contains("EmptyEmbeddable()")).count();
        assertThat(constructorCount).isEqualTo(1);
    }
}
