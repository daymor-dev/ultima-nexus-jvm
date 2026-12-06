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
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

/**
 * Metadata describing a domain entity resolved during annotation
 * processing, used as input for all code generators.
 *
 * <p>
 * Cohesive sub-records group related concerns:
 * </p>
 * <ul>
 * <li>{@link ClassNaming} — target package and class names;</li>
 * <li>{@link IdTypeInfo} — ID type (primitive-friendly + boxed);</li>
 * <li>{@link PropertyCatalog} — entity properties and referenced
 * embeddables;</li>
 * <li>{@link CrudApiInfo} — CRUD operations and REST path;</li>
 * <li>{@link PersistenceInfo} — table, source kind, persistence
 * flags and inheritance;</li>
 * <li>{@link TypeHierarchy} — optional user-supplied base type and
 * inheritance parent linkage;</li>
 * <li>{@link DtoContext} — resolved DTO topology and naming
 * configuration.</li>
 * </ul>
 *
 * <p>
 * Individual accessors for every legacy scalar attribute are
 * retained as convenience delegates.
 * </p>
 *
 * {@snippet :
 *
 * EntityMetadata meta = new EntityMetadata(
 *     new ClassNaming("com.example", "Company", ClassName.get("com.example", "Company"),
 *         ClassName.get("com.example", "CompanyEntity"), DtoTypology.SAME),
 *     new IdTypeInfo(ClassName.get("java.util", "UUID"), ClassName.get("java.util", "UUID")),
 *     new PropertyCatalog(List.of(), List.of()), new CrudApiInfo(CrudOperationSet.all(), "/companies"),
 *     new PersistenceInfo("company", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
 *         PersistenceConfig.EMPTY),
 *     TypeHierarchy.NONE, DtoContext.DEFAULT, AdapterPlan.DEFAULT);
 *
 * String path = meta.restPath(); // "/companies"
 * }
 *
 * @param  naming          identity of the source type and
 *                         generated entity
 * @param  idTypeInfo      identifier type (both primitive and
 *                         boxed forms)
 * @param  propertyCatalog extracted entity properties and
 *                         embeddable types
 * @param  api             the CRUD operations and REST path
 * @param  persistence     physical-persistence configuration
 * @param  typeHierarchy   the user-supplied base type and
 *                         inheritance parent link (see
 *                         {@link TypeHierarchy#NONE} when absent)
 * @param  dtoContext      the resolved DTO topology and naming
 *                         configuration
 * @param  adapterPlan     the input/output adapters the generated
 *                         stack carries (REST + JPA by default)
 * @param  businessKey     the single-field business key gating the
 *                         {@code findBy<BusinessKey>} surface, or
 *                         {@link BusinessKeyField#NONE} when absent
 * @param  actions         the business actions gating the generated
 *                         action-endpoint surface, or
 *                         {@link ActionCatalog#NONE} when absent
 * @param  stateMachine    the lifecycle state machine gating the
 *                         generated guarded-transition surface, or
 *                         {@link StateMachineDescriptor#NONE} when absent
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@SuppressWarnings({
    "checkstyle:MethodCount", "checkstyle:RecordComponentNumber", "checkstyle:ParameterNumber",
    "PMD.CouplingBetweenObjects", "PMD.ExcessivePublicCount"
})
public record EntityMetadata(
    ClassNaming naming, IdTypeInfo idTypeInfo, PropertyCatalog propertyCatalog, CrudApiInfo api,
    PersistenceInfo persistence, TypeHierarchy typeHierarchy, DtoContext dtoContext, AdapterPlan adapterPlan,
    BusinessKeyField businessKey, ActionCatalog actions, StateMachineDescriptor stateMachine) {

    /**
     * Canonical names of the collection interfaces whose mapping owns a
     * separate table an unmapped soft-delete indicator would cascade to.
     * {@link java.util.Map} is intentionally absent — a map-valued
     * persistent field is a single column, not a collection table.
     */
    private static final Set<String> COLLECTION_RAW_TYPES = Set.of("java.util.List", "java.util.Set",
        "java.util.Collection", "java.util.SortedSet", "java.util.NavigableSet");

    /**
     * Compact constructor defaulting a {@code null} business key to the
     * {@link BusinessKeyField#NONE} sentinel, a {@code null} action catalog
     * to {@link ActionCatalog#NONE}, and a {@code null} state machine to
     * {@link StateMachineDescriptor#NONE} so existing call sites that omit
     * them stay valid.
     *
     * @param naming          the class naming.
     * @param idTypeInfo      the id type info.
     * @param propertyCatalog the property catalog.
     * @param api             the CRUD API info.
     * @param persistence     the persistence info.
     * @param typeHierarchy   the type hierarchy.
     * @param dtoContext      the DTO context.
     * @param adapterPlan     the adapter plan.
     * @param businessKey     the single-field business key, or
     *                        {@code null} for {@link BusinessKeyField#NONE}.
     * @param actions         the business actions, or {@code null} for
     *                        {@link ActionCatalog#NONE}.
     * @param stateMachine    the lifecycle state machine, or {@code null}
     *                        for {@link StateMachineDescriptor#NONE}.
     */
    public EntityMetadata {

        if (businessKey == null) {

            businessKey = BusinessKeyField.NONE;
        }

        if (actions == null) {

            actions = ActionCatalog.NONE;
        }

        if (stateMachine == null) {

            stateMachine = StateMachineDescriptor.NONE;
        }
    }

    /**
     * Convenience constructor for an entity with a business key and
     * business actions but no lifecycle state machine — equivalent to
     * passing {@link StateMachineDescriptor#NONE}.
     *
     * @param naming          the class naming.
     * @param idTypeInfo      the id type info.
     * @param propertyCatalog the property catalog.
     * @param api             the CRUD API info.
     * @param persistence     the persistence info.
     * @param typeHierarchy   the type hierarchy.
     * @param dtoContext      the DTO context.
     * @param adapterPlan     the adapter plan.
     * @param businessKey     the single-field business key.
     * @param actions         the business actions.
     */
    @SuppressWarnings("PMD.ExcessiveParameterList")
    public EntityMetadata(
        final ClassNaming naming, final IdTypeInfo idTypeInfo, final PropertyCatalog propertyCatalog,
        final CrudApiInfo api, final PersistenceInfo persistence, final TypeHierarchy typeHierarchy,
        final DtoContext dtoContext, final AdapterPlan adapterPlan, final BusinessKeyField businessKey,
        final ActionCatalog actions) {

        this(naming, idTypeInfo, propertyCatalog, api, persistence, typeHierarchy, dtoContext, adapterPlan, businessKey,
            actions, StateMachineDescriptor.NONE);
    }

    /**
     * Convenience constructor for an entity with no single-field business
     * key and no business actions — equivalent to passing
     * {@link BusinessKeyField#NONE} and {@link ActionCatalog#NONE}.
     *
     * @param naming          the class naming.
     * @param idTypeInfo      the id type info.
     * @param propertyCatalog the property catalog.
     * @param api             the CRUD API info.
     * @param persistence     the persistence info.
     * @param typeHierarchy   the type hierarchy.
     * @param dtoContext      the DTO context.
     * @param adapterPlan     the adapter plan.
     */
    public EntityMetadata(
        final ClassNaming naming, final IdTypeInfo idTypeInfo, final PropertyCatalog propertyCatalog,
        final CrudApiInfo api, final PersistenceInfo persistence, final TypeHierarchy typeHierarchy,
        final DtoContext dtoContext, final AdapterPlan adapterPlan) {

        this(naming, idTypeInfo, propertyCatalog, api, persistence, typeHierarchy, dtoContext, adapterPlan,
            BusinessKeyField.NONE, ActionCatalog.NONE);
    }

    /**
     * Convenience constructor for an entity with a business key but no
     * business actions — equivalent to passing {@link ActionCatalog#NONE}.
     *
     * @param naming          the class naming.
     * @param idTypeInfo      the id type info.
     * @param propertyCatalog the property catalog.
     * @param api             the CRUD API info.
     * @param persistence     the persistence info.
     * @param typeHierarchy   the type hierarchy.
     * @param dtoContext      the DTO context.
     * @param adapterPlan     the adapter plan.
     * @param businessKey     the single-field business key.
     */
    public EntityMetadata(
        final ClassNaming naming, final IdTypeInfo idTypeInfo, final PropertyCatalog propertyCatalog,
        final CrudApiInfo api, final PersistenceInfo persistence, final TypeHierarchy typeHierarchy,
        final DtoContext dtoContext, final AdapterPlan adapterPlan, final BusinessKeyField businessKey) {

        this(naming, idTypeInfo, propertyCatalog, api, persistence, typeHierarchy, dtoContext, adapterPlan, businessKey,
            ActionCatalog.NONE);
    }

    /**
     * Returns the target package of the generated classes.
     *
     * @return the package name
     */
    public String packageName() {

        return naming.packageName();
    }

    /**
     * Returns the simple name of the source type.
     *
     * @return the entity simple name
     */
    public String entitySimpleName() {

        return naming.entitySimpleName();
    }

    /**
     * Returns the source type's class name.
     *
     * @return the source type class name
     */
    public ClassName sourceTypeName() {

        return naming.sourceTypeName();
    }

    /**
     * Returns the generated entity's class name.
     *
     * @return the entity type class name
     */
    public ClassName entityTypeName() {

        return naming.entityTypeName();
    }

    /**
     * Resolves the HTTP body types for the controller boundary —
     * request, response, and optional patch-request — honouring
     * the entity's {@link DtoTypology}. In NONE mode all three
     * resolve to the entity; in SINGLE mode the unified DTO acts
     * as both request and response (no patch slot); in SPLIT mode
     * the three records are distinct.
     *
     * @return the body-type bundle
     */
    public BodyTypes bodyTypes() {

        final DtoTypology typology = naming.dtoTypology();
        return new BodyTypes(typology.requestTypeOr(naming.entityTypeName()),
            typology.responseTypeOr(naming.entityTypeName()), typology.patchRequestType());
    }

    /**
     * Returns the entity identifier type.
     *
     * @return the ID type (may be primitive)
     */
    public TypeName idType() {

        return idTypeInfo.type();
    }

    /**
     * Returns the entity identifier type in its boxed form.
     *
     * @return the boxed ID type
     */
    public TypeName boxedIdType() {

        return idTypeInfo.boxedType();
    }

    /**
     * Returns the identifier type the JPA entity's {@code @EmbeddedId} and
     * the Spring Data repository use. Equals {@link #boxedIdType()} for an
     * ordinary or composite-key entity; for a strongly-typed id it is the
     * {@code @EmbeddedId} wrapper while {@code boxedIdType()} is the flat
     * wire-facing type.
     *
     * @return the persistence ID type
     */
    public TypeName persistenceIdType() {

        return idTypeInfo.persistenceType();
    }

    /**
     * Returns the strongly-typed id bridge descriptor used by the
     * generated {@code {Entity}EntityMapper} to convert between the
     * wire-facing id type and the {@code @EmbeddedId} wrapper, or
     * {@code null} when no bridge is required.
     *
     * @return the id bridge descriptor, or {@code null}
     */
    @Nullable
    public IdBridgeInfo idBridge() {

        return idTypeInfo.idBridge();
    }

    /**
     * Returns whether the identifier is supplied by the caller on create
     * (composite keys) rather than generated server-side.
     *
     * @return {@code true} for a user-supplied id (the generated service
     *         skips the create-requires-null-id guard)
     */
    public boolean userSuppliedId() {

        return idTypeInfo.userSuppliedId();
    }

    /**
     * Returns the entity's declared non-ID properties.
     *
     * @return the property descriptors
     */
    public List<PropertyDescriptor> properties() {

        return propertyCatalog.properties();
    }

    /**
     * Returns the enabled CRUD operations.
     *
     * @return the CRUD operation set
     */
    public CrudOperationSet operations() {

        return api.operations();
    }

    /**
     * Returns the resolved PATCH-surface configuration extracted
     * from {@code @Patch}, or {@link PatchInfo#defaults()} when
     * the annotation is absent.
     *
     * @return the patch configuration
     */
    public PatchInfo patch() {

        return api.patch();
    }

    /**
     * Returns the REST path.
     *
     * @return the REST path
     */
    public String restPath() {

        return api.restPath();
    }

    /**
     * Returns the per-entity OpenAPI metadata resolved from
     * {@code @ApiMeta}.
     *
     * @return the API metadata ({@link ApiMetaConfig#disabled()}
     *         when the annotation is absent)
     */
    public ApiMetaConfig apiMeta() {

        return api.apiMeta();
    }

    /**
     * Returns the per-entity rate-limit policy resolved from
     * {@code @RateLimit}.
     *
     * @return the rate-limit policy
     *         ({@link dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig#disabled()}
     *         when the annotation is absent)
     */
    public RateLimitConfig rateLimit() {

        return api.rateLimit();
    }

    /**
     * Returns the resolved per-entity feature-flag gate.
     *
     * @return the feature-flag gate
     *         ({@link dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig#absent()}
     *         when the annotation is absent)
     */
    public FeatureFlagConfig featureFlag() {

        return api.featureFlag();
    }

    /**
     * Returns the database table name.
     *
     * @return the table name
     */
    public String tableName() {

        return persistence.tableName();
    }

    /**
     * Returns the source-kind of the annotated type.
     *
     * @return the source kind
     */
    public SourceKind sourceKind() {

        return persistence.sourceKind();
    }

    /**
     * Returns the user-supplied base type, or {@code null} when
     * none was provided.
     *
     * @return the base type, or {@code null}
     */
    @Nullable
    public ClassName baseType() {

        return typeHierarchy.baseTypeInfo().type();
    }

    /**
     * Returns whether the base type is an interface (vs. a
     * class).
     *
     * @return {@code true} when the base type is an interface
     */
    public boolean baseTypeIsInterface() {

        return typeHierarchy.baseTypeInfo().isInterface();
    }

    /**
     * Returns the extra custom dependencies.
     *
     * @return the custom dependencies
     */
    public List<CustomDependency> customDependencies() {

        return typeHierarchy.baseTypeInfo().dependencies();
    }

    /**
     * Returns whether the entity uses optimistic locking.
     *
     * @return the versioned flag
     */
    public boolean versioned() {

        return persistence.flags().versioned();
    }

    /**
     * Returns whether auditing is enabled.
     *
     * @return the auditable flag
     */
    public boolean auditable() {

        return persistence.flags().auditable();
    }

    /**
     * Returns whether soft-delete is enabled.
     *
     * @return the soft-delete flag
     */
    public boolean softDelete() {

        return persistence.flags().softDelete();
    }

    /**
     * Returns whether the entity's soft-deleted rows can be restored.
     *
     * <p>
     * Restore is generated only when the entity both soft-deletes and is
     * declared {@code @Persistence(restorable = true)}: the former maps
     * an explicit {@code deleted} column (rather than Hibernate's
     * {@code @SoftDelete}) so the marker can be cleared, the latter opts
     * the restore operation in.
     * </p>
     *
     * @return {@code true} when the entity is both soft-delete and
     *         restorable
     */
    public boolean restorable() {

        return softDelete() && persistence.config().restorable();
    }

    /**
     * Returns whether the entity carries an explicit, mapped
     * {@code deleted} column (rather than the persistence provider's
     * unmapped soft-delete indicator).
     *
     * <p>
     * The mapped-column strategy is used when the entity soft-deletes and
     * either is restorable or owns a collection table — an
     * {@code @ElementCollection} scalar collection or an owning
     * many-to-many join. An unmapped soft-delete indicator cascades onto
     * those collection tables and breaks a multi-element clear, so the
     * entity instead maps a {@code deleted} column and marks its own root
     * row. Downstream generators (for example the action-bridge mapper)
     * read this to decide whether the domain type carries a
     * {@code deleted} property that must be treated as server-controlled.
     * </p>
     *
     * @return {@code true} when the entity maps an explicit
     *         {@code deleted} column
     */
    public boolean hasMappedDeletedColumn() {

        return softDelete() && (restorable() || ownsCollectionTable());
    }

    private boolean ownsCollectionTable() {

        for (final PropertyDescriptor property: properties()) {

            if (ownsCollectionTable(property)) {

                return true;
            }
        }
        return false;
    }

    private static boolean ownsCollectionTable(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null) {

            return isCollectionTyped(property.type());
        }
        return relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY && relationship.mappedBy().isEmpty();
    }

    private static boolean isCollectionTyped(final TypeName type) {

        return type instanceof final ParameterizedTypeName parameterized
            && COLLECTION_RAW_TYPES.contains(parameterized.rawType.canonicalName());
    }

    /**
     * Returns whether the entity has a single-field business key, gating
     * the generated {@code findBy<BusinessKey>} lookup surface.
     *
     * @return {@code true} when a single-field business key is present.
     */
    public boolean hasBusinessKey() {

        return businessKey.isPresent();
    }

    /**
     * Returns whether the entity declares any business actions, gating the
     * generated action-endpoint surface.
     *
     * @return {@code true} when at least one business action is present.
     */
    public boolean hasActions() {

        return !actions.isEmpty();
    }

    /**
     * Returns whether the entity declares a lifecycle state machine,
     * gating the generated guarded-transition surface.
     *
     * @return {@code true} when a state machine is present.
     */
    public boolean hasStateMachine() {

        return stateMachine.isPresent();
    }

    /**
     * Returns the operations the persistence layer (output port, repository and
     * store adapter) implements: the declared {@link #operations()}, plus the
     * write ports a state-machine transition needs.
     *
     * <p>
     * A state machine moves a row by loading and writing it back, so a read-only
     * entity still needs {@code SAVE} and {@code UPDATE_BY_ID} on its output
     * port. Routes, services and input ports keep using {@link #operations()}.
     * </p>
     *
     * @return the persistence-layer operations
     */
    public CrudOperationSet persistenceOperations() {

        if (hasStateMachine()) {

            return operations().withTransitionWrites();
        }
        return operations();
    }

    /**
     * Returns the resolved multi-tenancy capability for the entity.
     *
     * @return the tenant scope (never {@code null})
     */
    public TenantScope tenantScope() {

        return persistence.flags().tenantScope();
    }

    /**
     * Returns whether the entity is tenant-scoped.
     *
     * @return the tenant-scoped flag
     */
    public boolean tenantScoped() {

        return persistence.flags().tenantScoped();
    }

    /**
     * Returns the resolved row-ownership capability for the entity.
     *
     * @return the ownership configuration (never {@code null})
     */
    public OwnershipConfig ownership() {

        return persistence.flags().ownership();
    }

    /**
     * Returns whether the entity's rows belong to a subject.
     *
     * @return the owned flag
     */
    public boolean owned() {

        return persistence.flags().owned();
    }

    /**
     * Returns whether the persistence layer narrows the entity's rows to the current request, to the
     * caller or to the tenant.
     *
     * @return the request-scoped flag
     * @see    PersistenceFlags#requestScopedRows()
     */
    public boolean requestScopedRows() {

        return persistence.flags().requestScopedRows();
    }

    /**
     * Returns whether the owning property is a to-one relationship rather than
     * a scalar column.
     *
     * <p>
     * Decides which column the owner is compared against: a relationship lands
     * on its foreign key, a scalar on itself.
     * </p>
     *
     * @return the relationship flag, {@code false} when ownership is absent
     */
    public boolean ownerIsRelationship() {

        return OwnershipConfig.ownerIsRelationship(properties(), ownership().ownerProperty());
    }

    /**
     * Returns the column a relational backend compares the row's owner against.
     *
     * @return the owner column, empty when ownership is absent
     */
    public String ownerColumn() {

        return ownership().ownerColumn(ownerIsRelationship());
    }

    /**
     * Returns the column a relational backend compares the row's second subject against.
     *
     * @return the second-subject column, empty when {@code alsoReadableBy} is absent
     */
    public String partyColumn() {

        return ownership().partyColumn(OwnershipConfig.ownerIsRelationship(properties(), ownership().alsoReadableBy()));
    }

    /**
     * Returns the to-one relationship an entity declaring
     * {@code @OwnedThrough} inherits its ownership through.
     *
     * @return the relationship property, empty when the entity is not owned
     *         through a parent or the declared property names no relationship
     */
    public Optional<PropertyDescriptor> ownerParentReference() {

        final String through = ownership().through();

        if (through.isEmpty()) {

            return Optional.empty();
        }

        return properties().stream()
            .filter(property -> property.fieldName().equals(through))
            .filter(property -> property.isRelationship() && property.relationship() != null)
            .findFirst();
    }

    /**
     * Returns the unquoted foreign-key column holding the owned parent's
     * identifier.
     *
     * @return the column, empty when the entity is not owned through a parent
     */
    public String ownerParentColumn() {

        return ownerParentReference().map(ForeignKeyColumns::of).orElse("");
    }

    /**
     * Returns the owning to-one references that point at an entity owning its
     * rows through an owner of its own ({@code @OwnedBy}).
     *
     * <p>
     * A write stores such a reference by identifier alone, so the row it names
     * must be one the caller may read: a private row of another subject is
     * answered as a missing one. The reference an entity inherits its own
     * ownership through ({@code @OwnedThrough}) is excluded, because it asks
     * the stricter question of whether the caller may write the row it names.
     * </p>
     *
     * @return the references whose target must be readable, in declaration order
     */
    public List<PropertyDescriptor> ownedTargetReferences() {

        final String through = ownership().through();

        return properties().stream()
            .filter(property -> property.isRelationship() && property.relationship() != null)
            .filter(property -> property.relationship().isToOne() && property.relationship().mappedBy().isEmpty())
            .filter(property -> property.relationship().targetAccess().owned())
            .filter(property -> !property.fieldName().equals(through))
            .toList();
    }

    /**
     * Returns the to-one references that point at an entity whose rows belong to a tenant
     * ({@code @TenantScoped}).
     *
     * <p>
     * A write stores such a reference by identifier alone, so on a store that confines tenants by an explicit
     * predicate the row it names must be one of the caller's tenant: another tenant's row is answered as a missing
     * one, never linked.
     * </p>
     *
     * @return the references whose target is tenant-scoped, in declaration order
     */
    public List<PropertyDescriptor> tenantScopedTargetReferences() {

        return properties().stream()
            .filter(property -> property.isRelationship() && property.relationship() != null)
            .filter(property -> property.relationship().isToOne() && property.relationship().mappedBy().isEmpty())
            .filter(property -> property.relationship().targetAccess().tenantScoped())
            .toList();
    }

    /**
     * Returns the backend runtime-tuning configuration resolved
     * from the {@code @Persistence} annotation.
     *
     * @return the persistence configuration (never {@code null})
     */
    public PersistenceConfig persistenceConfig() {

        return persistence.config();
    }

    /**
     * Returns the inheritance strategy.
     *
     * @return the inheritance strategy
     */
    public String inheritanceStrategy() {

        return persistence.inheritance().strategy();
    }

    /**
     * Returns the discriminator column name.
     *
     * @return the discriminator column
     */
    public String discriminatorColumn() {

        return persistence.inheritance().discriminatorColumn();
    }

    /**
     * Returns the discriminator value.
     *
     * @return the discriminator value
     */
    public String discriminatorValue() {

        return persistence.inheritance().discriminatorValue();
    }

    /**
     * Returns the auto-detected embeddable types.
     *
     * @return the embeddable types
     */
    public List<EmbeddableTypeInfo> embeddableTypes() {

        return propertyCatalog.embeddableTypes();
    }

    /**
     * Returns the parent entity's generated class name, or
     * {@code null} when this entity has no parent.
     *
     * @return the parent entity class name, or {@code null}
     */
    @Nullable
    public ClassName parentEntityType() {

        final ParentLink parent = typeHierarchy.parent();

        if (parent == null) {

            return null;
        }
        return parent.entityType();
    }

    /**
     * Returns the parent's inheritance strategy, or
     * {@code "NONE"} when this entity has no parent.
     *
     * @return the parent's inheritance strategy
     */
    public String parentInheritanceStrategy() {

        final ParentLink parent = typeHierarchy.parent();

        if (parent == null) {

            return InheritanceInfo.NONE.strategy();
        }
        return parent.strategy();
    }

    /**
     * Returns the parent entity's non-ID properties, or an
     * empty list when this entity has no parent.
     *
     * @return the parent properties
     */
    public List<PropertyDescriptor> parentProperties() {

        final ParentLink parent = typeHierarchy.parent();

        if (parent == null) {

            return List.of();
        }
        return parent.properties();
    }

    /**
     * Returns whether this metadata has a custom base type.
     *
     * @return {@code true} if a base type is set
     */
    public boolean hasBaseType() {

        return typeHierarchy.baseTypeInfo().hasBaseType();
    }

    /**
     * Returns whether this entity is a child in an inheritance
     * hierarchy.
     *
     * @return {@code true} if a parent entity type is set
     */
    public boolean hasParentEntity() {

        return typeHierarchy.hasParent();
    }

    /**
     * Creates a new builder for {@link EntityMetadata}.
     *
     * @return a fresh builder
     */
    public static EntityMetadataBuilder builder() {

        return new EntityMetadataBuilder();
    }

    /**
     * HTTP body type bundle exposed by {@link #bodyTypes()}.
     *
     * @param  request      the request body type
     * @param  response     the response body type
     * @param  patchRequest the patch-request body type, or
     *                      {@code null} when the entity has no
     *                      {@code @Patch} declaration or the
     *                      typology is NONE / SINGLE
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record BodyTypes(ClassName request, ClassName response, @Nullable ClassName patchRequest) {}
}
