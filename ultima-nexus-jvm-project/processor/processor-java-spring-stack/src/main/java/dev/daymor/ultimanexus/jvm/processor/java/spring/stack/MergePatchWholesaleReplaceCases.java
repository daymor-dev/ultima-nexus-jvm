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
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the entity-level
 * {@code applyMergePatch} switch arms that wholesale-replace
 * collection-shaped fields under RFC 7396 Merge Patch.
 * <ul>
 * <li>collection relationships ({@code @OneToMany} /
 * {@code @ManyToMany}) opted into via
 * {@code @Relationship(patchable = true)} — wire elements are
 * resource-identifier objects ({@code \{"id": "..."}});</li>
 * <li>{@code Set<X>} {@code @ElementCollection} fields — wire
 * elements are scalar values coerced through
 * {@link PatchValueCoercionDispatcher}.</li>
 * </ul>
 *
 * <p>
 * Pulled out of {@link PatchApplierGenerator} to keep that class
 * under PMD's God-Class threshold; the emitted code shape is
 * identical to what the generator used to emit inline.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @since  0.9.0
 */
final class MergePatchWholesaleReplaceCases {

    /** Convention name of the local builder variable inside every applier method. */
    static final String BUILDER_LOCAL = "builder";

    /** Convention name of the existing-parent parameter inside every applier method. */
    static final String TARGET_PARAM = "target";

    /** Convention name of the resolved-replacement local inside the wholesale-replace cases. */
    static final String RESOLVED_LOCAL = "resolved";

    /** Convention name of the field-value iterator value inside every applier method. */
    static final String VALUE_LOCAL = "value";

    /** Code template for the {@code if (value == null)} guard used by collection wholesale-replace cases. */
    static final String NULL_GUARD = "if ($N == null)";

    /** Branch keyword for {@code else} arms in nested if/else blocks. */
    static final String ELSE_BRANCH = "else";

    /** Code template for emitting a {@code throw} statement with a fixed message. */
    static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Diagnostic prefix raised on Merge-Patch collection-relationship value-shape rejections. */
    static final String MERGE_COLLECTION_VALUE_PREFIX = "Merge Patch value for relationship collection field '";

    /** Diagnostic suffix appended after the offending field name when wholesale-replace receives a non-array value. */
    static final String NON_ARRAY_VALUE_SUFFIX = "' must be a JSON array or null, got ";

    /** Code template for opening a wholesale-replace switch arm: {@code case "field" ->}. */
    static final String CASE_OPEN_TEMPLATE = "case $S ->";

    /** Code template assigning a fresh empty collection: {@code builder.field(new LinkedHashSet<>())}. */
    static final String NEW_EMPTY_COLLECTION_TEMPLATE = "$N.$N(new $T())";

    /**
     * Code template guarding the else-if Iterable pattern-match:
     * {@code else if (value instanceof Iterable<?> wireList)}.
     */
    static final String ELSE_IF_ITERABLE_TEMPLATE = "else if ($N instanceof $T wireList)";

    /**
     * Code template declaring the resolved replacement local: {@code final Set<X> resolved = new LinkedHashSet<>()}.
     */
    static final String DECLARE_RESOLVED_TEMPLATE = "final $T resolved = new $T()";

    /** Code template for the for-each loop over the wire elements. */
    static final String FOR_EACH_WIRE_ELEMENT = "for (final Object element : wireList)";

    /** Code template assigning the resolved collection to the builder field: {@code builder.field(resolved)}. */
    static final String ASSIGN_RESOLVED_TEMPLATE = "$N.$N(resolved)";

    /** Code template raising a wholesale-replace shape-rejection throw with the offending wire type. */
    static final String NON_ARRAY_THROW_TEMPLATE = "throw new $T($S + $N.getClass().getSimpleName())";

    private MergePatchWholesaleReplaceCases() {

        // Not instantiable
    }

    /**
     * Returns whether the given property is a non-relationship
     * {@code Set<X>} parameterised collection (i.e. an
     * {@code @ElementCollection} of scalar elements).
     *
     * @param  property the property to inspect.
     * @return          {@code true} when the property is a
     *                  {@code Set<X>} element-collection.
     */
    static boolean isSetElementCollection(final PropertyDescriptor property) {

        if (property.isRelationship()) {

            return false;
        }

        if (!(property.type() instanceof final ParameterizedTypeName parameterized)
            || parameterized.typeArguments.size() != 1) {

            return false;
        }
        return parameterized.rawType.equals(SpringClassNames.SET);
    }

