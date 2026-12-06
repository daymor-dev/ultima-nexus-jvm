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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} propagation of
 * Jakarta Validation's {@code @Size(max = N)} into
 * JPA's {@code @Column(length = N)} on the generated field.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorSizePropagationTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The String type used for properties. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The source type name. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Company");

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The default inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The property field name. */
    private static final String PROPERTY_NAME = "name";

    /** The JPA persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The Jakarta Validation constraints package. */
    private static final String JAKARTA_VALIDATION = "jakarta.validation.constraints";

    /** The Size annotation simple name. */
    private static final String SIZE_NAME = "Size";

    /** The expected nullable = false member. */
    private static final String NULLABLE_FALSE = "nullable = false";

    private EntityGeneratorConfig createConfig(final List<PropertyDescriptor> properties) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    @Test
    void shouldAddColumnLengthWhenSizeMaxPresent() {

        // Arrange
        final AnnotationSpec sizeAnnotation
            = AnnotationSpec.builder(ClassName.get(JAKARTA_VALIDATION, SIZE_NAME)).addMember("max", "100").build();
        final List<PropertyDescriptor> properties = List
            .of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(sizeAnnotation), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        assertThat(result.toString()).contains("length = 100");
    }

    @Test
    void shouldCombineNullableAndLengthInSingleColumn() {

        // Arrange
        final AnnotationSpec sizeAnnotation
            = AnnotationSpec.builder(ClassName.get(JAKARTA_VALIDATION, SIZE_NAME)).addMember("max", "50").build();
        final List<PropertyDescriptor> properties = List
            .of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(sizeAnnotation), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert — non-nullable + @Size → single @Column with both
        final String code = result.toString();
        assertThat(code).contains(NULLABLE_FALSE);
        assertThat(code).contains("length = 50");
    }

    @Test
    void shouldNotAddColumnLengthWhenUserColumnAlreadyPresent() {

        // Arrange
        final AnnotationSpec sizeAnnotation
            = AnnotationSpec.builder(ClassName.get(JAKARTA_VALIDATION, SIZE_NAME)).addMember("max", "200").build();
        final AnnotationSpec userColumn = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, "Column"))
            .addMember("nullable", "false")
            .build();
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE,
            List.of(sizeAnnotation, userColumn), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert — user @Column preserved, no extra length added
        final String code = result.toString();
        assertThat(code).contains(NULLABLE_FALSE);
        assertThat(code).doesNotContain("length = 200");
    }
}
