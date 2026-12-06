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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DomainShape}.
 *
 * <p>
 * The case worth pinning hardest is a record domain emitted into an entity
 * sub-package: the domain type is the user's record, but the generated entity
 * lives elsewhere, and comparing the domain against the entity's package
 * answered BEAN — so the patch walkers emitted {@code getX()} accessors a
 * record does not have, and the generated code did not compile.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DomainShapeTest {

    /** The package the user's source type is declared in. */
    private static final String SOURCE_PACKAGE = "com.example";

    /** The sub-package the generated entity is emitted into. */
    private static final String ENTITY_PACKAGE = SOURCE_PACKAGE + ".persistence";

    /** The source type's simple name. */
    private static final String SOURCE_NAME = "SensorReading";

    /** The generated entity's simple name. */
    private static final String ENTITY_NAME = SOURCE_NAME + "Entity";

    /** The UUID identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** No-inheritance strategy name. */
    private static final String NONE = "NONE";

    /** The discriminator column name. */
    private static final String DTYPE = "dtype";

    /** The REST resource name. */
    private static final String RESOURCE = "sensorReading";

    /** The REST base path. */
    private static final String PATH = "/sensor-readings";

    /** The sub-package the generated DTOs are emitted into. */
    private static final String DTO_PACKAGE = SOURCE_PACKAGE + ".dto";

    @Test
    @DisplayName("Should answer RECORD for a record domain generated into an entity sub-package")
    void shouldAnswerRecordForRecordDomainInEntitySubPackage() {

        // Arrange — the shape that shipped broken: the domain IS the user's record, and the entity
        // is emitted one package down, so the two package names differ.
        final ClassName source = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);
        final EntityMetadata metadata = metadataWithDomain(source, source);

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadata);

        // Assert
        assertThat(shape).isEqualTo(GetterNames.OwnerShape.RECORD);
    }

    @Test
    @DisplayName("Should answer BEAN when the framework generated a standalone model")
    void shouldAnswerBeanWhenFrameworkGeneratedItsOwnModel() {

        // Arrange — a record that does not implement Identifiable gets a generated *Model bean, and
        // the accessors are emitted against that, not against the record.
        final ClassName source = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);
        final ClassName model = ClassName.get(SOURCE_PACKAGE + ".model", SOURCE_NAME + "Model");

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadataWithDomain(source, model));

        // Assert
        assertThat(shape).isEqualTo(GetterNames.OwnerShape.BEAN);
    }

    @Test
    @DisplayName("Should answer BEAN for a concrete-class source whatever its topology")
    void shouldAnswerBeanForConcreteClassSource() {

        // Arrange
        final ClassName source = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);
        final EntityMetadata metadata
            = builderWithDomain(source, source)
                .persistence(RESOURCE, SourceKind.CONCRETE_CLASS, PersistenceFlags.NONE,
                    new InheritanceInfo(NONE, DTYPE, ""), PersistenceConfig.EMPTY)
                .build();

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadata);

        // Assert
        assertThat(shape).isEqualTo(GetterNames.OwnerShape.BEAN);
    }

    @Test
    @DisplayName("Should answer BEAN in the SAME topology, where the entity is the boundary type")
    void shouldAnswerBeanInSameTopology() {

        // Arrange
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(ENTITY_PACKAGE, SOURCE_NAME, ClassName.get(SOURCE_PACKAGE, SOURCE_NAME),
                ClassName.get(ENTITY_PACKAGE, ENTITY_NAME))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), PATH)
            .persistence(RESOURCE, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadata);

        // Assert
        assertThat(shape).isEqualTo(GetterNames.OwnerShape.BEAN);
    }

    // A store that persists over R2DBC and exposes no transport at all -- the @PersistOnly shape.
    // Reading the reactive CONTROLLER instead of the reactive STORE answered RECORD here while the
    // type resolver answered the entity, so the emitters generated accessors the resolved type does
    // not have and the generated code did not compile.
    @Test
    @DisplayName("Should answer BEAN for a reactive store that exposes no transport")
    void shouldAnswerBeanForReactiveStoreWithoutAnyTransport() {

        // Arrange
        final ClassName source = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);
        final EntityMetadata metadata = builderWithDomain(source, source)
            .adapterPlan(new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadata);

        // Assert
        assertThat(shape).as("the generated entity travels end to end, and it is a bean")
            .isEqualTo(GetterNames.OwnerShape.BEAN);
    }

    // The peer of the case above: a blocking store with no transport keeps the user's record as the
    // domain type, so the two must not be collapsed into "has no transport".
    @Test
    @DisplayName("Should answer RECORD for a blocking store that exposes no transport")
    void shouldAnswerRecordForBlockingStoreWithoutAnyTransport() {

        // Arrange
        final ClassName source = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);
        final EntityMetadata metadata = builderWithDomain(source, source)
            .adapterPlan(new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.JPA)))
            .build();

        // Act
        final GetterNames.OwnerShape shape = DomainShape.of(metadata);

        // Assert
        assertThat(shape).isEqualTo(GetterNames.OwnerShape.RECORD);
    }

    private static EntityMetadata metadataWithDomain(final ClassName source, final ClassName domain) {

        return builderWithDomain(source, domain).build();
    }

    private static EntityMetadataBuilder builderWithDomain(final ClassName source, final ClassName domain) {

        final ClassName dto = ClassName.get(DTO_PACKAGE, SOURCE_NAME + "Dto");
        final DtoTypology typology
            = DtoTypology.single(dto, domain, ClassName.get(DTO_PACKAGE, SOURCE_NAME + "DtoMapper"),
                ClassName.get(ENTITY_PACKAGE, SOURCE_NAME + "EntityMapper"));

        return EntityMetadata.builder()
            .naming(ENTITY_PACKAGE, SOURCE_NAME, source, ClassName.get(ENTITY_PACKAGE, ENTITY_NAME), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), PATH)
            .persistence(RESOURCE, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of());
    }
}
