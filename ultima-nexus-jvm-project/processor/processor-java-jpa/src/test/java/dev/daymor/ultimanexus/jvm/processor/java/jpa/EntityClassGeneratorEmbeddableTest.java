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
 * Unit tests for {@link EntityClassGenerator} embeddable
 * property support — emission of {@code @Embedded} on fields
 * whose property type is marked embeddable.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorEmbeddableTest {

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

    /** The table name. */
    private static final String TABLE_NAME = "company";

    /** The JPA persistence package. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The expected @Embedded annotation string. */
    private static final String EMBEDDED_ANNOTATION = "@Embedded";

    /** The property field name for embeddable tests. */
    private static final String ADDRESS_FIELD = "address";

    /** A type representing an embeddable value object. */
    private static final TypeName ADDRESS_TYPE = ClassName.get(PACKAGE_NAME, "Address");

    /** The expected address field declaration. */
    private static final String ADDRESS_FIELD_DECL = "private Address address;";

    /** The NONE inheritance strategy constant. */
    private static final String NONE = "NONE";

    /** The default discriminator column name. */
    private static final String DTYPE = "dtype";

    private EntityGeneratorConfig createConfig(final List<PropertyDescriptor> properties) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(NONE, DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    @Test
    void shouldAddEmbeddedAnnotationWhenPropertyIsEmbeddable() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(ADDRESS_FIELD, ADDRESS_TYPE, List.of(), false, true, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        assertThat(result.toString()).contains(EMBEDDED_ANNOTATION);
    }

    @Test
    void shouldNotAddEmbeddedWhenPropertyIsNotEmbeddable() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(ADDRESS_FIELD, STRING_TYPE, List.of(), false, false, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert
        assertThat(result.toString()).doesNotContain(EMBEDDED_ANNOTATION);
    }

    @Test
    void shouldNotAddColumnNullableFalseWhenPropertyIsEmbeddable() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(ADDRESS_FIELD, ADDRESS_TYPE, List.of(), false, true, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert — embeddable field gets @Embedded, not @Column
        final String code = result.toString();
        assertThat(code).contains(EMBEDDED_ANNOTATION);
        final int addressIdx = code.indexOf(ADDRESS_FIELD_DECL);
        assertThat(addressIdx).isPositive();
        final String beforeAddress = code.substring(0, addressIdx);
        final int lastFieldEnd = beforeAddress.lastIndexOf(';');
        final String addressBlock = code.substring(lastFieldEnd + 1, addressIdx);
        assertThat(addressBlock).contains(EMBEDDED_ANNOTATION);
        assertThat(addressBlock).doesNotContain("@Column");
    }

    @Test
    void shouldNotAddDuplicateEmbeddedWhenUserAlreadyProvided() {

        // Arrange
        final AnnotationSpec userEmbedded
            = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, "Embedded")).build();
        final List<PropertyDescriptor> properties = List
            .of(new PropertyDescriptor(ADDRESS_FIELD, ADDRESS_TYPE, List.of(userEmbedded), false, true, false, null));
        final EntityClassGenerator generator = new EntityClassGenerator(createConfig(properties));

        // Act
        final JavaFile result = generator.generate();

        // Assert — field has exactly one @Embedded (not duplicated)
        final String code = result.toString();
        final int fieldIdx = code.indexOf(ADDRESS_FIELD_DECL);
        assertThat(fieldIdx).isPositive();
        final String before = code.substring(0, fieldIdx);
        final int prevEnd = before.lastIndexOf(';');
        final String fieldBlock = code.substring(prevEnd + 1, fieldIdx);
        final long count = fieldBlock.lines().filter(line -> line.contains(EMBEDDED_ANNOTATION)).count();
        assertThat(count).isEqualTo(1);
    }
}
