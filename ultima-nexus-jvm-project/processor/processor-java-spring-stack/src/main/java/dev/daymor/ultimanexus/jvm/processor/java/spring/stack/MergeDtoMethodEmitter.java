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

import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeVariableName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the {@code applyMergeDto} method of a generated
 * {@code {Entity}PatchApplier} — keeps
 * {@link PatchApplierGenerator} under the per-class method-count
 * budget alongside the existing {@link JsonPatchWalkerEmitter} and
 * {@link ScalarAssignmentEmitter} helpers.
 *
 * <p>
 * The emitted method opens the domain target via
 * {@code target.toBuilder()}, copies each applicable property from
 * the narrowed partial onto the builder under the entity's
 * {@link MergeNullSemantic} policy, and rebuilds. The partial source
 * type is decoupled from the domain target: when the entity carries
 * a split DTO topology the partial is a {@code *PatchRequest} record
 * (read via its component accessors), otherwise it is the domain
 * type itself (read via bean-style getters).
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec applyMergeDto = new MergeDtoMethodEmitter(semantic).build(domainType, partialType, properties);
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @since  0.9.0
 */
final class MergeDtoMethodEmitter {

    /** Generated parameter name for the existing target model. */
    private static final String TARGET_PARAM = "target";

    /** Generated parameter name for the partial patch payload. */
    private static final String PARTIAL_PARAM = "partial";

    /** Generated type-variable name for the partial source type. */
    private static final String PARTIAL_TYPE_VAR = "P";

    /** Generated local variable name for the partial narrowed to its concrete type. */
    private static final String PARTIAL_LOCAL = "source";

    /** Generated local variable name for the entity builder. */
    private static final String BUILDER_LOCAL = "builder";

    /** Code template narrowing the generic partial parameter to its concrete compile-time type. */
    private static final String CAST_PARTIAL_TEMPLATE = "final $T $N = ($T) $N";

    /** Code template for opening the domain builder from a target instance. */
    private static final String OPEN_BUILDER_TEMPLATE = "final var $N = $N.toBuilder()";

    /** Code template for closing the builder back to an immutable instance. */
    private static final String BUILD_RETURN_TEMPLATE = "return $N.build()";

    /** Code template for the per-field non-null guard used by IGNORE / REJECT branches. */
    private static final String NON_NULL_GUARD_TEMPLATE = "if ($N.$N() != null)";

    /** Code template for setting a builder field from the partial accessor. */
    private static final String COPY_FIELD_TEMPLATE = "$N.$N($N.$N())";

    /** Copies an association by rebuilding the target's reference type around the referenced id. */
    private static final String COPY_REFERENCE_TEMPLATE
        = "$N.$N($N.$N() == null ? null : $T.builder().id($N.$N().$N()).build())";

    /** Code template for emitting a {@code throw} statement with a fixed message. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** The configured null-handling policy. */
    private final MergeNullSemantic semantic;

    /**
     * Field names of immutable business keys (mapped as Hibernate
     * {@code @NaturalId}). A partial that omits such a field must never
     * null it out, regardless of the entity's {@link MergeNullSemantic} —
     * altering an immutable natural id fails at flush.
     */
    private final Set<String> immutableFields;

    /**
     * The entity whose target is patched, which decides the type each of its
     * references is held as, or {@code null} when every reference is copied
     * as the partial holds it.
     */
    private @Nullable EntityMetadata referenceOwner;

    MergeDtoMethodEmitter(final MergeNullSemantic semantic) {

        this(semantic, Set.of());
    }

    MergeDtoMethodEmitter(final MergeNullSemantic semantic, final Set<String> immutableFields) {

        this.semantic = semantic;
        this.immutableFields = Set.copyOf(immutableFields);
    }

    /**
     * Declares whose target is patched, so a reference the target holds as a
     * different type from the partial's is rebuilt around its id rather than
     * copied.
     *
     * @param  owner the patched entity.
     * @return       this emitter.
     */
    MergeDtoMethodEmitter rebuildingReferencesOf(final EntityMetadata owner) {

        this.referenceOwner = owner;
        return this;
    }

    /**
     * Returns the accessor on the narrowed partial for the given
     * property: the bare record component when the partial is a
     * dedicated {@code *PatchRequest} record, or the bean-style
     * getter when the partial is the domain type itself.
     *
     * @param  property        the property being merged.
     * @param  partialIsRecord whether the partial is a generated
     *                         {@code *PatchRequest} record.
     * @return                 the accessor method name.
     */
    static String partialAccessor(final PropertyDescriptor property, final boolean partialIsRecord) {

        if (partialIsRecord) {

            return property.fieldName();
        }
        return GetterNames.toGetterName(property.fieldName(), property.type());
    }

