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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the per-embeddable JSON Patch
 * {@code set} / {@code remove} switch arms covering value-typed
 * collection components ({@code @ElementCollection List<X>}) nested
 * inside an {@code @Embeddable}.
 *
 * <p>
 * The embeddable walker mutates field-locals and reconstructs the
 * embeddable through its all-args constructor — it cannot use the
 * {@code builder.field(...)} pattern the entity walker relies on.
 * The helpers here mirror the entity-level emission emitted by
 * {@link JsonPatchElementCollectionCases} but assign to the field
 * local instead and let
 * {@link JsonPatchEmbeddableWalkers} reconstruct the embeddable
 * after the switch.
 * </p>
 *
 * <p>
 * Supported element shapes are scalar value types — boxed
 * primitives, {@link String}, temporals, {@link java.util.UUID},
 * enums, etc. {@code List<Embeddable>} nested inside an
 * {@code @Embeddable} is rejected (the same restriction the entity
 * walker imposes on whole-list {@code List<Embeddable>} ops); use
 * an indexed sub-path on the entity-level field instead.
 * {@code Set<X>} nested inside an {@code @Embeddable} is rejected
 * for the same positional-semantics reason as on the entity walker.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchElementCollectionCases
 * @see    JsonPatchEmbeddableWalkers
 * @since  0.9.0
 */
final class JsonPatchEmbeddableElementCollectionCases {

    /** Convention name of the segments-array parameter inside every walker. */
    private static final String SEGMENTS_PARAM = "segments";

    /** Convention name of the segment-index parameter inside every walker. */
    private static final String INDEX_PARAM = "index";

    /** Convention name of the raw-value parameter inside every set walker. */
    private static final String VALUE_PARAM = "value";

    /** Convention name of the working-list local variable. */
    private static final String WORKING_LOCAL = "workingList";

    /** Convention name of the resolved-index local variable. */
    private static final String IDX_LOCAL = "elementIndex";

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN = "case $S ->";

    /** Code template for the {@code if (index + 1 >= segments.length)} leaf guard. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Code template for the {@code if (index + 2 < segments.length)} sub-path guard. */
    private static final String SUB_PATH_GUARD = "if ($N + 2 < $N.length)";

    /** Code template for the {@code if (index == workingList.size())} append-position guard. */
    private static final String APPEND_POSITION_GUARD = "if ($N == $N.size())";

    /** Code template for emitting a {@code throw new InvalidPatchOperationException(message)} statement. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Branch keyword shared by the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

    /** Branch template for the {@code else if (insert)} arm distinguishing RFC 6902 add from replace. */
    private static final String ELSE_IF_INSERT_BRANCH = "else if ($N)";

    /** Code template for the {@code list.add(coercedValue)} statement. */
    private static final String ADD_ELEMENT_TEMPLATE = "$N.add($L)";

