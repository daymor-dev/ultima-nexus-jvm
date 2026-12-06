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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * The showcase entity the gRPC generator tests render.
 *
 * <p>
 * Shared so the contract tests and the service tests describe the same
 * entity: a difference between the two fixtures would let the
 * {@code .proto} and the implementation drift without a test noticing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GrpcFixtures {

    /** Source package of the showcase entity. */
    static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    static final String ENTITY_NAME = "Order";

    /** The scalar field name of the showcase entity. */
    static final String SCALAR_FIELD = "reference";

    /** The relationship field name of the showcase entity. */
    static final String RELATION_FIELD = "customer";

    /** The simple name of the related entity. */
    static final String TARGET_NAME = "Customer";

    /** Suffix distinguishing a generated entity from the source record. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Suffix of the generated DTO mapper. */
    private static final String DTO_MAPPER_SUFFIX = "DtoMapper";

    /** Suffix of the generated entity mapper. */
    private static final String ENTITY_MAPPER_SUFFIX = "EntityMapper";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The REST path the entity is also exposed at. */
    private static final String REST_PATH = "/orders";

    /** The base table the entity persists to. */
    private static final String TABLE_BASE = "orders";

    /** The inheritance strategy the showcase entity uses. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The discriminator column of the showcase entity. */
    private static final String DISCRIMINATOR = "dtype";

    private GrpcFixtures() {

        // Not instantiable
    }

    /**
     * Returns a plain string property of the showcase entity.
     *
     * @return the scalar property.
     */
    static PropertyDescriptor scalarProperty() {

        return new PropertyDescriptor(SCALAR_FIELD, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    /**
     * Returns a property of the given type carrying no relationship.
     *
     * @param  fieldName the property name.
     * @param  type      the property type.
     * @return           the scalar property.
     */
    static PropertyDescriptor propertyOf(final String fieldName, final ClassName type) {

        return new PropertyDescriptor(fieldName, type, List.of(), false, false, false, null);
    }

    /**
     * Returns a relationship property of the showcase entity.
     *
     * @param  type     the relationship cardinality.
     * @param  mappedBy the back-reference field, or empty when the
     *                  relationship is unidirectional.
     * @return          the relationship property.
     */
    static PropertyDescriptor relationshipProperty(final RelationshipDescriptor.Type type, final String mappedBy) {

        final ClassName target = ClassName.get(PACKAGE_NAME, TARGET_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, "", false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        return new PropertyDescriptor(RELATION_FIELD, target, List.of(), false, false, false, relationship);
    }

    /**
     * Returns a plan publishing every gRPC procedure.
     *
     * @return the adapter plan.
     */
    static AdapterPlan fullPlan() {

        return planOf(new GrpcDirective("", "", EnumSet.noneOf(GrpcOperation.class)));
    }

    /**
     * Returns a plan carrying the given gRPC directive.
     *
     * @param  directive the neutral reading of {@code @ExposeGrpc}.
     * @return           the adapter plan.
     */
    static AdapterPlan planOf(final GrpcDirective directive) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRPC), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            null, directive);
    }

    /**
     * Returns a plan publishing every gRPC procedure over a reactive
     * stack.
     *
     * <p>
     * R2DBC is what makes the stack reactive, so the services the
     * procedures drive answer with a publisher rather than a value.
     * </p>
     *
     * @return the adapter plan.
     */
    static AdapterPlan reactivePlan() {

        return reactivePlanOf(new GrpcDirective("", "", EnumSet.noneOf(GrpcOperation.class)));
    }

    /**
     * Returns a reactive plan carrying the given gRPC directive.
     *
     * @param  directive the neutral reading of {@code @ExposeGrpc}.
     * @return           the adapter plan.
     */
    static AdapterPlan reactivePlanOf(final GrpcDirective directive) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRPC), EnumSet.of(OutputAdapterKind.R2DBC),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            null, directive);
    }

    /**
     * Returns the showcase entity's metadata.
     *
     * @param  adapterPlan the entity's adapter plan.
     * @param  properties  the entity's properties.
     * @return             the entity metadata.
     */
    static EntityMetadata metadata(final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties) {

        return build(adapterPlan, properties, SecurityConfig.disabled(), PersistenceFlags.NONE, DtoTypology.SAME,
            DtoConfig.DEFAULT);
    }

    /**
     * Returns the showcase entity's metadata declaring the given DTO topology.
     *
     * @param  adapterPlan the entity's adapter plan.
     * @param  properties  the entity's properties.
     * @param  typology    the resolved per-layer types of the topology.
     * @param  dtoConfig   the resolved {@code @GenerateDto} configuration.
     * @return             the entity metadata.
     */
    static EntityMetadata topology(
        final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties, final DtoTypology typology,
        final DtoConfig dtoConfig) {

        return build(adapterPlan, properties, SecurityConfig.disabled(), PersistenceFlags.NONE, typology, dtoConfig);
    }

    /**
     * Returns the {@code SINGLE} topology: one unified {@code OrderDto}.
     *
     * @return the typology.
     */
    static DtoTypology singleTypology() {

        return DtoTypology.single(ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Dto"), sourceType(),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + DTO_MAPPER_SUFFIX),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_MAPPER_SUFFIX));
    }

    /**
     * Returns the {@code SPLIT} topology: {@code OrderRequest} and
     * {@code OrderResponse}.
     *
     * @return the typology.
     */
    static DtoTypology splitTypology() {

        return DtoTypology.split(ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Request"),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Response"), null, sourceType(),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + DTO_MAPPER_SUFFIX),
            ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_MAPPER_SUFFIX));
    }

    /**
     * Returns the source record type, which is also the domain model of a
     * DTO topology.
     *
     * @return the source type.
     */
    static ClassName sourceType() {

        return ClassName.get(PACKAGE_NAME, ENTITY_NAME);
    }

    /**
     * Returns the showcase entity's metadata carrying the given security and
     * persistence declarations.
     *
     * @param  adapterPlan the entity's adapter plan.
     * @param  security    the entity's resolved {@code @Secured} declaration.
     * @param  flags       the entity's persistence flags, carrying any
     *                     {@code @OwnedBy} declaration.
     * @return             the entity metadata.
     */
    static EntityMetadata secured(
        final AdapterPlan adapterPlan, final SecurityConfig security, final PersistenceFlags flags) {

        return build(adapterPlan, List.of(), security, flags, DtoTypology.SAME, DtoConfig.DEFAULT);
    }

    /**
     * Returns the showcase entity's metadata with a generated DTO, whose
     * domain model the use-case service then works on.
     *
     * @param  adapterPlan the entity's adapter plan.
     * @return             the entity metadata.
     */
    static EntityMetadata withGeneratedDto(final AdapterPlan adapterPlan) {

        return build(adapterPlan, List.of(), SecurityConfig.disabled(), PersistenceFlags.NONE, singleTypology(),
            DtoConfig.DEFAULT);
    }

    /**
     * Returns the showcase entity's metadata declaring the given business key.
     *
     * @param  adapterPlan the entity's adapter plan.
     * @param  properties  the entity's properties, which include the key's.
     * @param  key         the declared business key.
     * @param  typology    the resolved per-layer types of the topology.
     * @return             the entity metadata.
     */
    static EntityMetadata keyed(
        final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties, final BusinessKeyField key,
        final DtoTypology typology) {

        return build(adapterPlan, properties, SecurityConfig.disabled(), PersistenceFlags.NONE, typology,
            DtoConfig.DEFAULT, key);
    }

    private static EntityMetadata build(
        final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties, final SecurityConfig security,
        final PersistenceFlags flags, final DtoTypology typology, final DtoConfig dtoConfig) {

        return build(adapterPlan, properties, security, flags, typology, dtoConfig, BusinessKeyField.NONE);
    }

    private static EntityMetadata build(
        final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties, final SecurityConfig security,
        final PersistenceFlags flags, final DtoTypology typology, final DtoConfig dtoConfig,
        final BusinessKeyField key) {

        final DtoContext defaults = DtoContext.DEFAULT;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY)
            .dtoContext(new DtoContext(dtoConfig, defaults.naming(), security, defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .adapterPlan(adapterPlan)
            .businessKey(key)
            .build();
    }
}
