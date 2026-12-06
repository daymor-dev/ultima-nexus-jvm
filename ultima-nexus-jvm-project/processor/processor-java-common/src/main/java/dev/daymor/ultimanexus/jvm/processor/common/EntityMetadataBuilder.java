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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;

/**
 * Fluent builder for {@link EntityMetadata}. Accepts the
 * sub-records that compose the final metadata. Convenience
 * overloads are provided for the scalar attributes of each
 * sub-record so callers don't need to assemble them by hand.
 *
 * {@snippet :
 *
 * EntityMetadata meta = EntityMetadata.builder()
 *     .naming("com.example", "Company", ClassName.get("com.example", "Company"),
 *         ClassName.get("com.example", "CompanyEntity"))
 *     .idTypeInfo(ClassName.get("java.util", "UUID"), ClassName.get("java.util", "UUID"))
 *     .build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.AvoidFieldNameMatchingMethodName", "PMD.CouplingBetweenObjects", "PMD.TooManyMethods"
})
public final class EntityMetadataBuilder {

    /** The class-naming identity block. */
    @Nullable
    private ClassNaming naming;

    /** The ID type info (primitive + boxed forms). */
    @Nullable
    private IdTypeInfo idTypeInfo;

    /** The property catalog (properties + embeddables). */
    private PropertyCatalog propertyCatalog = new PropertyCatalog(List.of(), List.of());

    /** The CRUD / REST API info. */
    private CrudApiInfo api = new CrudApiInfo(CrudOperationSet.all(), "");

    /** The physical-persistence info. */
    private PersistenceInfo persistence = new PersistenceInfo("", SourceKind.RECORD, PersistenceFlags.NONE,
        InheritanceInfo.NONE, PersistenceConfig.EMPTY);

    /** The base-type + inheritance-parent hierarchy block. */
    private TypeHierarchy typeHierarchy = TypeHierarchy.NONE;

    /** The resolved DTO topology and naming context. */
    private DtoContext dtoContext = DtoContext.DEFAULT;

    /** The input/output adapters the generated stack carries. */
    private AdapterPlan adapterPlan = AdapterPlan.DEFAULT;

    /** The single-field business key, or {@link BusinessKeyField#NONE} when absent. */
    private BusinessKeyField businessKey = BusinessKeyField.NONE;

    /** The business actions, or {@link ActionCatalog#NONE} when absent. */
    private ActionCatalog actions = ActionCatalog.NONE;

    /** The lifecycle state machine, or {@link StateMachineDescriptor#NONE} when absent. */
    private StateMachineDescriptor stateMachine = StateMachineDescriptor.NONE;

    EntityMetadataBuilder() {}

    /**
     * Sets the naming identity from its four scalar
     * attributes, defaulting the per-layer typology to
     * {@link DtoTypology#SAME} (mode NONE — all boundary types
     * collapse to the entity type).
     *
     * @param  packageName      the package name
     * @param  entitySimpleName the entity simple name
     * @param  sourceTypeName   the source type class name
     * @param  entityTypeName   the entity type class name
     * @return                  this builder
     */
    public EntityMetadataBuilder naming(
        final String packageName, final String entitySimpleName, final ClassName sourceTypeName,
        final ClassName entityTypeName) {

        return naming(packageName, entitySimpleName, sourceTypeName, entityTypeName, DtoTypology.SAME);
    }

    /**
     * Sets the naming identity from its four scalar
     * attributes plus an explicit per-layer typology.
     *
     * @param  packageName      the package name
     * @param  entitySimpleName the entity simple name
     * @param  sourceTypeName   the source type class name
     * @param  entityTypeName   the entity type class name
     * @param  dtoTypology      the per-layer type bundle
     * @return                  this builder
     */
    public EntityMetadataBuilder naming(
        final String packageName, final String entitySimpleName, final ClassName sourceTypeName,
        final ClassName entityTypeName, final DtoTypology dtoTypology) {

        naming = new ClassNaming(packageName, entitySimpleName, sourceTypeName, entityTypeName, dtoTypology);
        return this;
    }

    /**
     * Sets the ID type info.
     *
     * @param  value the ID type info
     * @return       this builder
     */
    public EntityMetadataBuilder idTypeInfo(final IdTypeInfo value) {

        idTypeInfo = value;
        return this;
    }

    /**
     * Sets the ID type info from its two scalar types.
     *
     * @param  idType      the ID type (may be primitive)
     * @param  boxedIdType the boxed ID type
     * @return             this builder
     */
    public EntityMetadataBuilder idTypeInfo(final TypeName idType, final TypeName boxedIdType) {

        idTypeInfo = new IdTypeInfo(idType, boxedIdType);
        return this;
    }

    /**
     * Sets the property catalog.
     *
     * @param  value the property catalog
     * @return       this builder
     */
    public EntityMetadataBuilder propertyCatalog(final PropertyCatalog value) {

        propertyCatalog = value;
        return this;
    }

    /**
     * Sets the property catalog from its scalar parts.
     *
     * @param  properties      the property descriptors
     * @param  embeddableTypes the embeddable types
     * @return                 this builder
     */
    public EntityMetadataBuilder propertyCatalog(
        final List<PropertyDescriptor> properties, final List<EmbeddableTypeInfo> embeddableTypes) {

        propertyCatalog = new PropertyCatalog(properties, embeddableTypes);
        return this;
    }

    /**
     * Sets the CRUD API info.
     *
     * @param  value the CRUD API info
     * @return       this builder
     */
    public EntityMetadataBuilder api(final CrudApiInfo value) {

        api = value;
        return this;
    }

    /**
     * Sets the CRUD API info from its scalar parts.
     *
     * @param  operations the CRUD operations
     * @param  restPath   the REST path
     * @return            this builder
     */
    public EntityMetadataBuilder api(final CrudOperationSet operations, final String restPath) {

        api = new CrudApiInfo(operations, restPath);
        return this;
    }

    /**
     * Sets the CRUD API info from its scalar parts including the
     * resolved PATCH-surface configuration.
     *
     * @param  operations the CRUD operations
     * @param  restPath   the REST path
     * @param  patch      the PATCH-surface configuration
     * @return            this builder
     */
    public EntityMetadataBuilder api(final CrudOperationSet operations, final String restPath, final PatchInfo patch) {

        api = new CrudApiInfo(operations, restPath, patch);
        return this;
    }

    /**
     * Sets the CRUD API info from its scalar parts including the
     * resolved PATCH-surface configuration and the per-entity
     * OpenAPI metadata.
     *
     * @param  operations the CRUD operations
     * @param  restPath   the REST path
     * @param  patch      the PATCH-surface configuration
     * @param  apiMeta    the per-entity OpenAPI metadata
     * @return            this builder
     */
    public EntityMetadataBuilder api(
        final CrudOperationSet operations, final String restPath, final PatchInfo patch, final ApiMetaConfig apiMeta) {

        api = new CrudApiInfo(operations, restPath, patch, apiMeta);
        return this;
    }

    /**
     * Sets the CRUD API info from its scalar parts including the
     * resolved PATCH-surface configuration, the per-entity OpenAPI
     * metadata, and the per-entity rate-limit policy.
     *
     * @param  operations the CRUD operations
     * @param  restPath   the REST path
     * @param  patch      the PATCH-surface configuration
     * @param  apiMeta    the per-entity OpenAPI metadata
     * @param  rateLimit  the per-entity rate-limit policy
     * @return            this builder
     */
    public EntityMetadataBuilder api(
        final CrudOperationSet operations, final String restPath, final PatchInfo patch, final ApiMetaConfig apiMeta,
        final RateLimitConfig rateLimit) {

        api = new CrudApiInfo(operations, restPath, patch, apiMeta, rateLimit, FeatureFlagConfig.absent());
        return this;
    }

    /**
     * Sets the CRUD API info from its scalar parts including the
     * per-entity feature-flag gate.
     *
     * @param  operations  the CRUD operations
     * @param  restPath    the REST path
     * @param  patch       the PATCH-surface configuration
     * @param  apiMeta     the per-entity OpenAPI metadata
     * @param  rateLimit   the per-entity rate-limit policy
     * @param  featureFlag the per-entity feature-flag gate
     * @return             this builder
     */
    public EntityMetadataBuilder api(
        final CrudOperationSet operations, final String restPath, final PatchInfo patch, final ApiMetaConfig apiMeta,
        final RateLimitConfig rateLimit, final FeatureFlagConfig featureFlag) {

        api = new CrudApiInfo(operations, restPath, patch, apiMeta, rateLimit, featureFlag);
        return this;
    }

    /**
     * Sets the persistence info.
     *
     * @param  value the persistence info
     * @return       this builder
     */
    public EntityMetadataBuilder persistence(final PersistenceInfo value) {

        persistence = value;
        return this;
    }

    /**
     * Sets the persistence info from its scalar parts.
     *
     * @param  tableName   the table name
     * @param  sourceKind  the source kind
     * @param  flags       the persistence flags
     * @param  inheritance the inheritance info
     * @param  config      the backend runtime-tuning config
     *                     (use {@link PersistenceConfig#EMPTY}
     *                     when no {@code @Persistence} knobs
     *                     are set)
     * @return             this builder
     */
    public EntityMetadataBuilder persistence(
        final String tableName, final SourceKind sourceKind, final PersistenceFlags flags,
        final InheritanceInfo inheritance, final PersistenceConfig config) {

        persistence = new PersistenceInfo(tableName, sourceKind, flags, inheritance, config);
        return this;
    }

    /**
     * Sets the base-type info, preserving any previously-set
     * inheritance parent.
     *
     * @param  value the base-type info
     * @return       this builder
     */
    public EntityMetadataBuilder baseTypeInfo(final BaseTypeInfo value) {

        typeHierarchy = new TypeHierarchy(value, typeHierarchy.parent());
        return this;
    }

    /**
     * Sets the inheritance parent link, preserving any
     * previously-set base type.
     *
     * @param  value the parent link, or {@code null}
     * @return       this builder
     */
    public EntityMetadataBuilder parent(@Nullable final ParentLink value) {

        typeHierarchy = new TypeHierarchy(typeHierarchy.baseTypeInfo(), value);
        return this;
    }

    /**
     * Sets the resolved DTO topology and naming context.
     *
     * @param  value the DTO context
     * @return       this builder
     */
    public EntityMetadataBuilder dtoContext(final DtoContext value) {

        dtoContext = value;
        return this;
    }

    /**
     * Sets the input/output adapters the generated stack carries.
     *
     * @param  value the adapter plan
     * @return       this builder
     */
    public EntityMetadataBuilder adapterPlan(final AdapterPlan value) {

        adapterPlan = value;
        return this;
    }

    /**
     * Sets the single-field business key gating the generated
     * {@code findBy<BusinessKey>} lookup surface.
     *
     * @param  value the business-key field, or
     *               {@link BusinessKeyField#NONE} when absent
     * @return       this builder
     */
    public EntityMetadataBuilder businessKey(final BusinessKeyField value) {

        businessKey = value;
        return this;
    }

    /**
     * Sets the business actions gating the generated action-endpoint
     * surface.
     *
     * @param  value the action catalog, or {@link ActionCatalog#NONE}
     *               when absent
     * @return       this builder
     */
    public EntityMetadataBuilder actions(final ActionCatalog value) {

        actions = value;
        return this;
    }

    /**
     * Sets the lifecycle state machine gating the generated
     * guarded-transition surface.
     *
     * @param  value the state machine, or
     *               {@link StateMachineDescriptor#NONE} when absent
     * @return       this builder
     */
    public EntityMetadataBuilder stateMachine(final StateMachineDescriptor value) {

        stateMachine = value;
        return this;
    }

    /**
     * Builds the {@link EntityMetadata} instance.
     *
     * @return the constructed metadata
     */
    public EntityMetadata build() {

        if (naming == null || idTypeInfo == null) {

            throw new IllegalStateException("naming and idTypeInfo are required");
        }
        return new EntityMetadata(naming, idTypeInfo, propertyCatalog, api, persistence, typeHierarchy, dtoContext,
            adapterPlan, businessKey, actions, stateMachine);
    }
}