    /** Reusable {@code Iterable<?>} parameterised type for the whole-list value pattern match. */
    private static final ParameterizedTypeName WILDCARD_ITERABLE_TYPE
        = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));

    /** Common prefix shared by the "Sub-path under scalar list element" rejection messages. */
    private static final String SUB_PATH_UNDER_SCALAR_PREFIX = "Sub-path under scalar list element of '/";

    /** Common suffix shared by the "Sub-path under scalar list element" rejection messages. */
    private static final String SUB_PATH_UNDER_SCALAR_SUFFIX = "' is not supported — list elements have no sub-fields";

    /** Common prefix shared by the whole-list value-type rejection messages. */
    private static final String WHOLE_LIST_VALUE_TYPE_PREFIX = "JSON Patch value for whole-list op on '/";

    /** Common suffix shared by the whole-list value-type rejection messages. */
    private static final String WHOLE_LIST_VALUE_TYPE_SUFFIX = "' must be a JSON array, got ";

    /** Common prefix shared by the {@code Set<>}-shaped element-collection rejection messages. */
    private static final String SET_NOT_SUPPORTED_PREFIX = "JSON Patch on Set-shaped element-collection field '";

    /** Common suffix shared by the {@code Set<>}-shaped element-collection rejection messages. */
    private static final String SET_NOT_SUPPORTED_SUFFIX
        = "' is not supported — sets have no positional semantics; convert to List<> for PATCH support";

    /** Common prefix shared by the {@code List<Embeddable>} nested-element-collection rejection messages. */
    private static final String EMB_LIST_REJECT_PREFIX = "JSON Patch on List<Embeddable> element-collection field '";

    /** Common suffix shared by the {@code List<Embeddable>} nested-element-collection rejection messages. */
    private static final String EMB_LIST_REJECT_SUFFIX
        = "' inside an embeddable is not yet supported — promote to the owning entity";

    /** Code template for the {@code case "field" -> throw new InvalidPatchOperationException(message);} arm. */
    private static final String CASE_THROW_TEMPLATE = "case $S -> throw new $T($S);\n";

    /** Code template for setting a local variable to {@code null}. */
    private static final String NULL_LOCAL_TEMPLATE = "$N = null";

    /** Code template for the {@code field = Collections.unmodifiableList(working)} assignment. */
    private static final String ASSIGN_UNMODIFIABLE_TEMPLATE = "$N = $T.unmodifiableList($N)";

    private JsonPatchEmbeddableElementCollectionCases() {

        // Not instantiable
    }

    /**
     * Emits the {@code case "field" -> {...}} arm for the per-
     * embeddable JSON Patch {@code set} walker covering a
     * {@code List<X>} element-collection field — handles
     * {@code add /address/phoneNumbers/N},
     * {@code add /address/phoneNumbers/-},
     * {@code replace /address/phoneNumbers/N},
     * and the whole-list ops at {@code /address/phoneNumbers}
     * (assignment / clear).
     *
     * <p>
     * Returns {@code true} when the case was emitted; the caller
     * uses the boolean to decide whether to fall through to other
     * non-scalar handling branches.
     * </p>
     *
     * @param  method        the surrounding switch's
     *                       {@link MethodSpec.Builder}.
     * @param  property      the element-collection property descriptor.
     * @param  elementLookup lookup from the list element
     *                       {@link TypeName} to its embeddable info,
     *                       used to detect nested-list-of-embeddable
     *                       and reject it cleanly (only scalar element
     *                       types are supported nested in an
     *                       embeddable).
     * @return               {@code true} when the case was emitted;
     *                       {@code false} when the property is not a
     *                       parameterised collection (the caller should
     *                       fall through to other handling).
     */
    static boolean tryAppendSet(
        final MethodSpec.Builder method, final PropertyDescriptor property,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        final ParameterizedTypeName collection = JsonPatchElementCollectionCases.asParameterizedCollection(property);

        if (collection == null) {

            return false;
        }
        final TypeName elementType = collection.typeArguments.get(0);

        if (!appendRejection(method, property, collection, elementLookup, elementType)) {

            appendListSetCase(method, property, elementType);
        }
        return true;
    }

    /**
     * Emits the {@code case "field" -> {...}} arm for the per-
     * embeddable JSON Patch {@code remove} walker covering a
     * {@code List<X>} element-collection field — handles
     * {@code remove /address/phoneNumbers/N} and the whole-list
     * remove at {@code /address/phoneNumbers}.
     *
     * @param  method        the surrounding switch's
     *                       {@link MethodSpec.Builder}.
     * @param  property      the element-collection property descriptor.
     * @param  elementLookup lookup from the list element
     *                       {@link TypeName} to its embeddable info,
     *                       used to detect nested-list-of-embeddable
     *                       and reject it cleanly.
     * @return               {@code true} when the case was emitted;
     *                       {@code false} when the property is not a
     *                       parameterised collection.
     */
    static boolean tryAppendRemove(
        final MethodSpec.Builder method, final PropertyDescriptor property,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        final ParameterizedTypeName collection = JsonPatchElementCollectionCases.asParameterizedCollection(property);

        if (collection == null) {

            return false;
        }
        final TypeName elementType = collection.typeArguments.get(0);

        if (!appendRejection(method, property, collection, elementLookup, elementType)) {

            appendListRemoveCase(method, property, elementType);
        }
        return true;
    }

    private static boolean appendRejection(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ParameterizedTypeName collection,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup, final TypeName elementType) {

        if (collection.rawType.equals(SpringClassNames.SET)) {

            method.addCode(CASE_THROW_TEMPLATE, property.fieldName(),
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SET_NOT_SUPPORTED_PREFIX + property.fieldName() + SET_NOT_SUPPORTED_SUFFIX);
            return true;
        }

        if (elementLookup.lookup(elementType) != null) {

            method.addCode(CASE_THROW_TEMPLATE, property.fieldName(),
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                EMB_LIST_REJECT_PREFIX + property.fieldName() + EMB_LIST_REJECT_SUFFIX);
            return true;
        }
        return false;
    }

    private static void appendListSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final TypeName elementType) {

        final String fieldName = property.fieldName();

        method.beginControlFlow(CASE_OPEN, fieldName);
        method.beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM);
        appendWholeListSetBranch(method, fieldName, elementType);
        method.nextControlFlow(ELSE_BRANCH);
        appendIndexedScalarSetBranch(method, fieldName, elementType);
        method.endControlFlow();
        method.endControlFlow();
    }

    private static void appendListRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final TypeName elementType) {

        final String fieldName = property.fieldName();

        method.beginControlFlow(CASE_OPEN, fieldName);
        method.beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM);
        method.addStatement(NULL_LOCAL_TEMPLATE, fieldName);
        method.nextControlFlow("else if ($N != null)", fieldName);
        appendIndexedScalarRemoveBranch(method, fieldName, elementType);
        method.endControlFlow();
        method.endControlFlow();
    }

    private static void appendWholeListSetBranch(
        final MethodSpec.Builder method, final String fieldName, final TypeName elementType) {

        final String wireListLocal = "wireList";
        final String elementLocal = "wireElement";
        final String replacementLocal = "replacement";
        final ParameterizedTypeName arrayListOfElement
            = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
        method.beginControlFlow("if ($N == null)", VALUE_PARAM);
        method.addStatement(NULL_LOCAL_TEMPLATE, fieldName);
        method.nextControlFlow("else if ($N instanceof $T $N)", VALUE_PARAM, WILDCARD_ITERABLE_TYPE, wireListLocal);
        method.addStatement("final $T $N = new $T()", arrayListOfElement, replacementLocal, arrayListOfElement);
        method.beginControlFlow("for (final Object $N: $N)", elementLocal, wireListLocal)
            .addStatement(ADD_ELEMENT_TEMPLATE, replacementLocal,
                PatchValueCoercionDispatcher.coerce(elementType, false, elementLocal))
            .endControlFlow();
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, fieldName, SpringClassNames.COLLECTIONS, replacementLocal);
        method.nextControlFlow(ELSE_BRANCH);
        method.addStatement("throw new $T($S + $N.getClass().getSimpleName())",
            SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
            WHOLE_LIST_VALUE_TYPE_PREFIX + fieldName + WHOLE_LIST_VALUE_TYPE_SUFFIX, VALUE_PARAM);
        method.endControlFlow();
    }

    private static void appendIndexedScalarSetBranch(
        final MethodSpec.Builder method, final String fieldName, final TypeName elementType) {

        final ParameterizedTypeName arrayListOfElement
            = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
        final ParameterizedTypeName listOfElement = ParameterizedTypeName.get(SpringClassNames.LIST, elementType.box());

        method.addStatement("final $T existing = $N != null ? $N : $T.<$T>of()", listOfElement, fieldName, fieldName,
            SpringClassNames.LIST, elementType.box());
        method.addStatement("final $T $N = new $T(existing)", listOfElement, WORKING_LOCAL, arrayListOfElement);
        method.addStatement("final int $N = $T.parseArrayIndexAllowAppend($N[$N + 1], $N.size())", IDX_LOCAL,
            SpringClassNames.JSON_POINTERS, SEGMENTS_PARAM, INDEX_PARAM, WORKING_LOCAL);
        method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUB_PATH_UNDER_SCALAR_PREFIX + fieldName + SUB_PATH_UNDER_SCALAR_SUFFIX)
            .endControlFlow();
        method.beginControlFlow(APPEND_POSITION_GUARD, IDX_LOCAL, WORKING_LOCAL)
            .addStatement(ADD_ELEMENT_TEMPLATE, WORKING_LOCAL,
                PatchValueCoercionDispatcher.coerce(elementType, false, VALUE_PARAM))
            .nextControlFlow(ELSE_IF_INSERT_BRANCH, JsonPatchWalkerEmitter.INSERT_PARAM)
            .addStatement("$N.add($N, $L)", WORKING_LOCAL, IDX_LOCAL,
                PatchValueCoercionDispatcher.coerce(elementType, false, VALUE_PARAM))
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("$N.set($N, $L)", WORKING_LOCAL, IDX_LOCAL,
                PatchValueCoercionDispatcher.coerce(elementType, false, VALUE_PARAM))
            .endControlFlow();
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, fieldName, SpringClassNames.COLLECTIONS, WORKING_LOCAL);
    }

    private static void appendIndexedScalarRemoveBranch(
        final MethodSpec.Builder method, final String fieldName, final TypeName elementType) {

        final ParameterizedTypeName arrayListOfElement
            = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
        final ParameterizedTypeName listOfElement = ParameterizedTypeName.get(SpringClassNames.LIST, elementType.box());
        method.addStatement("final $T $N = new $T($N)", listOfElement, WORKING_LOCAL, arrayListOfElement, fieldName);
        method.addStatement("final int $N = $T.parseArrayIndexExisting($N[$N + 1], $N.size())", IDX_LOCAL,
            SpringClassNames.JSON_POINTERS, SEGMENTS_PARAM, INDEX_PARAM, WORKING_LOCAL);
        method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUB_PATH_UNDER_SCALAR_PREFIX + fieldName + SUB_PATH_UNDER_SCALAR_SUFFIX)
            .endControlFlow();
        method.addStatement("$N.remove($N)", WORKING_LOCAL, IDX_LOCAL);
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, fieldName, SpringClassNames.COLLECTIONS, WORKING_LOCAL);
    }
}
