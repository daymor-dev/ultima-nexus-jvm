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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers shared by the JSON Patch walker for the
 * three single-relationship (ManyToOne / OneToOne / id-reference)
 * field cases — set, remove, read.
 *
 * <p>
 * Pulled out of {@link JsonPatchWalkerEmitter} so the latter stays
 * under PMD's God-Class threshold. All emit methods are
 * package-private and stateless; they accept the field-spec
 * {@link MethodSpec.Builder} that the parent walker is constructing
 * and write the relationship's {@code case} arm into it.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class JsonPatchRelationshipCases {

    /** Helper method name emitted into each PatchApplier that loads a relationship target by FK id. */
    static final String LOAD_REFERENCE_HELPER = "loadReferenceByPatchId";

    /** Common suffix appended to every relationship-rejection error message. */
    private static final String REJECTION_SUFFIX
        = "' is not supported — PATCH the related resource directly via its own endpoint";

    /** Code template for emitting a {@code throw new InvalidPatchOperationException(...)} statement. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN = "case $S ->";

    /** Code template for the {@code if (index + 1 >= segments.length)} guard shared by every relationship arm. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Branch keyword used in the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

    /** Code template that sets a builder field to {@code null}. */
    private static final String NULL_SETTER = "$N.$N(null)";

    /** Convention name of the local builder variable inside every walker. */
    private static final String BUILDER_LOCAL = "builder";

    /** The typed id reference a non-ORM relational store holds instead of an entity stub. */
    private static final ClassName AGGREGATE_REFERENCE
        = ClassName.get("org.springframework.data.jdbc.core.mapping", "AggregateReference");

    /** Convention name of the resolved-replacement local. */
    private static final String RESOLVED_LOCAL = "resolved";

    /** Code template declaring the resolved-replacement local. */
    private static final String DECLARE_RESOLVED = "final $T resolved = new $T()";

    /** Code template assigning the resolved set to the builder field. */
    private static final String ASSIGN_RESOLVED = "$N.$N(resolved)";

    /** Convention name of the enclosing-target parameter inside every walker. */
    private static final String TARGET_PARAM = "target";

    /** Convention name of the segments-array parameter inside every walker. */
    private static final String SEGMENTS_PARAM = "segments";

    /** Convention name of the segment-index parameter inside every walker. */
    private static final String INDEX_PARAM = "index";

    /** Common suffix for diagnostics rejecting nested-object writes on a singular FK. */
    private static final String FK_NESTED_REJECTION_SUFFIX = "' must be either null (clear FK) or"
        + " an object containing only an 'id' member (FK swap by reference) — full nested-object"
        + " writes are not supported";

    /** Diagnostic raised when a singular-FK leaf write is attempted with a non-Map non-null value. */
    private static final String FK_VALUE_TYPE_PREFIX = "JSON Patch value for relationship field '";

    /** Common prefix shared by sub-path rejections under a relationship field. */
    private static final String SUBPATH_REJECTION_PREFIX = "JSON Patch sub-path under relationship field '";

    /** Code template for the {@code if (index + 1 < segments.length)} sub-path rejection guard. */
    private static final String SUBPATH_GUARD = "if ($N + 1 < $N.length)";

    /** Code template raising an exception that interpolates the runtime value's simple class name. */
    private static final String THROW_VALUE_CLASS_TEMPLATE = "throw new $T($S + value.getClass().getSimpleName())";

    /** Diagnostic prefix raised on collection-relationship wholesale-replace value-type rejections. */
    private static final String COLLECTION_VALUE_TYPE_PREFIX = "JSON Patch value for relationship collection field '";

    private JsonPatchRelationshipCases() {

        // Not instantiable
    }

    /**
     * Returns the related type the patched builder assigns.
     *
     * <p>
     * The walker rebuilds the type it is patching, so the reference it
     * assigns has to be the kind that type's builder accepts: a generated
     * entity when the walker patches an entity, the related type the model
     * holds otherwise.
     * </p>
     *
     * @param  property    the relationship being assigned.
     * @param  patchedType the type the walker rebuilds.
     * @param  entityType  the entity type of the walker's owner.
     * @return             the type the builder's setter accepts.
     */
    static ClassName assignedType(
        final PropertyDescriptor property, final ClassName patchedType, final ClassName entityType) {

        if (patchedType.equals(entityType)) {

            return property.relationship().targetEntityType();
        }
        return DomainReferences.heldTargetType(property);
    }

    /**
     * Emits a {@code case "field" -> ...} arm that supports
     * RFC 6902 singular-FK swap on a {@code @ManyToOne} or
     * {@code @OneToOne} relationship field.
     *
     * <p>
     * Accepted leaf payloads:
     * </p>
     * <ul>
     * <li>{@code null} &mdash; clears the FK
     * ({@code builder.field(null)});</li>
     * <li>an object {@code {"id": "&hellip;"}} &mdash; loads a
     * reference for the parsed id via the per-applier
     * {@code loadReferenceByPatchId} helper and assigns it to the
     * builder.</li>
     * </ul>
     *
     * <p>
     * Sub-paths under the relationship (e.g.
     * {@code /department/title}) are rejected; nested-object writes
     * carrying anything beyond {@code id} are also rejected because
     * the framework does not own the related resource's lifecycle
     * &mdash; PATCH the related resource via its own endpoint
     * instead. The id value is type-coerced at runtime via the
     * target's JPA metamodel-declared id type, so callers can pass
     * either a string or a numeric/UUID literal as appropriate.
     * </p>
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the singular relationship property
     *                    descriptor.
     * @param domainClass the related domain type the builder assigns &mdash; the
     *                    reference is rebuilt as this type carrying only the id,
     *                    since the metamodel can only load the entity.
     * @param targetClass the related entity class &mdash; used to
     *                    resolve the typed reference loaded via the
     *                    helper.
     * @param shape       how the helper answers, deciding what may be assigned
     *                    id reference rather than a stub of the related
     *                    entity.
     */

    static void appendSingularSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName targetClass,
        final ClassName domainClass, final ReferenceShape shape) {

        final String fieldName = property.fieldName();
        final ParameterizedTypeName wildcardMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(SUBPATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUBPATH_REJECTION_PREFIX + fieldName + REJECTION_SUFFIX)
            .endControlFlow()
            .beginControlFlow("if (value == null)")
            .addStatement(NULL_SETTER, BUILDER_LOCAL, fieldName)
            .nextControlFlow("else if (value instanceof $T fkObject)", wildcardMap)
            .beginControlFlow("if (!fkObject.containsKey($S) || fkObject.size() != 1)", "id")
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                FK_VALUE_TYPE_PREFIX + fieldName + FK_NESTED_REJECTION_SUFFIX)
            .endControlFlow()
            .addStatement(fkSwapAssignment(shape), fkSwapArguments(shape, domainClass, targetClass, fieldName))
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_VALUE_CLASS_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                FK_VALUE_TYPE_PREFIX + fieldName + "' must be null or an object with an 'id' field, got ")
            .endControlFlow()
            .endControlFlow();
    }

    // Three shapes, because the helper answers differently per store. A store holding the association
    // as a typed id wraps the id in that reference. A reactive store's helper returns an id holder
    // rather than a row — there is no EntityManager to load one — so the entity is rebuilt from it.
    // Every other store is handed the loaded row as-is: a stub rebuilt from its id carries no
    // @Version, which the store reads as a stale row and refuses to flush.
    private static String fkSwapAssignment(final ReferenceShape shape) {

        return switch (shape) {

            case AGGREGATE_ID -> "$N.$N($T.to($N($T.class, fkObject.get($S)).getId()))";
            case ID_HOLDER -> "$N.$N($T.builder().id($N($T.class, fkObject.get($S)).getId()).build())";
            case MANAGED_ROW -> "$N.$N($N($T.class, fkObject.get($S)))";
        };
    }

    private static Object[] fkSwapArguments(
        final ReferenceShape shape, final ClassName domainClass, final ClassName targetClass, final String fieldName) {

        return switch (shape) {

            case AGGREGATE_ID -> new Object[] {
                BUILDER_LOCAL, fieldName, AGGREGATE_REFERENCE, LOAD_REFERENCE_HELPER, targetClass, "id"
                };
            case ID_HOLDER -> new Object[] {
                BUILDER_LOCAL, fieldName, domainClass, LOAD_REFERENCE_HELPER, targetClass, "id"
                };
            case MANAGED_ROW -> new Object[] {
                BUILDER_LOCAL, fieldName, LOAD_REFERENCE_HELPER, targetClass, "id"
                };
        };
    }

    static String elementAdd(final ReferenceShape shape) {

        if (shape == ReferenceShape.MANAGED_ROW) {

            return "resolved.add($N($T.class, wireRef.get($S)))";
        }
        return "resolved.add($T.builder().id($N($T.class, wireRef.get($S)).getId()).build())";
    }

    static Object[] elementAddArguments(
        final ReferenceShape shape, final ClassName domainClass, final ClassName targetClass) {

        if (shape == ReferenceShape.MANAGED_ROW) {

            return new Object[] {
                LOAD_REFERENCE_HELPER, targetClass, "id"
            };
        }
        return new Object[] {
            domainClass, LOAD_REFERENCE_HELPER, targetClass, "id"
        };
    }

    /**
     * How the generated {@code loadReferenceByPatchId} helper answers, which
     * decides what the FK swap may assign.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    enum ReferenceShape {

        /** The store holds the association as a typed aggregate reference. */
        AGGREGATE_ID,

        /** The helper returns an id holder — only JPA has an EntityManager to load a row with. */
        ID_HOLDER,

        /** The helper returns the managed row itself. */
        MANAGED_ROW;

        /**
         * Resolves the shape from the entity's adapter plan and from the type
         * being rebuilt, mirroring the condition
         * {@code PatchApplierGenerator} emits the helper under: an
         * {@code EntityManager} is what turns an id into a managed row, and
         * only the JPA output adapter has one. Every other store — jOOQ, JDBC,
         * R2DBC — is handed an id holder instead.
         *
         * <p>
         * Spring Data JDBC wraps the id in its typed reference only on the
         * entity's own builder; a generated model holds the related model, so
         * it is rebuilt from the id like any other store's.
         * </p>
         *
         * <p>
         * A managed row may only be assigned when the builder being populated
         * is the entity's own. An applier targeting a generated model holds
         * the related type's <em>source</em> type, which no loaded row is
         * assignable to, so it takes the id-holder form even on JPA — the
         * reference is rebuilt from the loaded row's id rather than assigned
         * whole.
         * </p>
         *
         * @param  adapterPlan   the entity's resolved adapter plan.
         * @param  patchesEntity whether the builder being populated is the
         *                       entity's own rather than a generated model's.
         * @return               the shape its patch helper answers with.
         */
        static ReferenceShape of(final AdapterPlan adapterPlan, final boolean patchesEntity) {

            if (adapterPlan.hasJdbcOutput() && patchesEntity) {

                return AGGREGATE_ID;
            }

            if (adapterPlan.hasJpaOutput() && patchesEntity) {

                return MANAGED_ROW;
            }
            return ID_HOLDER;
        }
    }

    /**
     * Emits a {@code case "field" -> { throw ... }} arm that
     * rejects writes targeting the relationship field at any path
     * depth.
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the relationship property descriptor.
     * @param prefix   message prefix indicating which patch
     *                 operation rejected the write.
     */
    static void appendSetRejection(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String prefix) {

        method.beginControlFlow(CASE_OPEN, property.fieldName())
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                prefix + property.fieldName() + REJECTION_SUFFIX)
            .endControlFlow();
    }

    /**
     * Emits a {@code case "field" -> { ... }} arm that performs an
     * RFC 6902 §4.3 wholesale-replace on a collection-valued
     * {@code @OneToMany} or {@code @ManyToMany} relationship field.
     *
     * <p>
     * Wire format (JSON:API §To-Many): a JSON array of
     * resource-identifier objects, each {@code {"id": "..."}}. The
     * generated arm:
     * </p>
     * <ol>
     * <li>rejects sub-paths under the relationship;</li>
     * <li>validates the value is an iterable (else
     * {@code InvalidPatchOperationException});</li>
     * <li>allocates a {@link LinkedHashSet} sized to the wire array
     * and resolves each element via the per-applier
     * {@code loadReferenceByPatchId} helper (each element must be
     * a {@code {"id": ...}} object — full nested-object writes are
     * rejected);</li>
     * <li>assigns the new collection through the entity's
     * {@code Builder.field(...)} setter — Hibernate's collection
     * dirty-tracker emits per-row diff DELETEs for removed mappings
     * and per-row INSERTs for added mappings on the join table at
     * flush time.</li>
     * </ol>
     *
     * <p>
     * Atomicity: bad ids surface as
     * {@code org.hibernate.exception.ConstraintViolationException}
     * on the join-table INSERT at flush time; the surrounding
     * {@code @Transactional} on
     * {@code ServicePatchById.applyPatchById} rolls the whole patch
     * back per RFC 6902 §5.
     * </p>
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the collection relationship property
     *                    descriptor.
     * @param domainClass the related domain type the resolved set holds.
     * @param targetClass the related entity class &mdash; used as
     *                    the {@code Class<T>} argument to the
     *                    {@code loadReferenceByPatchId} helper.
     * @param shape       how the helper answers, deciding what may be added.
     * @param reconcile   whether the collection is an inverse one-to-many whose children's foreign keys the
     *                    applier reconciles itself, which only the JPA applier's entity manager can do.
     */
    static void appendCollectionWholesaleReplaceSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName targetClass,
        final ClassName domainClass, final ReferenceShape shape, final boolean reconcile) {

        final String fieldName = property.fieldName();
        final ParameterizedTypeName resolvedType = ParameterizedTypeName.get(ClassName.get(Set.class), domainClass);
        final ParameterizedTypeName resolvedImpl
            = ParameterizedTypeName.get(ClassName.get(LinkedHashSet.class), domainClass);
        final ParameterizedTypeName wildcardIterable
            = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));
        final ParameterizedTypeName wildcardMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(SUBPATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUBPATH_REJECTION_PREFIX + fieldName + REJECTION_SUFFIX)
            .endControlFlow()
            .beginControlFlow("if (!(value instanceof $T wireList))", wildcardIterable)
            .addStatement(THROW_VALUE_CLASS_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                COLLECTION_VALUE_TYPE_PREFIX
                    + fieldName
                    + "' must be a JSON array of resource-identifier objects, got ")
            .endControlFlow()
            .addStatement(DECLARE_RESOLVED, resolvedType, resolvedImpl)
            .beginControlFlow("for (final Object element : wireList)")
            .beginControlFlow(
                "if (!(element instanceof $T wireRef) || !wireRef.containsKey($S) || wireRef.size() != 1)", wildcardMap,
                "id")
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                COLLECTION_VALUE_TYPE_PREFIX
                    + fieldName
                    + "' must be an array of objects each containing only an 'id' member"
                    + " — full nested-object writes are not supported")
            .endControlFlow()
            // The loaded row is added as-is rather than rebuilt from its id: a stub carries no @Version,
            // and the store reads a null version as a stale row, failing the flush with an optimistic-lock
            // error instead of writing the link. A store whose helper returns an id holder rather than a
            // row has nothing to add as-is, so there the entity is rebuilt from that id.
            .addStatement(elementAdd(shape), elementAddArguments(shape, domainClass, targetClass))
            .endControlFlow()
            .addStatement(ASSIGN_RESOLVED, BUILDER_LOCAL, fieldName);

        if (reconcile) {

            InverseOneToManyReconciler.appendReconciliation(method, property, TARGET_PARAM, RESOLVED_LOCAL);
        }
        method.endControlFlow();
    }

    /**
     * Emits a {@code case "field" -> { ... }} arm that performs an
     * RFC 6902 wholesale-replace via {@code remove /collection} on a
     * collection-valued relationship field — clears the collection
     * by setting it to a fresh empty {@link LinkedHashSet}. Hibernate
     * emits per-row diff DELETEs for each removed mapping at flush
     * time.
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the collection relationship property
     *                    descriptor.
     * @param domainClass the related type the patched builder's collection holds.
     * @param reconcile   whether the collection is an inverse one-to-many whose children's foreign keys the
     *                    applier reconciles itself, which only the JPA applier's entity manager can do.
     */
    static void appendCollectionWholesaleReplaceRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName domainClass,
        final boolean reconcile) {

        final String fieldName = property.fieldName();
        final ParameterizedTypeName emptyImpl
            = ParameterizedTypeName.get(ClassName.get(LinkedHashSet.class), domainClass);

        method.beginControlFlow(CASE_OPEN, fieldName).beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM);

        if (reconcile) {

            final ParameterizedTypeName resolvedType = ParameterizedTypeName.get(ClassName.get(Set.class), domainClass);
            method.addStatement(DECLARE_RESOLVED, resolvedType, emptyImpl)
                .addStatement(ASSIGN_RESOLVED, BUILDER_LOCAL, fieldName);
            InverseOneToManyReconciler.appendReconciliation(method, property, TARGET_PARAM, RESOLVED_LOCAL);
        } else {

            method.addStatement("$N.$N(new $T())", BUILDER_LOCAL, fieldName, emptyImpl);
        }
        method.nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUBPATH_REJECTION_PREFIX + fieldName + REJECTION_SUFFIX)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits a {@code case "field" -> { ... }} arm that allows
     * {@code remove /relationship} (nulls the field) but throws
     * for sub-paths under the relationship.
     *
     * <p>
     * Generated parameter names follow the conventions defined by
     * the parent walker: {@code builder} for the builder local,
     * {@code segments} / {@code index} for the path cursor.
     * </p>
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the relationship property descriptor.
     */
    static void appendRemoveCase(final MethodSpec.Builder method, final PropertyDescriptor property) {

        method.beginControlFlow(CASE_OPEN, property.fieldName())
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(NULL_SETTER, BUILDER_LOCAL, property.fieldName())
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUBPATH_REJECTION_PREFIX + property.fieldName() + REJECTION_SUFFIX)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits a {@code case "field" -> { yield ... }} arm that
     * returns the relationship instance for a leaf read but
     * throws for sub-path reads.
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the relationship property descriptor.
     * @param getter   the relationship getter name on
     *                 {@code target}.
     */
    static
        void appendReadCase(final MethodSpec.Builder method, final PropertyDescriptor property, final String getter) {

        method.beginControlFlow(CASE_OPEN, property.fieldName())
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement("yield $N.$N()", TARGET_PARAM, getter)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "JSON Patch read of sub-path under relationship field '" + property.fieldName() + REJECTION_SUFFIX)
            .endControlFlow()
            .endControlFlow();
    }
}
