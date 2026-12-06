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

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.migration.RelationalMapping;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JpaRelationalMapping} covering the collection
 * tables, document columns, and duration columns the generated JPA entity
 * maps, their absence for an entity another backend persists, the
 * sequence a {@code SEQUENCE} identifier is drawn from, and the identity
 * column an {@code IDENTITY} identifier needs.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaRelationalMappingTest {

    /** The test package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity simple name. */
    private static final String COMPANY_NAME = "Company";

    /** The ordered collection field. */
    private static final String ALIASES = "aliases";

    /** The distinct collection field. */
    private static final String TAGS = "tags";

    /** The document field. */
    private static final String PREFERENCES = "preferences";

    /** The duration field. */
    private static final String GRACE_PERIOD = "gracePeriod";

    /** The collection member of the embedded address. */
    private static final String PHONE_NUMBERS = "phoneNumbers";

    /** The column a company collection table references its owner by. */
    private static final String COMPANY_ID = "company_id";

    /** The SQL type of a text element. */
    private static final String VARCHAR = "varchar";

    /** The SEQUENCE id strategy. */
    private static final String SEQUENCE = "SEQUENCE";

    /** The declared id sequence. */
    private static final String PAYMENT_SEQ = "payment_seq";

    /** The allocation size of the declared id sequence. */
    private static final int ALLOCATION_SIZE = 25;

    /** The type of a text collection. */
    private static final TypeName STRING = ClassName.get(String.class);

    /** A text property without a declared width. */
    private static final String TITLE = "title";

    /** A text property with a declared {@code @Size(max)}. */
    private static final String NICKNAME = "nickname";

    /** The width {@link #NICKNAME} declares. */
    private static final int NICKNAME_LENGTH = 80;

    @Test
    void shouldDescribeElementCollectionTablesAsTheEntityGeneratorNamesThem() {

        // Arrange
        final EntityJpaDetections detections = detections(
            Map.of(ALIASES,
                new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.LIST, STRING, false), TAGS,
                new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.SET, STRING, false)),
            Map.of());

        // Act
        final RelationalMapping mapping
            = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT), detections, List.of(), Map.of());

        // Assert
        assertThat(mapping.valueCollections()).containsExactlyInAnyOrder(
            new RelationalMapping.ValueCollection(ALIASES, "company_aliases", COMPANY_ID,
                new SpecialColumn("aliase", VARCHAR, false), "aliases_order", false),
            new RelationalMapping.ValueCollection(TAGS, "company_tags", COMPANY_ID,
                new SpecialColumn("tag", VARCHAR, false), "", true));
    }

    @Test
    void shouldStoreDocumentAsJsonbAndDurationAsNanosecondNumberWhenEntityIsJpa() {

        // Arrange
        final EntityJpaDetections detections
            = detections(Map.of(), Map.of(PREFERENCES, new JsonColumnDescriptor(true)));

        // Act
        final RelationalMapping mapping
            = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT), detections, List.of(), Map.of());

        // Assert
        assertThat(mapping.columnTypes()).containsExactly(Map.entry(PREFERENCES, "jsonb"),
            Map.entry(GRACE_PERIOD, "numeric(21)"));
    }

    @Test
    void shouldSizeTextColumnAsTheMappingDeclaresItWhenEntityIsJpa() {

        // Arrange
        final AnnotationSpec size = AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "Size"))
            .addMember("max", "$L", NICKNAME_LENGTH)
            .build();
        final EntityMetadata metadata = company(AdapterPlan.DEFAULT, List.of(property(TITLE, STRING),
            new PropertyDescriptor(NICKNAME, STRING, List.of(size), false, false, false, null)), List.of());

        // Act
        final RelationalMapping mapping
            = JpaRelationalMapping.of(metadata, detections(Map.of(), Map.of()), List.of(), Map.of());

        // Assert
        assertThat(mapping.columnTypes()).as("JPA's default width, then the declared @Size(max)")
            .containsEntry(TITLE, "varchar(255)")
            .containsEntry(NICKNAME, "varchar(" + NICKNAME_LENGTH + ")");
    }

    @Test
    void shouldKeepOnlyInjectedColumnsWhenAnotherBackendPersistsTheEntity() {

        // Arrange
        final AdapterPlan jooq = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ));
        final EntityJpaDetections detections = detections(
            Map.of(TAGS,
                new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.SET, STRING, false)),
            Map.of(PREFERENCES, new JsonColumnDescriptor(true)));
        final List<SpecialColumn> version = List.of(new SpecialColumn("version", "bigint", false, "0"));

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(jooq), detections, version, Map.of());

        // Assert
        assertThat(mapping).isEqualTo(RelationalMapping.of(version, List.of()));
    }

    @Test
    void shouldKeepCollectionOfGeneratedEmbeddableInOwnersCollectionTable() {

        // Arrange
        final ClassName addressEmbeddable = ClassName.get(PACKAGE_NAME, "AddressEmbeddable");
        final EmbeddableTypeInfo address
            = new EmbeddableTypeInfo(addressEmbeddable, ClassName.get(PACKAGE_NAME, "Address"),
                List.of(property(PHONE_NUMBERS, ParameterizedTypeName.get(ClassName.get(List.class), STRING))),
                List.of(), false, List.of(), "address", GetterNames.OwnerShape.BEAN);
        final EntityMetadata company = company(AdapterPlan.DEFAULT, List.of(), List.of(address));
        final Map<ClassName, Map<String, ElementCollectionDescriptor>> embedded
            = Map.of(addressEmbeddable, Map.of(PHONE_NUMBERS,
                new ElementCollectionDescriptor(ElementCollectionDescriptor.CollectionKind.LIST, STRING, false)));

        // Act
        final RelationalMapping mapping
            = JpaRelationalMapping.of(company, detections(Map.of(), Map.of()), List.of(), embedded);

        // Assert
        assertThat(mapping.valueCollections())
            .containsExactly(new RelationalMapping.ValueCollection(PHONE_NUMBERS, "company_phone_numbers", COMPANY_ID,
                new SpecialColumn("phone_number", VARCHAR, false), "phone_numbers_order", false));
    }

    @Test
    void shouldDrawIdFromDeclaredSequenceIncrementedByAllocationSizeWhenStrategyIsSequence() {

        // Arrange
        final IdStrategyConfig sequence = new IdStrategyConfig(SEQUENCE, PAYMENT_SEQ, ALLOCATION_SIZE, "", false);

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT),
            identifiedBy(sequence, EntityJpaDetections.CompositeKeyInfo.NONE), List.of(), Map.of());

        // Assert
        assertThat(mapping.sequences()).containsExactly(new RelationalMapping.Sequence(PAYMENT_SEQ, ALLOCATION_SIZE));
    }

    @Test
    void shouldNameSequenceAfterGeneratorWhenSequenceIsNotDeclared() {

        // Arrange
        final IdStrategyConfig sequence = new IdStrategyConfig(SEQUENCE, "", ALLOCATION_SIZE, "", false);

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT),
            identifiedBy(sequence, EntityJpaDetections.CompositeKeyInfo.NONE), List.of(), Map.of());

        // Assert
        assertThat(mapping.sequences()).containsExactly(new RelationalMapping.Sequence("id_seq_gen", ALLOCATION_SIZE));
    }

    @Test
    void shouldDrawIdFromSequenceWhenAnotherBackendPersistsTheEntity() {

        // Arrange
        final AdapterPlan jooq = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ));
        final IdStrategyConfig sequence = new IdStrategyConfig(SEQUENCE, PAYMENT_SEQ, ALLOCATION_SIZE, "", false);

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(jooq),
            identifiedBy(sequence, EntityJpaDetections.CompositeKeyInfo.NONE), List.of(), Map.of());

        // Assert
        assertThat(mapping.sequences()).containsExactly(new RelationalMapping.Sequence(PAYMENT_SEQ, ALLOCATION_SIZE));
    }

    @Test
    void shouldDrawIdFromNoSequenceWhenStrategyIsIdentity() {

        // Arrange
        final IdStrategyConfig identity = new IdStrategyConfig("IDENTITY", PAYMENT_SEQ, ALLOCATION_SIZE, "", false);

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT),
            identifiedBy(identity, EntityJpaDetections.CompositeKeyInfo.NONE), List.of(), Map.of());

        // Assert
        assertThat(mapping.sequences()).isEmpty();
    }

    @Test
    void shouldDrawIdFromNoSequenceWhenKeyIsComposite() {

        // Arrange
        final IdStrategyConfig sequence = new IdStrategyConfig(SEQUENCE, PAYMENT_SEQ, ALLOCATION_SIZE, "", false);
        final EntityJpaDetections.CompositeKeyInfo compositeKey = new EntityJpaDetections.CompositeKeyInfo(
            ClassName.get(PACKAGE_NAME, "CompanyKey"), null, List.of(), List.of());

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(companyServedBy(AdapterPlan.DEFAULT),
            identifiedBy(sequence, compositeKey), List.of(), Map.of());

        // Assert
        assertThat(mapping.sequences()).isEmpty();
    }

    @Test
    void shouldCreateIntegerKeyAsIdentityColumnWhenStrategyIsIdentity() {

        // Arrange
        final EntityMetadata ticket = companyIdentifiedBy(ClassName.get(Long.class));

        // Act
        final RelationalMapping mapping
            = JpaRelationalMapping.of(ticket, detections(Map.of(), Map.of()), List.of(), Map.of());

        // Assert
        assertThat(mapping.columnTypes()).as("a numeric id defaults to IDENTITY, which the database must fill")
            .containsEntry("id", "bigint generated by default as identity");
    }

    @Test
    void shouldKeepPlainKeyWhenIdIsDrawnFromSequence() {

        // Arrange
        final EntityMetadata payment = companyIdentifiedBy(ClassName.get(Long.class));
        final IdStrategyConfig sequence = new IdStrategyConfig(SEQUENCE, PAYMENT_SEQ, ALLOCATION_SIZE, "", false);

        // Act
        final RelationalMapping mapping = JpaRelationalMapping.of(payment,
            identifiedBy(sequence, EntityJpaDetections.CompositeKeyInfo.NONE), List.of(), Map.of());

        // Assert
        assertThat(mapping.columnTypes()).doesNotContainKey("id");
    }

    private static EntityJpaDetections detections(
        final Map<String, ElementCollectionDescriptor> collections, final Map<String, JsonColumnDescriptor> json) {

        return new EntityJpaDetections(IdStrategyConfig.DEFAULT, EntityJpaDetections.CompositeKeyInfo.NONE,
            SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, collections, json);
    }

    private static EntityJpaDetections identifiedBy(
        final IdStrategyConfig idStrategy, final EntityJpaDetections.CompositeKeyInfo compositeKey) {

        return new EntityJpaDetections(idStrategy, compositeKey, SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY, Map.of(),
            Map.of());
    }

    private static EntityMetadata companyServedBy(final AdapterPlan plan) {

        final TypeName listOfString = ParameterizedTypeName.get(ClassName.get(List.class), STRING);
        return company(plan,
            List.of(property(ALIASES, listOfString), property(TAGS, listOfString),
                property(PREFERENCES, ParameterizedTypeName.get(ClassName.get(Map.class), STRING, STRING)),
                property(GRACE_PERIOD, ClassName.get(Duration.class))),
            List.of());
    }

    private static EntityMetadata company(
        final AdapterPlan plan, final List<PropertyDescriptor> properties, final List<EmbeddableTypeInfo> embeddables) {

        return company(ClassName.get("java.util", "UUID"), plan, properties, embeddables);
    }

    private static EntityMetadata company(
        final TypeName idType, final AdapterPlan plan, final List<PropertyDescriptor> properties,
        final List<EmbeddableTypeInfo> embeddables) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, COMPANY_NAME, ClassName.get(PACKAGE_NAME, COMPANY_NAME),
                ClassName.get(PACKAGE_NAME, COMPANY_NAME + "Entity"))
            .idTypeInfo(idType, idType)
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(properties, embeddables)
            .adapterPlan(plan)
            .build();
    }

    private static EntityMetadata companyIdentifiedBy(final TypeName idType) {

        return company(idType, AdapterPlan.DEFAULT, List.of(), List.of());
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }
}