    /**
     * Builds the {@code applyMergeDto} override.
     *
     * @param  targetType  the domain target type.
     * @param  partialType the partial source type.
     * @param  properties  the applicable mergeable properties.
     * @param  targetShape the domain target's owner shape (drives
     *                     the read-accessor form used by the
     *                     REJECT branch).
     * @return             the generated method.
     */
    MethodSpec build(
        final ClassName targetType, final ClassName partialType, final List<PropertyDescriptor> properties,
        final GetterNames.OwnerShape targetShape) {

        final boolean partialIsRecord = !partialType.equals(targetType);
        final MethodSpec.Builder method = MethodSpec.methodBuilder("applyMergeDto")
            .addAnnotation(Override.class)
            .addTypeVariable(TypeVariableName.get(PARTIAL_TYPE_VAR))
            .addModifiers(Modifier.PUBLIC)
            .returns(targetType)
            .addParameter(ParameterSpec.builder(targetType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeVariableName.get(PARTIAL_TYPE_VAR), PARTIAL_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(CAST_PARTIAL_TEMPLATE, partialType, PARTIAL_LOCAL, partialType, PARTIAL_PARAM)
            .addStatement(OPEN_BUILDER_TEMPLATE, BUILDER_LOCAL, TARGET_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendField(method, property, partialIsRecord, targetShape);
        }
        method.addStatement(BUILD_RETURN_TEMPLATE, BUILDER_LOCAL);
        return method.build();
    }

    private void appendField(
        final MethodSpec.Builder method, final PropertyDescriptor property, final boolean partialIsRecord,
        final GetterNames.OwnerShape targetShape) {

        final String accessor = partialAccessor(property, partialIsRecord);

        // A primitive component cannot be absent: a partial declared with `int quantity` reads an
        // omitted value as 0, so there is nothing to guard and the value is copied as declared. The
        // generated patch record boxes its primitives and never reaches this branch; a request DTO
        // reused as the partial keeps them.
        if (property.type().isPrimitive()) {

            method.addStatement(copyField(property, accessor));
            return;
        }

        if (immutableFields.contains(property.fieldName())) {

            appendNonNullGuardedField(method, property, accessor);
            return;
        }

        switch (semantic) {

            // A record partial has no way to say "present and null": a field the client omitted
            // arrives as null exactly as one it set to null would. RFC 7396 reads an absent field
            // as "leave alone", so copying nulls here nulled every field the body did not mention
            // and failed the row's NOT NULL constraints. Deletion is expressible only where
            // presence is known — the merge-patch map and JSON Patch — and stays DELETE there.
            case IGNORE, DELETE -> appendNonNullGuardedField(method, property, accessor);
            case REJECT -> appendRejectField(method, property, accessor, targetShape);
            default -> throw new IllegalStateException("Unsupported MergeNullSemantic: " + semantic);
        }
    }

    /**
     * Returns the statement copying one field of the partial onto the
     * target's builder.
     *
     * <p>
     * The two sides can disagree on how they hold an association: the patch
     * record carries the user's source type, while a target whose fields
     * reference the generated entities needs one of those. Where they
     * differ the reference is rebuilt from its id — the same id the
     * scalar-assignment path sends to the store — because that is the only
     * part of a to-one a patch may change.
     * </p>
     *
     * @param  property the property being copied.
     * @param  accessor the accessor reading it off the partial.
     * @return          the copy statement.
     */
    private CodeBlock copyField(final PropertyDescriptor property, final String accessor) {

        final ClassName rebuilt = referenceRebuildType(property);

        if (rebuilt == null) {

            return CodeBlock.of(COPY_FIELD_TEMPLATE, BUILDER_LOCAL, property.fieldName(), PARTIAL_LOCAL, accessor);
        }
        // The partial holds the related type as the source declared it. A source record answers id(); a
        // generated model, or a related type that is its own domain model, answers getId(). The component's
        // own type decides, as it does for the scalar-assignment path, not the shape of the partial.
        final String partialId;

        if (DomainReferences.heldAsRelatedModel(property)
            || property.type().equals(property.relationship().targetSourceType())) {

            partialId = "id";
        } else {

            partialId = "getId";
        }
        return CodeBlock.of(COPY_REFERENCE_TEMPLATE, BUILDER_LOCAL, property.fieldName(), PARTIAL_LOCAL, accessor,
            rebuilt, PARTIAL_LOCAL, accessor, partialId);
    }

    /**
     * Returns the type an association must be rebuilt as, or {@code null}
     * when the partial already speaks the target's type.
     *
     * @param  property the property being copied.
     * @return          the type to rebuild as, or {@code null}.
     */
    private @Nullable ClassName referenceRebuildType(final PropertyDescriptor property) {

        // With no DTO topology the partial is the entity itself, already holding the reference as the
        // target does; only a separate patch record carries the related source type.
        if (referenceOwner == null
            || referenceOwner.naming().dtoTypology().isSame()
            || !property.isRelationship()
            || property.relationship().isCollection()) {

            return null;
        }
        final TypeName held = DomainReferences.domainFieldType(referenceOwner, property);

        // A reference to the entity's own type is held as that domain type while the partial, the entity's own
        // DTO, carries it as a DTO: the types differ although the declared property type equals the held one.
        final boolean referencesOwnType
            = property.relationship().targetSourceType().equals(referenceOwner.sourceTypeName());

        if (held instanceof final ClassName heldClass && (!held.equals(property.type()) || referencesOwnType)) {

            return heldClass;
        }
        return null;
    }

    private void appendNonNullGuardedField(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String accessor) {

        method.beginControlFlow(NON_NULL_GUARD_TEMPLATE, PARTIAL_LOCAL, accessor)
            .addStatement(copyField(property, accessor))
            .endControlFlow();
    }

    private void appendRejectField(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String accessor,
        final GetterNames.OwnerShape targetShape) {

        final String targetGetter = GetterNames.toAccessorName(property.fieldName(), property.type(), targetShape);
        method
            .beginControlFlow("if ($N.$N() == null && $N.$N() != null)", PARTIAL_LOCAL, accessor, TARGET_PARAM,
                targetGetter)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "MergeNullSemantic.REJECT: field '" + property.fieldName() + "' must not be null")
            .endControlFlow();
        method.beginControlFlow(NON_NULL_GUARD_TEMPLATE, PARTIAL_LOCAL, accessor)
            .addStatement(copyField(property, accessor))
            .endControlFlow();
    }
}
