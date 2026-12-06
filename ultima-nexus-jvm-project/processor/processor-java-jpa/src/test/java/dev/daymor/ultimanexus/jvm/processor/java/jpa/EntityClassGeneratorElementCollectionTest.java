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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} auto-detection
 * of JPA {@code @ElementCollection} on record components typed
 * as {@code Set<T>} / {@code List<T>} of JDK scalars or enums.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorElementCollectionTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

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

    /** The no-inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** Field name used across element-collection tests. */
    private static final String FIELD_TAGS = "tags";

    /** The 'name' column. */
    private static final String COL_NAME = "name";

    /** Expected @ElementCollection annotation marker. */
    private static final String ELEMENT_COLLECTION_ANNOTATION = "@ElementCollection";

    /** Expected @CollectionTable annotation marker. */
    private static final String COLLECTION_TABLE_ANNOTATION = "@CollectionTable";

    /** Expected @OrderColumn annotation marker. */
    private static final String ORDER_COLUMN_ANNOTATION = "@OrderColumn";

    /** The expected @Column(nullable = false) marker. */
    private static final String NULLABLE_FALSE_MARKER = "nullable = false";

    private EntityGeneratorConfig createConfig(
        final List<PropertyDescriptor> properties, final Map<String, ElementCollectionDescriptor> elementCollections) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(properties)
            .detections(new AutoDetections(SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, elementCollections, Map.of(),
                PersistenceConfig.EMPTY, CachedConfig.disabled()))
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }

    private PropertyDescriptor collectionField(final String name, final TypeName collectionType) {

        return new PropertyDescriptor(name, collectionType, List.<AnnotationSpec>of(), false, false, false, null);
    }

    private String nameAttr(final String value) {

        return "name = \"" + value + "\"";
    }

    private TypeName parameterized(final Class<?> container, final Class<?> element) {

        return ParameterizedTypeName.get(container, element);
    }

    @Test
    void shouldEmitElementCollectionForSetOfStrings() {

        // Arrange
        final TypeName setOfString = parameterized(Set.class, String.class);
        final ElementCollectionDescriptor descriptor = new ElementCollectionDescriptor(
            ElementCollectionDescriptor.CollectionKind.SET, TypeName.get(String.class), false);
        final List<PropertyDescriptor> props = List.of(collectionField(FIELD_TAGS, setOfString));

        // Act
        final String code
            = new EntityClassGenerator(createConfig(props, Map.of(FIELD_TAGS, descriptor))).generate().toString();

        // Assert
        assertThat(code).contains(ELEMENT_COLLECTION_ANNOTATION);
        assertThat(code).contains(COLLECTION_TABLE_ANNOTATION);
        assertThat(code).contains(nameAttr(TABLE_NAME + "_tags"));
        assertThat(code).contains(nameAttr(TABLE_NAME + "_id"));
        assertThat(code).contains(nameAttr("tag"));
        assertThat(code).contains(NULLABLE_FALSE_MARKER);
        assertThat(code).doesNotContain(ORDER_COLUMN_ANNOTATION);
    }

    @Test
    void shouldEmitOrderColumnForListOfStrings() {

        // Arrange
        final TypeName listOfString = parameterized(List.class, String.class);
        final ElementCollectionDescriptor descriptor = new ElementCollectionDescriptor(
            ElementCollectionDescriptor.CollectionKind.LIST, TypeName.get(String.class), false);
        final List<PropertyDescriptor> props = List.of(collectionField(FIELD_TAGS, listOfString));

        // Act
        final String code
            = new EntityClassGenerator(createConfig(props, Map.of(FIELD_TAGS, descriptor))).generate().toString();

        // Assert
        assertThat(code).contains(ELEMENT_COLLECTION_ANNOTATION);
        assertThat(code).contains(ORDER_COLUMN_ANNOTATION);
        assertThat(code).contains(nameAttr("tags_order"));
    }

    @Test
    void shouldEmitEnumeratedStringForEnumElementType() {

        // Arrange
        final TypeName setOfEnum = parameterized(Set.class, CollectionEnum.class);
        final ElementCollectionDescriptor descriptor = new ElementCollectionDescriptor(
            ElementCollectionDescriptor.CollectionKind.SET, TypeName.get(CollectionEnum.class), true);
        final String fieldName = "states";
        final List<PropertyDescriptor> props = List.of(collectionField(fieldName, setOfEnum));

        // Act
        final String code
            = new EntityClassGenerator(createConfig(props, Map.of(fieldName, descriptor))).generate().toString();

        // Assert
        assertThat(code).contains(ELEMENT_COLLECTION_ANNOTATION);
        assertThat(code).contains("@Enumerated(EnumType.STRING)");
    }

    @Test
    void shouldNotEmitElementCollectionWhenDescriptorAbsent() {

        // Arrange — plain scalar field, no descriptor entry
        final List<PropertyDescriptor> props = List.of(new PropertyDescriptor(COL_NAME, TypeName.get(String.class),
            List.<AnnotationSpec>of(), false, false, false, null));

        // Act
        final String code = new EntityClassGenerator(createConfig(props, Map.of())).generate().toString();

        // Assert
        assertThat(code).doesNotContain(ELEMENT_COLLECTION_ANNOTATION);
    }

    /** Sample enum used for element-collection enum tests. */
    private enum CollectionEnum {

        /** Marker value. */
        ACTIVE,

        /** Marker value. */
        INACTIVE
    }
}
