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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.BaseTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

/**
 * Shared test helper for creating {@link EntityMetadata} instances
 * used across generator unit tests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class GeneratorTestHelper {

    /** Test package name. */
    static final String PACKAGE_NAME = "com.example";

    /** Test entity simple name. */
    static final String ENTITY_NAME = "Company";

    /** Generated entity class name. */
    static final String ENTITY_CLASS_NAME = "CompanyEntity";

    /** REST path for the entity. */
    static final String REST_PATH = "/companies";

    /** Database table name. */
    static final String TABLE_NAME = "company";

    /** The processor name used in @Generated. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** UUID class name for ID type. */
    static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** Default inheritance strategy. */
    static final String INHERITANCE_NONE = "NONE";

    /** Default discriminator column. */
    static final String DEFAULT_DTYPE = "dtype";

    /** A sample property representing a "name" field. */
    static final PropertyDescriptor NAME_PROPERTY
        = new PropertyDescriptor("name", TypeName.get(String.class), List.of(), false, false, false, null);

    /** Target entity for relationship tests. */
    static final ClassName TARGET_ENTITY = ClassName.get(PACKAGE_NAME, "DepartmentEntity");

    /** Target source type for relationship tests. */
    static final ClassName TARGET_SOURCE = ClassName.get(PACKAGE_NAME, "Department");

    /** Generated DTO sub-package used by the SINGLE / SPLIT typology factories. */
    private static final String DTO_PACKAGE = PACKAGE_NAME + ".dto";

    /** Generated Domain↔Dto mapper class name used by the SINGLE / SPLIT typology factories. */
    private static final ClassName DTO_MAPPER_TYPE = ClassName.get(DTO_PACKAGE, ENTITY_NAME + "DtoMapper");

    /** Generated Domain↔Entity mapper class name used by the SINGLE / SPLIT typology factories. */
    private static final ClassName ENTITY_MAPPER_TYPE = ClassName.get(DTO_PACKAGE, ENTITY_NAME + "EntityMapper");

    /** The user-source domain class name used by the SINGLE / SPLIT typology factories. */
    private static final ClassName DOMAIN_TYPE = ClassName.get(PACKAGE_NAME, ENTITY_NAME);

    /** Generated SPLIT-mode request-DTO class name. */
    private static final ClassName REQUEST_TYPE = ClassName.get(DTO_PACKAGE, ENTITY_NAME + "Request");

    /** Generated SPLIT-mode response-DTO class name. */
    private static final ClassName RESPONSE_TYPE = ClassName.get(DTO_PACKAGE, ENTITY_NAME + "Response");

    /** The owned fixture's owner property. */
    private static final String OWNER = "owner";

    private GeneratorTestHelper() {

    }

    /**
     * Creates entity metadata with no properties.
     *
     * @param  ops the CRUD operations
     * @return     the metadata
     */
    static EntityMetadata metadata(final CrudOperationSet ops) {

        return metadata(ops, List.of(), SourceKind.RECORD);
    }

    /**
     * Creates entity metadata with the given properties and source
     * kind.
     *
     * @param  ops        the CRUD operations
     * @param  properties the properties
     * @param  sourceKind the source kind
     * @return            the metadata
     */
    static EntityMetadata metadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties, final SourceKind sourceKind) {

        return baseMetadataBuilder(ops, sourceKind).propertyCatalog(properties, List.of()).build();
    }

    /**
     * Creates entity metadata whose lifecycle a state machine drives.
     *
     * @param  ops          the CRUD operations
     * @param  properties   the properties, the state field among them
     * @param  stateMachine the state machine
     * @return              the metadata
     */
    static EntityMetadata stateMachineMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties,
        final StateMachineDescriptor stateMachine) {

        return baseMetadataBuilder(ops, SourceKind.RECORD).propertyCatalog(properties, List.of())
            .stateMachine(stateMachine)
            .build();
    }

    /**
     * Creates entity metadata served by the reactive REST input and stored
     * with R2DBC.
     *
     * @param  ops the CRUD operations
     * @return     the reactive metadata
     */
    static EntityMetadata reactiveMetadata(final CrudOperationSet ops) {

        return baseMetadataBuilder(ops, SourceKind.RECORD).propertyCatalog(List.of(), List.of())
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }

    /**
     * Creates entity metadata whose {@link ApiMetaConfig} carries
     * the supplied {@link ApiMetaConfig.Versioning} block — used by
     * the versioning-routing tests on the projection / sub-resource /
     * many-to-many controller generators.
     *
     * @param  ops        the CRUD operations
     * @param  properties the entity properties
     * @param  versioning the versioning block to embed in
     *                    {@code @ApiMeta}
     * @return            the metadata with versioning embedded
     */
    static EntityMetadata versionedMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties,
        final ApiMetaConfig.Versioning versioning) {

        return versionedMetadata(ops, properties, versioning, ApiMetaConfig.ContentTypes.DEFAULTS);
    }

    /**
     * Creates entity metadata whose {@link ApiMetaConfig} carries the
     * supplied {@link ApiMetaConfig.Versioning} block and an explicit
     * {@link ApiMetaConfig.ContentTypes} override — used by the
     * MEDIA_TYPE versioning-routing tests where the vendor media type
     * is already resolved into the {@code produces} / {@code consumes}
     * lists.
     *
     * @param  ops          the CRUD operations
     * @param  properties   the entity properties
     * @param  versioning   the versioning block to embed in
     *                      {@code @ApiMeta}
     * @param  contentTypes the explicit produces / consumes media
     *                      types to embed in {@code @ApiMeta}
     * @return              the metadata with versioning and content
     *                      types embedded
     */
    static EntityMetadata versionedMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties,
        final ApiMetaConfig.Versioning versioning, final ApiMetaConfig.ContentTypes contentTypes) {

        final ApiMetaConfig apiMeta
            = new ApiMetaConfig(true, "", "", Set.of(), versioning, ApiMetaConfig.Deprecation.NONE, contentTypes);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH, PatchInfo.defaults(), apiMeta)
            .persistence(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .build();
    }

    /**
     * Creates minimal entity metadata with the given
     * {@link DtoContext}. Used by tests that exercise behaviour
     * gated on {@code dtoContext()} attributes (validation groups,
     * naming overrides) without needing the full property catalog.
     *
     * @param  context the DTO context to embed in the metadata
     * @return         the metadata with that context applied
     */
    static EntityMetadata metadataWithDtoContext(final DtoContext context) {

        return baseMetadataBuilder(CrudOperationSet.of(), SourceKind.RECORD).dtoContext(context)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    /**
     * Creates entity metadata combining the given CRUD operation set
     * with a custom {@link DtoContext}. Used by controller-generator
     * tests that need to exercise validation-group emission on a
     * fully wired controller (not just the support helper).
     *
     * @param  ops     the CRUD operations
     * @param  context the DTO context to embed in the metadata
     * @return         the metadata with both
     */
    static EntityMetadata metadataWithOpsAndDtoContext(final CrudOperationSet ops, final DtoContext context) {

        return baseMetadataBuilder(ops, SourceKind.RECORD).dtoContext(context)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    /**
     * Creates entity metadata for a store-free messaging relay — driven by
     * inbound messages and fulfilled by a messaging producer with no
     * relational store — carrying the given DTO context.
     *
     * @param  ops     the CRUD operations
     * @param  context the DTO context
     * @return         the store-free messaging metadata
     */
    static EntityMetadata storeFreeMessagingMetadata(final CrudOperationSet ops, final DtoContext context) {

        return baseMetadataBuilder(ops, SourceKind.RECORD).dtoContext(context)
            .propertyCatalog(List.of(), List.of())
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING)))
            .build();
    }

    /**
     * Creates entity metadata in SPLIT DTO mode with the given
     * properties and source kind, so generators that branch on the
     * typology (response mapping, link-builder accessor style) can
     * be exercised against a non-{@code SAME} domain.
     *
     * @param  ops        the CRUD operations
     * @param  properties the properties
     * @param  sourceKind the source kind of the domain type
     * @return            the SPLIT-mode metadata
     */
    static EntityMetadata splitMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties, final SourceKind sourceKind) {

        final DtoTypology typology
            = DtoTypology.split(REQUEST_TYPE, RESPONSE_TYPE, null, DOMAIN_TYPE, DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        return typologyMetadata(ops, sourceKind, typology, properties, PersistenceFlags.NONE);
    }

    /**
     * Creates SPLIT-mode metadata whose entity carries a single-field
     * {@code code} business key.
     *
     * @param  ops the CRUD operations
     * @return     the SPLIT-mode metadata with a business key
     */
    static EntityMetadata businessKeySplitMetadata(final CrudOperationSet ops) {

        final DtoTypology typology
            = DtoTypology.split(REQUEST_TYPE, RESPONSE_TYPE, null, DOMAIN_TYPE, DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .businessKey(
                BusinessKeyField.of(List.of(new BusinessKeyField.Component("code", ClassName.get(String.class)))))
            .build();
    }

    /**
     * Creates SPLIT-mode metadata whose rows are owned through an
     * {@code owner} property, readable when shared.
     *
     * @param  ops the CRUD operations
     * @return     the owned SPLIT-mode metadata
     */
    static EntityMetadata ownedSplitMetadata(final CrudOperationSet ops) {

        return ownedSplitBuilder(ops).build();
    }

    /**
     * Creates SPLIT-mode metadata whose rows are owned through an
     * {@code owner} property and which carries a business key.
     *
     * @param  ops        the CRUD operations
     * @param  components the business key's fields, in declaration order
     * @return            the owned SPLIT-mode metadata with a business key
     */
    static EntityMetadata ownedBusinessKeySplitMetadata(
        final CrudOperationSet ops, final List<BusinessKeyField.Component> components) {

        return ownedSplitBuilder(ops).businessKey(BusinessKeyField.of(components)).build();
    }

    private static EntityMetadataBuilder ownedSplitBuilder(final CrudOperationSet ops) {

        final DtoTypology typology
            = DtoTypology.split(REQUEST_TYPE, RESPONSE_TYPE, null, DOMAIN_TYPE, DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        final List<PropertyDescriptor> owner
            = List.of(new PropertyDescriptor(OWNER, ClassName.get(String.class), List.of(), false, false, false, null));
        return typologyBuilder(ops, SourceKind.RECORD, typology, owner, PersistenceFlags.withOwnership(false, false,
            false, new OwnershipConfig(true, OWNER, List.of(), true, "", "")));
    }

    /**
     * Creates SPLIT-mode metadata that is both versioned and
     * auditable, so generators that branch on the conditional-request
     * validators can be exercised against the
     * {@code VersionedResult} carrier shape.
     *
     * @param  ops        the CRUD operations
     * @param  properties the entity properties
     * @param  sourceKind the source kind
     * @return            the versioned + auditable SPLIT-mode metadata
     */
    static EntityMetadata versionedSplitMetadata(
        final CrudOperationSet ops, final List<PropertyDescriptor> properties, final SourceKind sourceKind) {

        final DtoTypology typology
            = DtoTypology.split(REQUEST_TYPE, RESPONSE_TYPE, null, DOMAIN_TYPE, DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        return typologyMetadata(ops, sourceKind, typology, properties, PersistenceFlags.of(true, true, false));
    }

    /**
     * Creates SPLIT-mode metadata that is versioned, auditable, soft-deleting and restorable, so generators that
     * expose the restore endpoint can be exercised against the conditional-request validators.
     *
     * @param  ops the CRUD operations
     * @return     the restorable versioned + auditable SPLIT-mode metadata
     */
    static EntityMetadata restorableVersionedMetadata(final CrudOperationSet ops) {

        final DtoTypology typology
            = DtoTypology.split(REQUEST_TYPE, RESPONSE_TYPE, null, DOMAIN_TYPE, DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        final PersistenceConfig restorable = new PersistenceConfig(false, false, false, List.of(), List.of(), true,
            PersistenceConfig.EMPTY.tableShape());

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, PersistenceFlags.of(true, true, true),
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), restorable)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    /**
     * Creates entity metadata in SINGLE DTO mode (one unified
     * {@code {Entity}Dto} acting as both request and response) with
     * a RECORD source kind, so generators that branch on the
     * typology can be exercised against the unified-DTO shape.
     *
     * @param  ops the CRUD operations
     * @return     the SINGLE-mode metadata
     */
    static EntityMetadata singleMetadata(final CrudOperationSet ops) {

        final DtoTypology typology = DtoTypology.single(ClassName.get(DTO_PACKAGE, ENTITY_NAME + "Dto"), DOMAIN_TYPE,
            DTO_MAPPER_TYPE, ENTITY_MAPPER_TYPE);
        return typologyMetadata(ops, SourceKind.RECORD, typology, List.of(), PersistenceFlags.NONE);
    }

    /**
     * Creates entity metadata whose rows are owned through an {@code owner} property, combined with a custom
     * {@link DtoContext}, so a generator that branches on ownership and on the DTO context can be exercised.
     *
     * @param  ops     the CRUD operations
     * @param  context the DTO context to embed in the metadata
     * @return         the owned metadata with both
     */
    static EntityMetadata ownedMetadataWithOpsAndDtoContext(final CrudOperationSet ops, final DtoContext context) {

        final PersistenceFlags owned = PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, List.of(), true, "", ""));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, owned, new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""),
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    /**
     * Creates entity metadata whose rows are confined to the current tenant, combined with a custom
     * {@link DtoContext}, so a generator that branches on the tenant scope and on the DTO context can be exercised.
     *
     * @param  ops      the CRUD operations
     * @param  context  the DTO context to embed in the metadata
     * @param  strategy the tenant isolation strategy
     * @return          the tenant-scoped metadata with both
     */
    static EntityMetadata tenantScopedMetadataWithOpsAndDtoContext(
        final CrudOperationSet ops, final DtoContext context, final TenantStrategyKind strategy) {

        final PersistenceFlags tenantScoped
            = new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none());
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, SourceKind.RECORD, tenantScoped,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), PersistenceConfig.EMPTY)
            .dtoContext(context)
            .propertyCatalog(List.of(), List.of())
            .build();
    }

    private static EntityMetadata typologyMetadata(
        final CrudOperationSet ops, final SourceKind sourceKind, final DtoTypology typology,
        final List<PropertyDescriptor> properties, final PersistenceFlags flags) {

        return typologyBuilder(ops, sourceKind, typology, properties, flags).build();
    }

    private static EntityMetadataBuilder typologyBuilder(
        final CrudOperationSet ops, final SourceKind sourceKind, final DtoTypology typology,
        final List<PropertyDescriptor> properties, final PersistenceFlags flags) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, sourceKind, flags, new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of());
    }

    private static EntityMetadataBuilder baseMetadataBuilder(final CrudOperationSet ops, final SourceKind sourceKind) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_CLASS_NAME))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(ops, REST_PATH)
            .persistence(TABLE_NAME, sourceKind, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), PersistenceConfig.EMPTY);
    }

    /**
     * Creates entity metadata with a custom base type (interface).
     *
     * @param  ops          the CRUD operations
     * @param  baseTypeName the simple name of the base interface
     * @return              the metadata with base type
     */
    static EntityMetadata metadataWithBaseInterface(final CrudOperationSet ops, final String baseTypeName) {

        return baseMetadataBuilder(ops, SourceKind.RECORD)
            .baseTypeInfo(new BaseTypeInfo(ClassName.get(PACKAGE_NAME, baseTypeName), true, List.of()))
            .build();
    }

    /**
     * Creates entity metadata with a custom base type (interface) and a
     * custom {@link DtoContext}, for controller-generator tests where the
     * OpenAPI weave stands down and the controller must emit its own
     * write-handler overrides.
     *
     * @param  ops          the CRUD operations
     * @param  baseTypeName the simple name of the base interface
     * @param  context      the DTO context to embed in the metadata
     * @return              the metadata with base type and DTO context
     */
    static EntityMetadata metadataWithBaseInterfaceAndDtoContext(
        final CrudOperationSet ops, final String baseTypeName, final DtoContext context) {

        return baseMetadataBuilder(ops, SourceKind.RECORD)
            .baseTypeInfo(new BaseTypeInfo(ClassName.get(PACKAGE_NAME, baseTypeName), true, List.of()))
            .dtoContext(context)
            .build();
    }

    /**
     * Creates entity metadata with a custom base type (abstract
     * class).
     *
     * @param  ops          the CRUD operations
     * @param  baseTypeName the simple name of the base class
     * @return              the metadata with base type
     */
    static EntityMetadata metadataWithBaseClass(final CrudOperationSet ops, final String baseTypeName) {

        return baseMetadataBuilder(ops, SourceKind.RECORD)
            .baseTypeInfo(new BaseTypeInfo(ClassName.get(PACKAGE_NAME, baseTypeName), false, List.of()))
            .build();
    }

    /**
     * Creates entity metadata with a custom base type (interface)
     * and custom dependencies.
     *
     * @param  ops                the CRUD operations
     * @param  baseTypeName       the simple name of the base
     *                            interface
     * @param  customDependencies the custom dependencies
     * @return                    the metadata with custom
     *                            dependencies
     */
    static EntityMetadata metadataWithCustomDependencies(
        final CrudOperationSet ops, final String baseTypeName, final List<CustomDependency> customDependencies) {

        return baseMetadataBuilder(ops, SourceKind.RECORD)
            .baseTypeInfo(new BaseTypeInfo(ClassName.get(PACKAGE_NAME, baseTypeName), true, customDependencies))
            .build();
    }

    /**
     * Creates a ManyToOne relationship property with the given
     * feature flag.
     *
     * @param  fieldName the relationship field name
     * @param  find      whether FIND is enabled
     * @return           the property descriptor
     */
    static PropertyDescriptor manyToOneProperty(final String fieldName, final boolean find) {

        final RelationshipDescriptor rel = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, TARGET_ENTITY, TARGET_SOURCE),
            new RelationshipMapping(false, "", fieldName, false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(find, false, false, false, false, false, true));
        return new PropertyDescriptor(fieldName, TARGET_ENTITY, List.of(), false, false, false, rel);
    }
}
