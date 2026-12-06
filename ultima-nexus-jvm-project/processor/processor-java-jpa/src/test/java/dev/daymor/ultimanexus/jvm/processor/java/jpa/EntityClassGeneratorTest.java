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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityClassGenerator} generation of JPA entity
 * classes from annotated source interfaces, records, and abstract classes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class EntityClassGeneratorTest {

    /** The package used for generated entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID type used as ID. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** The String type used for properties. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The source type name for an interface. */
    private static final ClassName SOURCE_INTERFACE = ClassName.get(PACKAGE_NAME, "Company");

    /** The processor canonical name used in @Generated. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java" + ".JpaGenerateEntityProcessor";

    /** The lombok package name used for exclusion. */
    private static final String LOMBOK_PACKAGE = "lombok";

    /** Excluded annotation packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of(LOMBOK_PACKAGE);

    /** The default inheritance strategy. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The default discriminator column. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** The generated entity class name. */
    private static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** The property field name used across property tests. */
    private static final String PROPERTY_NAME = "name";

    /** The identifier member name. */
    private static final String ID_FIELD_NAME = "id";

    /** The qualified name of the identifier type. */
    private static final String UUID_QUALIFIED_NAME = "java.util.UUID";

    /** The expected "extends Company" pattern. */
    private static final String EXTENDS_COMPANY = "extends Company";

    /** The expected "implements Identifiable&lt;UUID&gt;" pattern. */
    private static final String IMPLEMENTS_IDENTIFIABLE = "implements Identifiable<UUID>";

    /** The table name used for the default config. */
    private static final String TABLE_NAME = "company";

    /** The expected table name annotation value. */
    private static final String TABLE_NAME_COMPANY = "name = \"company\"";

    /** The expected private name field declaration. */
    private static final String PRIVATE_STRING_NAME = "private String name;";

    /** The expected getter declaration for name. */
    private static final String PUBLIC_GET_NAME = "public String getName()";

    /** The expected @Override getter pattern in generated code. */
    private static final String OVERRIDE_GETTER = "@Override\n    " + PUBLIC_GET_NAME;

    /** The JPA persistence package used for annotation builders. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The expected @Column annotation pattern. */
    private static final String COLUMN_ANNOTATION = "@Column(";

    /** The Column simple name. */
    private static final String COLUMN_NAME = "Column";

    /** The expected nullable = false member. */
    private static final String NULLABLE_FALSE = "nullable = false";

    /** The status property name used in enum tests. */
    private static final String STATUS_PROPERTY = "status";

    /** The expected @Enumerated annotation string. */
    private static final String ENUMERATED_ANNOTATION = "@Enumerated";

    /** The expected @Enumerated(EnumType.STRING) annotation. */
    private static final String ENUMERATED_STRING = "@Enumerated(EnumType.STRING)";

    /** The expected @Version annotation string. */
    private static final String VERSION_ANNOTATION = "@Version";

    /** The expected version field declaration. */
    private static final String PRIVATE_LONG_VERSION = "private Long version;";

    private EntityGeneratorConfig createConfig(final SourceKind sourceKind, final List<PropertyDescriptor> properties) {

        return baseBuilder(sourceKind).properties(properties).build();
    }

    private EntityGeneratorConfigBuilder baseBuilder(final SourceKind sourceKind) {

        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_CLASS_NAME, SOURCE_INTERFACE, sourceKind, TABLE_NAME)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(
                new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of(ID_FIELD_NAME, UUID_QUALIFIED_NAME)),
                IdStrategyConfig.DEFAULT, null)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES);
    }

    @Nested
    class SuperTypeTests {

        @Test
        void shouldImplementSourceInterfaceWhenSourceKindIsInterface() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("implements Company");
            assertThat(code).doesNotContain(EXTENDS_COMPANY);
        }

        @Test
        void shouldExtendSourceTypeWhenSourceKindIsAbstractClass() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.ABSTRACT_CLASS, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(EXTENDS_COMPANY);
        }

        @Test
        void shouldImplementIdentifiableWhenSourceKindIsConcreteClass() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.CONCRETE_CLASS, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(IMPLEMENTS_IDENTIFIABLE);
        }

        @Test
        void shouldImplementIdentifiableWhenSourceKindIsRecord() {

            // Arrange
            final EntityClassGenerator generator = new EntityClassGenerator(createConfig(SourceKind.RECORD, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(IMPLEMENTS_IDENTIFIABLE);
        }
    }

    @Nested
    class GeneratedEntityStructureTests {

        @Test
        void shouldAddEntityAndTableAnnotations() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Entity");
            assertThat(code).contains("@Table(");
            assertThat(code).contains(TABLE_NAME_COMPANY);
        }

        @Test
        void shouldAddGeneratedAnnotationWithProcessorName() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Generated");
            assertThat(code).contains(PROCESSOR_NAME);
        }

        @Test
        void shouldAddSerialVersionUidField() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Serial");
            assertThat(code).contains("private static final long serialVersionUID");
        }

        @Test
        void shouldAddIdFieldWithJpaAnnotations() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Id");
            assertThat(code).contains("@GeneratedValue");
            assertThat(code).contains("private UUID id;");
        }

        @Test
        void shouldAddNoArgsConstructor() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(ENTITY_CLASS_NAME + "() {");
        }

        @Test
        void shouldAddGetIdMethod() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Override");
            assertThat(code).contains("public UUID getId()");
            assertThat(code).contains("return id;");
        }

        @Test
        void shouldAddIdentityMethods() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("public final boolean equals(");
            assertThat(code).contains("public final int hashCode()");
            assertThat(code).contains("public final int compareTo(");
        }

        @Test
        void shouldAddBuilderPattern() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("public static Builder builder()");
            assertThat(code).contains("public Builder toBuilder()");
            assertThat(code).contains("public static final class Builder");
        }

        @Test
        void shouldUseCorrectPackage() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.packageName).isEqualTo(PACKAGE_NAME);
        }

        @Test
        void shouldUseFourSpaceIndent() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("    @Serial");
        }
    }

    @Nested
    class PropertyTests {

        @Test
        void shouldAddPropertyFieldsAndGetters() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(PRIVATE_STRING_NAME);
            assertThat(code).contains(PUBLIC_GET_NAME);
            assertThat(code).contains("return name;");
        }

        @Test
        void shouldAddOverrideOnGetterWhenSourceKindIsInterface() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).contains(OVERRIDE_GETTER);
        }

        @Test
        void shouldAddOverrideOnGetterWhenSourceKindIsAbstractClass() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.ABSTRACT_CLASS, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).contains(OVERRIDE_GETTER);
        }

        @Test
        void shouldNotAddOverrideOnGetterWhenSourceKindIsConcreteClass() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.CONCRETE_CLASS, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).doesNotContain(OVERRIDE_GETTER);
        }

        @Test
        void shouldNotAddOverrideOnGetterWhenSourceKindIsRecord() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).doesNotContain(OVERRIDE_GETTER);
        }

        @Test
        void shouldPropagatePropertyAnnotationsOnFieldAndGetter() {

            // Arrange
            final AnnotationSpec columnAnnotation
                = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, COLUMN_NAME))
                    .addMember("nullable", "false")
                    .build();
            final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE,
                List.of(columnAnnotation), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(COLUMN_ANNOTATION);
            assertThat(code).contains(NULLABLE_FALSE);
            assertThat(code).contains(PRIVATE_STRING_NAME);
            assertThat(code).contains("@Column(\n            nullable = false\n    )" + "\n    " + PUBLIC_GET_NAME);
        }

        @Test
        void shouldHandleMultipleProperties() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null),
                    new PropertyDescriptor("age", TypeName.INT, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(PRIVATE_STRING_NAME);
            assertThat(code).contains("private int age;");
            assertThat(code).contains(PUBLIC_GET_NAME);
            assertThat(code).contains("public int getAge()");
        }

        @Test
        void shouldUseBooleanIsGetterPrefix() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor("active", TypeName.BOOLEAN, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("public boolean isActive()");
        }
    }

    @Nested
    class EnumPropertyTests {

        @Test
        void shouldAddEnumeratedStringWhenPropertyIsEnum() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(STATUS_PROPERTY, STRING_TYPE, List.of(), true, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(ENUMERATED_STRING);
            assertThat(code).contains("private String " + STATUS_PROPERTY + ";");
        }

        @Test
        void shouldNotAddEnumeratedWhenPropertyIsNotEnum() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).doesNotContain(ENUMERATED_ANNOTATION);
        }

        @Test
        void shouldNotAddEnumeratedWhenUserAlreadyProvided() {

            // Arrange
            final AnnotationSpec userEnumerated
                = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, "Enumerated")).build();
            final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(STATUS_PROPERTY, STRING_TYPE,
                List.of(userEnumerated), true, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert — user's bare @Enumerated is kept; no extra
            // @Enumerated(EnumType.STRING) is added by the generator
            final String code = result.toString();
            assertThat(code).contains(ENUMERATED_ANNOTATION);
            assertThat(code).doesNotContain(ENUMERATED_STRING);
        }
    }

    @Nested
    class ColumnNullabilityTests {

        @Test
        void shouldAddColumnNullableFalseWhenPropertyNotNullable() {

            // Arrange
            final List<PropertyDescriptor> properties
                = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(COLUMN_ANNOTATION);
            assertThat(code).contains(NULLABLE_FALSE);
        }

        @Test
        void shouldNotAddColumnOnPropertyWhenPropertyIsNullable() {

            // Arrange
            final AnnotationSpec nullableAnnotation
                = AnnotationSpec.builder(ClassName.get("org.jspecify.annotations", "Nullable")).build();
            final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE,
                List.of(nullableAnnotation), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert — nullable property should not get @Column
            final String code = result.toString();
            assertThat(code).contains("@Nullable\n    " + PRIVATE_STRING_NAME);
            assertThat(code).doesNotContain(
                COLUMN_ANNOTATION + "\n" + "            " + NULLABLE_FALSE + "\n    )\n    " + PRIVATE_STRING_NAME);
        }

        @Test
        void shouldNotAddSecondColumnWhenUserAlreadyProvided() {

            // Arrange
            final AnnotationSpec userColumn = AnnotationSpec.builder(ClassName.get(JAKARTA_PERSISTENCE, COLUMN_NAME))
                .addMember("length", "100")
                .build();
            final List<PropertyDescriptor> properties = List
                .of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(userColumn), false, false, false, null));
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.RECORD, properties));

            // Act
            final JavaFile result = generator.generate();

            // Assert — user's @Column(length=100) kept, no extra
            // @Column(nullable=false) added on the name property
            final String code = result.toString();
            assertThat(code).contains("length = 100");
            assertThat(code).contains("@Column(\n            length = 100\n    )\n    " + PRIVATE_STRING_NAME);
        }
    }

    @Nested
    class VersionFieldTests {

        private EntityGeneratorConfig createVersionedConfig(final boolean versioned) {

            return baseBuilder(SourceKind.RECORD).flags(PersistenceFlags.of(versioned, false, false)).build();
        }

        @Test
        void shouldAddVersionFieldWhenVersionedIsTrue() {

            // Arrange
            final EntityClassGenerator generator = new EntityClassGenerator(createVersionedConfig(true));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains(VERSION_ANNOTATION);
            assertThat(code).contains(PRIVATE_LONG_VERSION);
        }

        @Test
        void shouldAddVersionGetterWhenVersionedIsTrue() {

            // Arrange
            final EntityClassGenerator generator = new EntityClassGenerator(createVersionedConfig(true));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("public Long getVersion()");
            assertThat(code).contains("return version;");
        }

        @Test
        void shouldNotAddVersionFieldWhenVersionedIsFalse() {

            // Arrange
            final EntityClassGenerator generator = new EntityClassGenerator(createVersionedConfig(false));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).doesNotContain(VERSION_ANNOTATION);
            assertThat(code).doesNotContain(PRIVATE_LONG_VERSION);
        }

        @Test
        void shouldAddNullableOnVersionField() {

            // Arrange
            final EntityClassGenerator generator = new EntityClassGenerator(createVersionedConfig(true));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("@Version\n    @Nullable\n    private Long version;");
        }
    }

    @Nested
    class SnakeCaseConversionTests {

        @Test
        void shouldConvertCamelCaseToSnakeCase() {

            // Arrange
            final EntityClassGenerator generator
                = new EntityClassGenerator(createConfig(SourceKind.INTERFACE, List.of()));

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).contains(TABLE_NAME_COMPANY);
        }

        @Test
        void shouldConvertMultiWordCamelCaseToSnakeCase() {

            // Arrange
            final ClassName multiWordSource = ClassName.get(PACKAGE_NAME, "CompanyDepartment");
            final EntityGeneratorConfig config
                = baseBuilder(SourceKind.INTERFACE)
                    .naming(PACKAGE_NAME, "CompanyDepartmentEntity", multiWordSource, SourceKind.INTERFACE,
                        "company_department")
                    .build();
            final EntityClassGenerator generator = new EntityClassGenerator(config);

            // Act
            final JavaFile result = generator.generate();

            // Assert
            assertThat(result.toString()).contains("name = \"company_department\"");
        }
    }

    @Nested
    class PrimitiveIdTypeTests {

        @Test
        void shouldBoxPrimitiveIdType() {

            // Arrange
            final EntityGeneratorConfig config
                = baseBuilder(SourceKind.INTERFACE)
                    .idModel(new SourceIdFieldReader.IdField(TypeName.LONG,
                        FakeSourceProperty.of(ID_FIELD_NAME, UUID_QUALIFIED_NAME)), IdStrategyConfig.DEFAULT, null)
                    .build();
            final EntityClassGenerator generator = new EntityClassGenerator(config);

            // Act
            final JavaFile result = generator.generate();

            // Assert
            final String code = result.toString();
            assertThat(code).contains("Identifiable<Long>");
        }
    }

    @Nested
    class ConfigDefensiveCopyTests {

        @Test
        void shouldDefensivelyCopyProperties() {

            // Arrange
            final List<PropertyDescriptor> properties = new ArrayList<>(
                List.of(new PropertyDescriptor(PROPERTY_NAME, STRING_TYPE, List.of(), false, false, false, null)));
            final EntityGeneratorConfig config = baseBuilder(SourceKind.INTERFACE)
                .idModel(new SourceIdFieldReader.IdField(UUID_TYPE,
                    FakeSourceProperty.of(ID_FIELD_NAME, UUID_QUALIFIED_NAME)), IdStrategyConfig.DEFAULT, null)
                .properties(properties)
                .build();

            // Act
            properties.clear();

            // Assert
            assertThat(config.properties()).hasSize(1);
        }

        @Test
        void shouldDefensivelyCopyExcludedPackages() {

            // Arrange
            final Set<String> packages = new HashSet<>(Set.of(LOMBOK_PACKAGE));
            final EntityGeneratorConfig config = baseBuilder(SourceKind.INTERFACE)
                .idModel(new SourceIdFieldReader.IdField(UUID_TYPE,
                    FakeSourceProperty.of(ID_FIELD_NAME, UUID_QUALIFIED_NAME)), IdStrategyConfig.DEFAULT, null)
                .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, packages)
                .build();

            // Act
            packages.clear();

            // Assert
            assertThat(config.excludedPackages()).hasSize(1);
        }
    }
}
