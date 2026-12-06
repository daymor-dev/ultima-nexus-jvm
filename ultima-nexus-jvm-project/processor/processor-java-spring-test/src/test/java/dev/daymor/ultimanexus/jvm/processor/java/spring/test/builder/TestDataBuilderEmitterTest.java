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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.builder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.ClassNaming;
import dev.daymor.ultimanexus.jvm.processor.common.CrudApiInfo;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.IdTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TypeHierarchy;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TestDataBuilderEmitter}.
 *
 * <p>
 * Verifies that the emitter produces a {@code {Entity}TestDataBuilder}
 * class with a static {@code a{Entity}()} factory returning the
 * Lombok builder pre-populated with scalar defaults derived from
 * the entity's String and primitive properties.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TestDataBuilderEmitterTest {

    /** Stamped {@code @Generated.value}. */
    private static final String PROCESSOR_NAME = "test-processor";

    /** Expected class declaration in the emitted source. */
    private static final String GENERATED_CLASS = "class CompanyTestDataBuilder";

    /** Expected factory-method name. */
    private static final String FACTORY_NAME = "aCompany";

    /** Test entity package. */
    private static final String PACKAGE = "com.example";

    /** Test entity simple name. */
    private static final String SIMPLE_NAME = "Company";

    /** Test entity generated class name. */
    private static final String ENTITY_NAME = "CompanyEntity";

    /** Test entity REST path. */
    private static final String REST_PATH = "/companies";

    /** Test entity table name. */
    private static final String TABLE_NAME = "company";

    /** The unique text property. */
    private static final String CODE = "code";

    /** The unique numeric property. */
    private static final String SERIAL = "serial";

    /** The declaration of the indexed factory. */
    private static final String INDEXED_FACTORY = "public static CompanyEntity aCompany(final int index)";

    /** The property an owned fixture declares its owner on. */
    private static final String OWNER_FIELD = "owner";

    @Test
    @DisplayName("Emits CompanyTestDataBuilder with aCompany() factory pre-populating String fields")
    void shouldEmitTestDataBuilderWithSensibleStringDefaults() {

        final EntityMetadata metadata = companyMetadataWithStringProperty();
        final JavaFile file = TestDataBuilderEmitter.emit(metadata, PROCESSOR_NAME, null, List.of());

        assertThat(file).isNotNull();
        final String source = file.toString();
        assertThat(source).contains(GENERATED_CLASS)
            .contains("public static")
            .contains(FACTORY_NAME)
            .contains(".name(\"Sample Name\")");
    }

    @Test
    @DisplayName("Emits an enum field defaulted to its first declared constant")
    void shouldDefaultEnumFieldToFirstConstant() {

        final EntityMetadata metadata = companyMetadataWithEnumProperty();
        final JavaFile file = TestDataBuilderEmitter.emit(metadata, PROCESSOR_NAME, null, List.of());

        assertThat(file.toString()).as("the enum field starts in a valid first-constant state")
            .contains(".status(OrderStatus.values()[0])");
    }

    @Test
    @DisplayName("Emits a parseable literal for every supported java.time type")
    void shouldSampleEverySupportedTemporalType() {

        final Map<String, String> expectedByType = Map.of("LocalDate", ".at(LocalDate.parse(\"2020-01-02\"))",
            "LocalTime", ".at(LocalTime.parse(\"03:04:05\"))", "LocalDateTime",
            ".at(LocalDateTime.parse(\"2020-01-02T03:04:05\"))", "OffsetDateTime",
            ".at(OffsetDateTime.parse(\"2020-01-02T03:04:05Z\"))", "OffsetTime", ".at(OffsetTime.parse(\"03:04:05Z\"))",
            "ZonedDateTime", ".at(ZonedDateTime.parse(\"2020-01-02T03:04:05Z\"))", "Instant",
            ".at(Instant.parse(\"2020-01-02T03:04:05Z\"))");

        assertThat(expectedByType).allSatisfy((simpleName, expected) -> {

            final JavaFile file = TestDataBuilderEmitter.emit(companyMetadataWithTemporalProperty(simpleName),
                PROCESSOR_NAME, null, List.of());

            assertThat(file.toString())
                .as("a non-null %s column is rejected by the database when the builder leaves it unset", simpleName)
                .contains(expected);
        });
    }

    @Test
    @DisplayName("Builds every embedded value through its constructor with sampled members")
    void shouldBuildEmbeddedValueWhenEntityHoldsOne() {

        // Arrange
        final ClassName calibration = ClassName.get(PACKAGE, "Calibration");
        final EmbeddableTypeInfo embeddable = new EmbeddableTypeInfo(calibration, calibration,
            List.of(member("zeroPoint", TypeName.INT), member("unit", ClassName.get(String.class)),
                member("measuredOn", ClassName.get(UUID.class))),
            List.of(), true, List.of(), "calibration", GetterNames.OwnerShape.BEAN);

        // Act
        final String source
            = TestDataBuilderEmitter.emit(companyMetadataWithNoProperties(), PROCESSOR_NAME, null, List.of(embeddable))
                .toString();

        // Assert
        assertThat(source).contains(".calibration(new Calibration(100, \"Sample Unit\", "
            + "UUID.fromString(\"00000000-0000-4000-8000-000000000001\")))");
    }

    @Test
    @DisplayName("Leaves an unsampled primitive member at zero, since a primitive has no null")
    void shouldPassZeroForUnsampledPrimitiveMember() {

        // Arrange
        final ClassName flags = ClassName.get(PACKAGE, "Flags");
        final EmbeddableTypeInfo embeddable = new EmbeddableTypeInfo(flags, flags, List.of(member(CODE, TypeName.CHAR)),
            List.of(), true, List.of(), "flags", GetterNames.OwnerShape.BEAN);

        // Act
        final String source
            = TestDataBuilderEmitter.emit(companyMetadataWithNoProperties(), PROCESSOR_NAME, null, List.of(embeddable))
                .toString();

        // Assert
        assertThat(source).contains(".flags(new Flags((char) 0))");
    }

    private static PropertyDescriptor member(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.<AnnotationSpec>of(), false, false, false, null);
    }

    @Test
    @DisplayName("Emits an empty factory when the entity has no scalar properties at all")
    void shouldStillEmitFactoryWhenEntityHasNoScalarProperties() {

        final EntityMetadata metadata = companyMetadataWithNoProperties();
        final JavaFile file = TestDataBuilderEmitter.emit(metadata, PROCESSOR_NAME, null, List.of());

        assertThat(file).isNotNull();
        final String source = file.toString();
        assertThat(source).contains(GENERATED_CLASS).contains(FACTORY_NAME).contains(".builder()");
    }

    // A row seeded through the repository never passes the request path, so the owner column holds
    // whatever this builder writes. Sampling it gave every seeded row an owner no caller could
    // authenticate as, and the suite then read its own rows back as an empty page -- the same answer
    // a correct narrowing gives, so the seeding defect read as a framework one.
    @Test
    @DisplayName("Seeds an @OwnedBy entity's owner with the subject the suite authenticates as")
    void shouldSeedTheOwnerWithTheSubjectTheSuiteAuthenticatesAs() {

        final JavaFile file = TestDataBuilderEmitter.emit(companyMetadataOwnedBy(), PROCESSOR_NAME, null, List.of());

        assertThat(file.toString()).contains(".owner(\"" + OwnershipTestPlan.OWNER_SUBJECT + "\")")
            .doesNotContain(".owner(\"Sample Owner\")");
    }

    @Test
    @DisplayName("The indexed factory gives every unique field, text and number alike, a value distinct per index")
    void shouldVaryEveryUniqueFieldWhenIndexedFactoryIsCalled() {

        // Arrange
        final PropertyDescriptor code
            = new PropertyDescriptor(CODE, ClassName.get(String.class), List.of(), false, false, false, null);
        final PropertyDescriptor serial
            = new PropertyDescriptor(SERIAL, ClassName.get(Integer.class), List.of(), false, false, false, null);
        final PersistenceConfig config = PersistenceConfig.EMPTY
            .withUniqueConstraints(List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(CODE)),
                new PersistenceConfig.UniqueConstraintDefinition("", List.of(SERIAL))));
        final EntityMetadata metadata = companyMetadata(List.of(code, serial), config);

        // Act
        final String source = TestDataBuilderEmitter.emit(metadata, PROCESSOR_NAME, null, List.of()).toString();

        // Assert
        assertThat(source).contains(INDEXED_FACTORY)
            .contains("return aCompany().toBuilder()")
            .contains(".code(\"Sample Code-\" + index)")
            .contains(".serial(1000 + index)");
    }

    @Test
    @DisplayName("The indexed factory is the plain sample when no field is unique")
    void shouldReturnPlainSampleWhenNoFieldIsUnique() {

        // Act
        final String source
            = TestDataBuilderEmitter.emit(companyMetadataWithStringProperty(), PROCESSOR_NAME, null, List.of())
                .toString();

        // Assert
        assertThat(source).contains(INDEXED_FACTORY).contains("return aCompany();").doesNotContain("toBuilder()");
    }

    private static
        EntityMetadata companyMetadata(final List<PropertyDescriptor> properties, final PersistenceConfig config) {

        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(properties, List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE, config),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static EntityMetadata companyMetadataOwnedBy() {

        final PropertyDescriptor owner = new PropertyDescriptor(OWNER_FIELD, ClassName.get(String.class),
            List.<AnnotationSpec>of(), false, false, false, null);
        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(List.of(owner), List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false,
                    new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", "")),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static EntityMetadata companyMetadataWithStringProperty() {

        final PropertyDescriptor nameProperty = new PropertyDescriptor("name", ClassName.get(String.class),
            List.<AnnotationSpec>of(), false, false, false, null);
        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(List.of(nameProperty), List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static EntityMetadata companyMetadataWithTemporalProperty(final String simpleName) {

        final PropertyDescriptor atProperty = new PropertyDescriptor("at", ClassName.get("java.time", simpleName),
            List.<AnnotationSpec>of(), false, false, false, null);
        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(List.of(atProperty), List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static EntityMetadata companyMetadataWithEnumProperty() {

        final PropertyDescriptor statusProperty = new PropertyDescriptor("status",
            ClassName.get(PACKAGE, "OrderStatus"), List.<AnnotationSpec>of(), true, false, false, null);
        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(List.of(statusProperty), List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static EntityMetadata companyMetadataWithNoProperties() {

        return new EntityMetadata(
            new ClassNaming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, ENTITY_NAME), DtoTypology.SAME),
            new IdTypeInfo(uuid(), uuid()), new PropertyCatalog(List.of(), List.of()),
            new CrudApiInfo(CrudOperationSet.all(), REST_PATH, PatchInfo.defaults(), ApiMetaConfig.disabled()),
            new PersistenceInfo(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY),
            TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
    }

    private static TypeName uuid() {

        return TypeName.get(UUID.class);
    }
}
