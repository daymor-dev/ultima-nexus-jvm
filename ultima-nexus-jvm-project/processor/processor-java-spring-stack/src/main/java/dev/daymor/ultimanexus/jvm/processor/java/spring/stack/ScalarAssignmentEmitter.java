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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier#asScalarAssignments}
 * override on a generated {@code {Entity}PatchApplier}.
 *
 * <p>
 * The generated method inspects the runtime {@code Patch} and, when
 * every change it carries is a top-level scalar column (and, for a
 * partial-DTO patch, optionally a {@code *-to-one} association set
 * by id), returns the equivalent flat list of
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment}
 * entries so a persistence adapter can run one
 * {@code UPDATE … SET … WHERE …} statement instead of loading and
 * mutating each matching row. It returns {@code Optional.empty()}
 * for any patch that touches a collection, an {@code @Embedded}
 * group, a relationship via RFC 7396 (which the entity rejects on
 * its own), an unknown field, or — for any RFC 6902 patch — every
 * time, since JSON Patch operations are evaluated in document order
 * against the live row.
 * </p>
 *
 * <p>
 * An entity whose patchable surface includes a collection
 * relationship, an {@code @Embedded} value object, or an
 * auto-detected value object always returns {@code Optional.empty()}
 * for the partial-DTO path too, because
 * {@code applyMergeDto} touches those non-scalar members and the
 * single-statement form cannot express them.
 * </p>
 *
 * {@snippet :
 *
 * ScalarAssignmentEmitter emitter = new ScalarAssignmentEmitter(metadata);
 *
 * emitter.addTo(classBuilder, metadata.entityTypeName());
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @see    dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment
 * @since  0.9.0
 */
final class ScalarAssignmentEmitter {

    /** Generated parameter name for the incoming patch carrier. */
    private static final String PATCH_PARAM = "patch";

    /** Generated parameter name for the typed partial in the merge-DTO path. */
    private static final String PARTIAL_PARAM = "partial";

    /** Generated parameter name for the RFC 7396 patch carrier. */
    private static final String MERGE_PARAM = "merge";

    /** Generated local accumulator name. */
    private static final String ASSIGNMENTS_LOCAL = "assignments";

    /** Generated local name for the per-field map entry in the RFC 7396 walker. */
    private static final String ENTRY_LOCAL = "entry";

    /** Code template wrapping the accumulator in a present {@code Optional}. */
    private static final String RETURN_PRESENT = "return $T.of($T.copyOf($N))";

    /** Code template for the conservative empty result. */
    private static final String RETURN_EMPTY = "return $T.empty()";

    /** Code template declaring and initialising the assignment accumulator. */
    private static final String DECLARE_ACCUMULATOR = "final $T $N = new $T<>()";

    /** Code template appending a plain scalar assignment to the accumulator. */
    private static final String ADD_SCALAR = "$N.add($T.scalar($S, $L))";

    /** Method name of the generated partial-DTO helper. */
    private static final String MERGE_DTO_HELPER = "mergeDtoScalarAssignments";

    /** Method name of the generated RFC 7396 helper. */
    private static final String MERGE_PATCH_HELPER = "mergePatchScalarAssignments";

    /** Code template guarding the {@code IGNORE}-semantic null-skip on a partial getter. */
    private static final String NON_NULL_GUARD = "if ($L != null)";

    /** The id field every related reference is read through. */
    private static final String ID_FIELD_NAME = "id";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The top-level scalar properties of the entity (no relationships / embeddables / collections). */
    private final List<PropertyDescriptor> scalarProperties;

    /** The {@code *-to-one} relationship properties of the entity. */
    private final List<PropertyDescriptor> toOneRelationships;

    /** {@code true} when the entity's patchable surface contains a non-scalar member that blocks the DTO path. */
    private final boolean hasNonScalarSurface;

    /**
     * Field names present in the {@code *PatchRequest} record, or
     * {@code null} when the partial source is the domain type and
     * every member is readable.
     */
    @Nullable
    private final Set<String> patchRequestMembers;

    /**
     * Field names of immutable business keys (Hibernate
     * {@code @NaturalId}); a {@code null} partial value for one must never
     * be flattened into a null-setting assignment, regardless of the
     * merge-null semantic.
     */
    private final Set<String> immutableFields;

    /**
     * Creates a new emitter for the given entity, reading every
     * member of the partial source.
     *
     * @param metadata the entity metadata.
     */
    ScalarAssignmentEmitter(final EntityMetadata metadata) {

        this(metadata, null, Set.of());
    }

    /**
     * Creates a new emitter for the given entity, restricting the
     * {@code MERGE_DTO} scalar flattening to fields present in the
     * {@code *PatchRequest} record.
     *
     * @param metadata            the entity metadata.
     * @param patchRequestMembers the field names present in the
     *                            {@code *PatchRequest} record, or
     *                            {@code null} for no narrowing.
     * @param immutableFields     the immutable business-key field names
     *                            that must never be null-flattened.
     */
    ScalarAssignmentEmitter(
        final EntityMetadata metadata, final @Nullable Set<String> patchRequestMembers,
        final Set<String> immutableFields) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");

        if (patchRequestMembers == null) {

            this.patchRequestMembers = null;
        } else {

            this.patchRequestMembers = Set.copyOf(patchRequestMembers);
        }
        this.immutableFields = Set.copyOf(immutableFields);
        this.scalarProperties = new ArrayList<>();
        this.toOneRelationships = new ArrayList<>();
        boolean nonScalar = false;
        nonScalar |= classify(metadata.parentProperties());
        nonScalar |= classify(metadata.properties());
        this.hasNonScalarSurface = nonScalar;
    }

    private boolean classify(final List<PropertyDescriptor> properties) {

        boolean nonScalar = false;

        for (final PropertyDescriptor property: properties) {

            if (property.isRelationship()) {

                if (property.relationship().isToOne()) {

                    addToOneIfReadable(property);
                } else if (property.relationship().codegen().patchable()) {

                    nonScalar = true;
                }
            } else if (isScalarColumn(property)) {

                addScalarIfReadable(property);
            } else {

                nonScalar = true;
            }
        }
        return nonScalar;
    }

    private void addToOneIfReadable(final PropertyDescriptor property) {

        if (isPatchRequestMember(property)) {

            toOneRelationships.add(property);
        }
    }

    private void addScalarIfReadable(final PropertyDescriptor property) {

        if (isPatchRequestMember(property) && !metadata.stateMachine().isStateField(property.fieldName())) {

            scalarProperties.add(property);
        }
    }

    private boolean isPatchRequestMember(final PropertyDescriptor property) {

        return patchRequestMembers == null || patchRequestMembers.contains(property.fieldName());
    }

    private boolean isImmutable(final PropertyDescriptor property) {

        return immutableFields.contains(property.fieldName());
    }

    private static boolean isScalarColumn(final PropertyDescriptor property) {

        return !property.isEmbeddable()
            && !property.isAutoEmbeddable()
            && !(property.type() instanceof ParameterizedTypeName);
    }

    /**
     * Adds the {@code asScalarAssignments} override and its two
     * per-strategy helpers to the given class builder.
     *
     * <p>
     * The {@code MERGE_DTO} helper reads its values from the partial
     * source type ({@code partialType}) — a dedicated
     * {@code *PatchRequest} record when the entity carries a split
     * DTO topology, or the domain type itself otherwise — while the
     * emitted {@link dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment}
     * column names always derive from the entity's compile-time
     * mapping. The flattened SQL clause is therefore independent of
     * the applier's domain target type.
     * </p>
     *
     * @param builder     the generated class builder.
     * @param targetType  the applier's domain target type (unused
     *                    by the SQL flattening, kept for symmetry
     *                    with the other emitters).
     * @param partialType the {@code MERGE_DTO} partial source type.
     */
    void addTo(final TypeSpec.Builder builder, final ClassName targetType, final ClassName partialType) {

        final boolean partialIsRecord = !partialType.equals(targetType);
        builder.addMethod(buildEntry(partialType));
        builder.addMethod(buildMergeDtoHelper(partialType, partialIsRecord));
        builder.addMethod(buildMergePatchHelper());
    }

    private MethodSpec buildEntry(final ClassName partialType) {

        return MethodSpec.methodBuilder("asScalarAssignments")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(optionalListType())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.PATCH, PATCH_PARAM).addModifiers(Modifier.FINAL).build())
            .beginControlFlow("if ($N instanceof $T<?> dtoPatch)", PATCH_PARAM, SpringClassNames.MERGE_DTO_PATCH)
            .addStatement("return $N(($T) dtoPatch.partial())", MERGE_DTO_HELPER, partialType)
            .endControlFlow()
            .beginControlFlow("if ($N instanceof $T mergePatch)", PATCH_PARAM, SpringClassNames.MERGE_PATCH)
            .addStatement("return $N(mergePatch)", MERGE_PATCH_HELPER)
            .endControlFlow()
            .addStatement(RETURN_EMPTY, SpringClassNames.OPTIONAL)
            .build();
    }

    private static ParameterizedTypeName optionalListType() {

        return ParameterizedTypeName.get(SpringClassNames.OPTIONAL,
            ParameterizedTypeName.get(SpringClassNames.LIST, SpringClassNames.SCALAR_ASSIGNMENT));
    }

    private static ParameterizedTypeName accumulatorType() {

        return ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, SpringClassNames.SCALAR_ASSIGNMENT);
    }

    private MethodSpec buildMergeDtoHelper(final ClassName partialType, final boolean partialIsRecord) {

        final MergeNullSemantic semantic = metadata.patch().mergeNullSemantic();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(MERGE_DTO_HELPER)
            .addModifiers(Modifier.PRIVATE)
            .returns(optionalListType())
            .addParameter(ParameterSpec.builder(partialType, PARTIAL_PARAM).addModifiers(Modifier.FINAL).build());

        if (semantic == MergeNullSemantic.REJECT || hasNonScalarSurface) {

            method.addStatement(RETURN_EMPTY, SpringClassNames.OPTIONAL);
            return method.build();
        }
        method.addStatement(DECLARE_ACCUMULATOR, accumulatorType(), ASSIGNMENTS_LOCAL, SpringClassNames.ARRAY_LIST);
        final boolean skipNulls = semantic == MergeNullSemantic.IGNORE;

        for (final PropertyDescriptor property: scalarProperties) {

            appendDtoScalar(method, property, skipNulls || isImmutable(property), partialIsRecord);
        }

        for (final PropertyDescriptor property: toOneRelationships) {

            appendDtoFkReference(method, property, skipNulls, partialIsRecord);
        }
        method.addStatement(RETURN_PRESENT, SpringClassNames.OPTIONAL, SpringClassNames.LIST, ASSIGNMENTS_LOCAL);
        return method.build();
    }

    private static void appendDtoScalar(
        final MethodSpec.Builder method, final PropertyDescriptor property, final boolean skipNulls,
        final boolean partialIsRecord) {

        final String getterCall
            = PARTIAL_PARAM + "." + MergeDtoMethodEmitter.partialAccessor(property, partialIsRecord) + "()";

        if (skipNulls) {

            method.beginControlFlow(NON_NULL_GUARD, getterCall)
                .addStatement(ADD_SCALAR, ASSIGNMENTS_LOCAL, SpringClassNames.SCALAR_ASSIGNMENT, property.fieldName(),
                    getterCall)
                .endControlFlow();
        } else {

            method.addStatement(ADD_SCALAR, ASSIGNMENTS_LOCAL, SpringClassNames.SCALAR_ASSIGNMENT, property.fieldName(),
                getterCall);
        }
    }

    private void appendDtoFkReference(
        final MethodSpec.Builder method, final PropertyDescriptor property, final boolean skipNulls,
        final boolean partialIsRecord) {

        final String relCall
            = PARTIAL_PARAM + "." + MergeDtoMethodEmitter.partialAccessor(property, partialIsRecord) + "()";
        final String idCall = relCall + "." + relatedIdAccessor(property, partialIsRecord) + "()";

        if (skipNulls) {

            method.beginControlFlow(NON_NULL_GUARD, relCall)
                .addStatement("$N.add($T.fkReference($S, $L))", ASSIGNMENTS_LOCAL, SpringClassNames.SCALAR_ASSIGNMENT,
                    property.fieldName(), idCall)
                .endControlFlow();
        } else {

            method.addStatement("$N.add($T.fkReference($S, $L == null ? null : $L))", ASSIGNMENTS_LOCAL,
                SpringClassNames.SCALAR_ASSIGNMENT, property.fieldName(), relCall, idCall);
        }
    }

    /**
     * Returns the id accessor of the type the partial's relationship
     * component carries.
     *
     * <p>
     * Decided by that component's own shape, not the partial's: a generated
     * request record mirrors the related type's source type, and a source
     * record answers {@code id()} where a generated entity answers
     * {@code getId()}. Reading the partial's shape instead would emit
     * {@code getId()} on a record whenever the partial was one.
     * </p>
     *
     * <p>
     * Spring Data JDBC is the exception when the partial is the entity
     * itself: it holds the association as an {@code AggregateReference}
     * rather than as the related type, and that wrapper answers
     * {@code getId()} however the related type is shaped. A generated
     * request record carries the related type, so it follows the rule above.
     * </p>
     *
     * @param  property        the to-one relationship property.
     * @param  partialIsRecord whether the partial is a generated request
     *                         record rather than the entity.
     * @return                 the id accessor name, without parentheses.
     */
    private String relatedIdAccessor(final PropertyDescriptor property, final boolean partialIsRecord) {

        // Spring Data JDBC models an association as an AggregateReference rather than as the related
        // type, and that wrapper answers getId() whatever shape the related type itself has — so the
        // source type's shape does not decide the accessor when the partial is the entity.
        if (metadata.adapterPlan().hasJdbcOutput() && !partialIsRecord) {

            return GetterNames.toAccessorName(ID_FIELD_NAME, TypeName.OBJECT, GetterNames.OwnerShape.BEAN);
        }
        final GetterNames.OwnerShape shape;

        if (property.type().equals(property.relationship().targetSourceType())) {

            shape = GetterNames.OwnerShape.RECORD;
        } else {

            shape = GetterNames.OwnerShape.BEAN;
        }
        return GetterNames.toAccessorName(ID_FIELD_NAME, TypeName.OBJECT, shape);
    }

    private MethodSpec buildMergePatchHelper() {

        final ParameterizedTypeName entryType = ParameterizedTypeName.get(ClassName.get(Map.Entry.class),
            ClassName.get(String.class), ClassName.get(Object.class));
        final MethodSpec.Builder method = MethodSpec.methodBuilder(MERGE_PATCH_HELPER)
            .addModifiers(Modifier.PRIVATE)
            .returns(optionalListType())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.MERGE_PATCH, MERGE_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(DECLARE_ACCUMULATOR, accumulatorType(), ASSIGNMENTS_LOCAL, SpringClassNames.ARRAY_LIST)
            .beginControlFlow("for (final $T $N : $N.fields().entrySet())", entryType, ENTRY_LOCAL, MERGE_PARAM)
            .beginControlFlow("switch ($N.getKey())", ENTRY_LOCAL);

        for (final PropertyDescriptor property: scalarProperties) {

            method.addCode("case $S -> $N.add($T.scalar($S, $L));\n", property.fieldName(), ASSIGNMENTS_LOCAL,
                SpringClassNames.SCALAR_ASSIGNMENT, property.fieldName(),
                PatchValueCoercionDispatcher.coerce(property.type(), property.isEnum(), ENTRY_LOCAL + ".getValue()"));
        }
        method.beginControlFlow("default ->");
        method.addStatement(RETURN_EMPTY, SpringClassNames.OPTIONAL);
        method.endControlFlow();
        method.endControlFlow();
        method.endControlFlow();
        method.addStatement(RETURN_PRESENT, SpringClassNames.OPTIONAL, SpringClassNames.LIST, ASSIGNMENTS_LOCAL);
        return method.build();
    }
}