    /**
     * Emits the Merge-Patch wholesale-replace switch arm for a
     * collection relationship opted into via
     * {@code @Relationship(patchable = true)}.
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the collection-relationship property descriptor.
     * @param domain   the related type the patched builder's collection holds.
     * @param shape    how the applier's reference helper answers, deciding what may be added.
     * @param inverse  whether the applier reconciles the children's foreign keys itself, which only the JPA
     *                 applier's entity manager can do.
     */
    static void appendCollectionRelationshipCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName domain,
        final JsonPatchRelationshipCases.ReferenceShape shape, final boolean inverse) {

        final String fieldName = property.fieldName();
        final ClassName targetClass = property.relationship().targetEntityType();
        final ParameterizedTypeName resolvedType = ParameterizedTypeName.get(ClassName.get(Set.class), domain);
        final ParameterizedTypeName resolvedImpl
            = ParameterizedTypeName.get(ClassName.get(LinkedHashSet.class), domain);
        final ParameterizedTypeName wildcardIterable
            = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));
        final ParameterizedTypeName wildcardMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));

        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName).beginControlFlow(NULL_GUARD, VALUE_LOCAL);

        if (inverse) {

            method.addStatement(DECLARE_RESOLVED_TEMPLATE, resolvedType, resolvedImpl)
                .addStatement(ASSIGN_RESOLVED_TEMPLATE, BUILDER_LOCAL, fieldName);
            InverseOneToManyReconciler.appendReconciliation(method, property, TARGET_PARAM, RESOLVED_LOCAL);
        } else {

            method.addStatement(NEW_EMPTY_COLLECTION_TEMPLATE, BUILDER_LOCAL, fieldName, resolvedImpl);
        }
        method.nextControlFlow(ELSE_IF_ITERABLE_TEMPLATE, VALUE_LOCAL, wildcardIterable)
            .addStatement(DECLARE_RESOLVED_TEMPLATE, resolvedType, resolvedImpl)
            .beginControlFlow(FOR_EACH_WIRE_ELEMENT)
            .beginControlFlow(
                "if (!(element instanceof $T wireRef) || !wireRef.containsKey($S) || wireRef.size() != 1)", wildcardMap,
                "id")
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                MERGE_COLLECTION_VALUE_PREFIX
                    + fieldName
                    + "' must be an array of objects each containing only an 'id' member"
                    + " — full nested-object writes are not supported")
            .endControlFlow()
            .addStatement(JsonPatchRelationshipCases.elementAdd(shape),
                JsonPatchRelationshipCases.elementAddArguments(shape, domain, targetClass))
            .endControlFlow()
            .addStatement(ASSIGN_RESOLVED_TEMPLATE, BUILDER_LOCAL, fieldName);

        if (inverse) {

            InverseOneToManyReconciler.appendReconciliation(method, property, TARGET_PARAM, RESOLVED_LOCAL);
        }
        method.nextControlFlow(ELSE_BRANCH)
            .addStatement(NON_ARRAY_THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                MERGE_COLLECTION_VALUE_PREFIX + fieldName + NON_ARRAY_VALUE_SUFFIX, VALUE_LOCAL)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits the Merge-Patch switch arm that swaps a to-one relationship by
     * id: {@code null} clears it and {@code {"id": "..."}} points it at the
     * row of that id, loaded through the applier's reference helper.
     *
     * <p>
     * Only a patch of the entity itself takes this arm: the helper answers
     * with the managed row, which is what the entity's builder holds.
     * </p>
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the to-one relationship property descriptor.
     */
    static void appendSingularRelationshipCase(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String fieldName = property.fieldName();
        final ClassName targetClass = property.relationship().targetEntityType();
        final ParameterizedTypeName wildcardMap = ParameterizedTypeName.get(ClassName.get(Map.class),
            WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));
        final String prefix = "Merge Patch value for relationship field '" + fieldName;

        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(NULL_GUARD, VALUE_LOCAL)
            .addStatement("$N.$N(null)", BUILDER_LOCAL, fieldName)
            .nextControlFlow("else if ($N instanceof $T wireRef)", VALUE_LOCAL, wildcardMap)
            .beginControlFlow("if (!wireRef.containsKey($S) || wireRef.size() != 1)", "id")
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                prefix
                    + "' must be an object containing only an 'id' member — full nested-object writes are not"
                    + " supported")
            .endControlFlow()
            .addStatement("$N.$N($N($T.class, wireRef.get($S)))", BUILDER_LOCAL, fieldName,
                JsonPatchRelationshipCases.LOAD_REFERENCE_HELPER, targetClass, "id")
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(NON_ARRAY_THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                prefix + "' must be null or an object, got ", VALUE_LOCAL)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits the Merge-Patch wholesale-replace switch arm for a
     * {@code Set<X>} {@code @ElementCollection} field — wire
     * elements are coerced through
     * {@link PatchValueCoercionDispatcher} and collected into a
     * {@code LinkedHashSet}.
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the {@code Set<X>} element-collection property
     *                 descriptor.
     */
    static void appendSetElementCollectionCase(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String fieldName = property.fieldName();

        if (!(property.type() instanceof final ParameterizedTypeName parameterized)) {

            throw new IllegalStateException("appendSetElementCollectionCase requires a Set<X> field");
        }
        final TypeName elementType = parameterized.typeArguments.get(0);
        final ParameterizedTypeName resolvedType = ParameterizedTypeName.get(ClassName.get(Set.class), elementType);
        final ParameterizedTypeName resolvedImpl
            = ParameterizedTypeName.get(ClassName.get(LinkedHashSet.class), elementType);
        final ParameterizedTypeName wildcardIterable
            = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));
        final String wirePrefix = "Merge Patch value for Set element-collection field '";

        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(NULL_GUARD, VALUE_LOCAL)
            .addStatement(NEW_EMPTY_COLLECTION_TEMPLATE, BUILDER_LOCAL, fieldName, resolvedImpl)
            .nextControlFlow(ELSE_IF_ITERABLE_TEMPLATE, VALUE_LOCAL, wildcardIterable)
            .addStatement(DECLARE_RESOLVED_TEMPLATE, resolvedType, resolvedImpl)
            .beginControlFlow(FOR_EACH_WIRE_ELEMENT)
            .addStatement("resolved.add($L)", PatchValueCoercionDispatcher.coerce(elementType, "element"))
            .endControlFlow()
            .addStatement(ASSIGN_RESOLVED_TEMPLATE, BUILDER_LOCAL, fieldName)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(NON_ARRAY_THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                wirePrefix + fieldName + NON_ARRAY_VALUE_SUFFIX, VALUE_LOCAL)
            .endControlFlow()
            .endControlFlow();
    }
}
