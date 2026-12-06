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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the entity-level
 * {@code case "field" -> ...} arms of element-collection
 * ({@code @ElementCollection List<X>}) properties — value-typed
 * collections that ARE part of the owning aggregate and therefore
 * patchable per RFC 6902 §4 array semantics, in contrast to
 * relationship collections which always cross an aggregate
 * boundary and route through their own sub-resource endpoints.
 *
 * <p>
 * Supported shapes for {@code X}:
 * </p>
 * <ul>
 * <li>Scalar value types ({@link String}, boxed numerics, temporals,
 * {@link java.util.UUID}, enums, etc.) — element coercion via
 * {@link PatchValueCoercionDispatcher} mirrors the typed-leaf
 * scalar path used for plain fields.</li>
 * <li>Embeddable value objects — sub-paths under the indexed
 * element ({@code /addresses/0/city}) recurse through the per-
 * embeddable set walker emitted by
 * {@link JsonPatchEmbeddableWalkers}; whole-element replacement
 * ({@code replace /addresses/0 {...}}) seeds a fresh embeddable
 * via the per-embeddable deep-merge helper from
 * {@link JsonPatchEmbeddableCases}.</li>
 * </ul>
 *
 * <p>
 * {@code Set<X>}-shaped element-collections are rejected by the
 * JSON Patch walker because {@code Set} has no positional semantics
 * — RFC 6902 array indices ({@code /tags/0}, {@code /tags/-}) are
 * meaningless on a set. Wholesale-replace via JSON Merge Patch
 * (RFC 7396, {@code application/merge-patch+json}) is supported and
 * is the recommended escape hatch — see
 * {@code PatchApplierGenerator.appendMergePatchElementCollectionSetCase}.
 * Convert the field to {@code List<X>} (with {@code @OrderColumn}
 * for JPA stability) only if indexed JSON Patch operations are
 * required.
 * </p>
 *
 * <p>
 * The walker uses {@link dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPointers}
 * for strict RFC 6901 array-index parsing — leading zeros, negative
 * indices, mixed digit/letter tokens, and {@code +}-prefixed tokens
 * are rejected as malformed pointers, not as out-of-range. The
 * append literal {@code "-"} is honoured only on the {@code add}
 * verb (and {@code move}/{@code copy} destinations, which both
 * route through the set walker).
 * </p>
 *
 * <p>
 * Pulled out of {@link JsonPatchWalkerEmitter} so that class stays
 * under PMD's God-Class threshold; co-located with
 * {@link JsonPatchEmbeddableCases} and
 * {@link JsonPatchEmbeddableWalkers} because it shares the
 * embeddable-walker emission pattern for {@code List<Embeddable>}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @see    JsonPatchEmbeddableCases
 * @since  0.9.0
 */
final class JsonPatchElementCollectionCases {

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN = "case $S ->";

    /** Convention name of the local builder variable inside every entity walker. */
    private static final String BUILDER_LOCAL = "builder";

    /** Convention name of the enclosing-target parameter inside every walker. */
    private static final String TARGET_PARAM = "target";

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

    /** Reusable {@code Iterable<?>} parameterised type for the whole-list value pattern match. */
    private static final ParameterizedTypeName WILDCARD_ITERABLE_TYPE
        = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));

    /**
     * Common message prefix for the {@code List<Embeddable>} whole-list rejection (kept until embeddable-list codegen
     * lands).
     */
    private static final String EMB_LIST_REJECT_PREFIX = "Whole-list operation on List<Embeddable> field '/";

    /** Common message suffix for the {@code List<Embeddable>} whole-list rejection. */
    private static final String EMB_LIST_REJECT_SUFFIX = "' is not yet supported — use '/N' or '/-' for indexed access";

    /** Error message prefix when a whole-list value is not a JSON array. */
    private static final String WHOLE_LIST_VALUE_TYPE_PREFIX = "JSON Patch value for whole-list op on '/";

    /** Error message suffix when a whole-list value is not a JSON array. */
    private static final String WHOLE_LIST_VALUE_TYPE_SUFFIX = "' must be a JSON array, got ";

    /** Common message prefix for sub-paths under scalar list elements. */
    private static final String SUB_PATH_UNDER_SCALAR_PREFIX = "Sub-path under scalar list element of '/";

    /** Common message suffix for sub-paths under scalar list elements. */
    private static final String SUB_PATH_UNDER_SCALAR_SUFFIX = "' is not supported — list elements have no sub-fields";

    /** Common message prefix for {@code Set<>}-shaped element-collection rejections. */
    private static final String SET_NOT_SUPPORTED_PREFIX = "JSON Patch on Set-shaped element-collection field '";

    /** Common message suffix for {@code Set<>}-shaped element-collection rejections. */
    private static final String SET_NOT_SUPPORTED_SUFFIX
        = "' is not supported — sets have no positional semantics. Use Merge Patch"
            + " (application/merge-patch+json) to wholesale-replace the set, or convert the field to List<> for"
            + " indexed JSON Patch operations";

    /** Code template for the {@code if (index + 2 < segments.length)} sub-path guard. */
    private static final String SUB_PATH_GUARD = "if ($N + 2 < $N.length)";

    /** Code template for emitting a {@code throw new InvalidPatchOperationException(message)} statement. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Code template for the {@code builder.field(Collections.unmodifiableList(workingList))} statement. */
    private static final String ASSIGN_UNMODIFIABLE_TEMPLATE = "$N.$N($T.unmodifiableList($N))";

    /** Code template for the {@code if (index + 1 >= segments.length)} leaf guard. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Code template for the {@code yield currentList.get(IDX)} statement reused in the read walker. */
    private static final String YIELD_CURRENT_LIST_GET = "yield currentList.get($N)";

    /** Code template for the {@code if (index == workingList.size())} append-position guard. */
    private static final String APPEND_POSITION_GUARD = "if ($N == $N.size())";

    /** Branch keyword shared by the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

    /**
     * Branch template for the {@code else if (insert)} arm distinguishing RFC 6902 add from replace on indexed lists.
     */
    private static final String ELSE_IF_INSERT_BRANCH = "else if ($N)";

    /** Code template for {@code workingList.set(idx, patched)} statements. */
    private static final String SET_PATCHED_TEMPLATE = "$N.set($N, patched)";

    /** Code template for {@code workingList.remove(idx)} statements. */
    private static final String REMOVE_AT_TEMPLATE = "$N.remove($N)";

    /** Code template for the {@code return builder.build()} early return inside whole-list ops. */
    private static final String BUILD_RETURN_STATEMENT = "return $N.build()";

    /** Code template for the {@code builder.field(null)} statement used by whole-list set-null and remove ops. */
    private static final String CLEAR_FIELD_TEMPLATE = "$N.$N(null)";

    /** Code template for the {@code if (!(value instanceof T name))} pattern-match guard reused across the file. */
    private static final String INSTANCEOF_GUARD_TEMPLATE = "if (!($N instanceof $T $N))";

    /** Code template for {@code list.add(coercedValue)} statements inside whole-list and indexed-element flows. */
    private static final String ADD_ELEMENT_TEMPLATE = "$N.add($L)";

    private JsonPatchElementCollectionCases() {

        // Not instantiable
    }

    /**
     * Dispatches the entity-level walker case for a value-
     * collection property — emits the {@code Set<>} rejection arm,
     * the {@code List<>} indexed dispatch for the requested verb,
     * or returns {@code false} when the property is not a
     * parameterised collection.
     *
     * @param  method        the surrounding switch's
     *                       {@link MethodSpec.Builder}.
     * @param  property      the property descriptor.
     * @param  elementLookup lookup from the list element
     *                       {@link TypeName} to its
     *                       {@link EmbeddableTypeInfo}.
     * @param  verb          the verb whose walker case is being
     *                       emitted.
     * @return               {@code true} when the case was
     *                       emitted.
     */
    static boolean tryAppend(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ElementEmbeddableLookup elementLookup,
        final Verb verb) {

        final ParameterizedTypeName collection = asParameterizedCollection(property);

        if (collection == null) {

            return false;
        }

        if (collection.rawType.equals(SpringClassNames.SET)) {

            appendSetShapeRejection(method, property);
            return true;
        }
        final TypeName elementType = collection.typeArguments.get(0);
        final EmbeddableTypeInfo elementEmbeddable = elementLookup.lookup(elementType);

        switch (verb) {

            case SET -> appendListSetCase(method, property, elementType, elementEmbeddable);
            case REMOVE -> appendListRemoveCase(method, property, elementType, elementEmbeddable);
            case READ -> appendListReadCase(method, property, elementType, elementEmbeddable);
            default -> {

                // exhaustive on Verb — kept for checkstyle MissingSwitchDefault
            }
        }
        return true;
    }

    /**
     * Returns the {@link ParameterizedTypeName} of the property's
     * type, or {@code null} when the property is not a parameterised
     * collection (so the caller can fall back to scalar handling).
     *
     * @param  property the property to inspect.
     * @return          the parameterised type, or {@code null}.
     */
    @Nullable
    static ParameterizedTypeName asParameterizedCollection(final PropertyDescriptor property) {

        if (!(property.type() instanceof final ParameterizedTypeName parameterized)
            || parameterized.typeArguments.size() != 1) {

            return null;
        }
        final ClassName raw = parameterized.rawType;

        if (raw.equals(SpringClassNames.LIST) || raw.equals(SpringClassNames.SET)) {

            return parameterized;
        }
        return null;
    }

    /**
     * Emits a {@code case "field" -> { throw ... }} arm rejecting
     * patches to a {@code Set<>}-shaped element-collection — the
     * cleanest signal for users that the framework expects
     * {@code List<>} for indexed PATCH access.
     *
     * @param method   the surrounding switch's
     *                 {@link MethodSpec.Builder}.
     * @param property the {@code Set<>}-shaped property descriptor.
     */
    static void appendSetShapeRejection(final MethodSpec.Builder method, final PropertyDescriptor property) {

        method.addCode("case $S -> throw new $T($S);\n", property.fieldName(),
            SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
            SET_NOT_SUPPORTED_PREFIX + property.fieldName() + SET_NOT_SUPPORTED_SUFFIX);
    }

    /**
     * Emits the entity-level {@code case "field" -> {...}} arm for
     * the JSON Patch set walker covering a {@code List<X>}
     * element-collection property — handles {@code add /tags/N},
     * {@code add /tags/-}, {@code replace /tags/N}, and (for
     * {@code List<Embeddable>}) sub-paths under the indexed element.
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the element-collection property descriptor.
     * @param elementType the list element {@link TypeName}.
     * @param embeddable  the embeddable type info for the element,
     *                    or {@code null} when the element is a
     *                    scalar / enum / temporal / etc.
     */
    static void appendListSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final TypeName elementType,
        final @Nullable EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final String getter = GetterNames.toGetterName(fieldName, property.type());

        method.beginControlFlow(CASE_OPEN, fieldName);
        appendWholeListSetBranch(method, fieldName, elementType, embeddable);
        appendWorkingListLocals(method, getter, elementType);
        appendSetIndexAndDispatch(method, fieldName, elementType, embeddable);
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, BUILDER_LOCAL, fieldName, SpringClassNames.COLLECTIONS,
            WORKING_LOCAL);
        method.endControlFlow();
    }

    /**
     * Emits the entity-level {@code case "field" -> {...}} arm for
     * the JSON Patch remove walker covering a {@code List<X>}
     * element-collection property — handles {@code remove /tags/N}
     * and (for {@code List<Embeddable>}) sub-paths under the
     * indexed element.
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the element-collection property descriptor.
     * @param elementType the list element {@link TypeName}.
     * @param embeddable  the embeddable type info for the element,
     *                    or {@code null} when the element is a
     *                    scalar.
     */
    static void appendListRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final TypeName elementType,
        final @Nullable EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final String getter = GetterNames.toGetterName(fieldName, property.type());

        method.beginControlFlow(CASE_OPEN, fieldName);
        method.beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM);

        if (embeddable == null) {

            method.addStatement(CLEAR_FIELD_TEMPLATE, BUILDER_LOCAL, fieldName)
                .addStatement(BUILD_RETURN_STATEMENT, BUILDER_LOCAL);
        } else {

            method.addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                EMB_LIST_REJECT_PREFIX + fieldName + EMB_LIST_REJECT_SUFFIX);
        }
        method.endControlFlow();
        appendWorkingListLocals(method, getter, elementType);
        appendRemoveIndexAndDispatch(method, fieldName, embeddable);
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, BUILDER_LOCAL, fieldName, SpringClassNames.COLLECTIONS,
            WORKING_LOCAL);
        method.endControlFlow();
    }

    /**
     * Emits the entity-level {@code case "field" -> ...} arm for
     * the JSON Patch read walker covering a {@code List<X>}
     * element-collection property — yields the whole list when
     * the path stops at the field, the indexed element when the
     * next segment is an array index, or recurses into the
     * embeddable's read walker for sub-paths under
     * {@code List<Embeddable>}.
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param property    the element-collection property descriptor.
     * @param elementType the boxed JavaPoet type of the list element,
     *                    used to type the read fallback's empty-list
     *                    witness ({@code List.<X>of()}) so the
     *                    declared local matches the field's
     *                    parameterised return type.
     * @param embeddable  the embeddable type info for the element,
     *                    or {@code null} when the element is a
     *                    scalar.
     */
    static void appendListReadCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final TypeName elementType,
        final @Nullable EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final String getter = GetterNames.toGetterName(fieldName, property.type());
        final ParameterizedTypeName listOfElement = ParameterizedTypeName.get(SpringClassNames.LIST, elementType.box());

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement("yield $N.$N()", TARGET_PARAM, getter)
            .endControlFlow()
            .addStatement("final $T currentList = $N.$N() != null ? $N.$N() : $T.<$T>of()", listOfElement, TARGET_PARAM,
                getter, TARGET_PARAM, getter, SpringClassNames.LIST, elementType.box())
            .addStatement("final int $N = $T.parseArrayIndexExisting($N[$N + 1], currentList.size())", IDX_LOCAL,
                SpringClassNames.JSON_POINTERS, SEGMENTS_PARAM, INDEX_PARAM);

        if (embeddable == null) {

            method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
                .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                    SUB_PATH_UNDER_SCALAR_PREFIX + fieldName + SUB_PATH_UNDER_SCALAR_SUFFIX)
                .endControlFlow();
            method.addStatement(YIELD_CURRENT_LIST_GET, IDX_LOCAL);
        } else {

            final ClassName embType = embeddable.generatedClassName();
            method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
                .addStatement("yield $N(currentList.get($N), $N, $N + 2)",
                    JsonPatchVerbCases.walkerNameForRead(embType.simpleName()), IDX_LOCAL, SEGMENTS_PARAM, INDEX_PARAM)
                .endControlFlow();
            method.addStatement(YIELD_CURRENT_LIST_GET, IDX_LOCAL);
        }
        method.endControlFlow();
    }

    /**
     * Emits the leaf-arm branch for the SET walker covering whole-
     * list operations on a {@code List<X>} element-collection
     * field — the path stops at the field, no array index follows
     * (e.g. {@code add /aliases ["x","y"]} or
     * {@code replace /aliases ["x"]}). For scalar element types,
     * accepts {@code null} (clears the field), accepts any
     * {@code Iterable} (replaces the field with the coerced list),
     * and rejects anything else with HTTP 400. For {@code List<Embeddable>},
     * the whole-list op is rejected — embeddable-list whole-replace
     * needs its own codegen pass.
     *
     * <p>
     * RFC 6902 §4.1 (add) and §4.3 (replace) both treat the
     * whole-list value as a wholesale replacement of the addressed
     * location; the framework collapses both verbs to the same
     * branch since the SET walker is shared between them.
     * </p>
     *
     * @param method      the surrounding switch's
     *                    {@link MethodSpec.Builder}.
     * @param fieldName   the element-collection field name.
     * @param elementType the list element {@link TypeName}.
     * @param embeddable  the embeddable type info for the element,
     *                    or {@code null} when the element is a scalar.
     */
    private static void appendWholeListSetBranch(
        final MethodSpec.Builder method, final String fieldName, final TypeName elementType,
        final @Nullable EmbeddableTypeInfo embeddable) {

        method.beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM);

        if (embeddable != null) {

            method.addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                EMB_LIST_REJECT_PREFIX + fieldName + EMB_LIST_REJECT_SUFFIX);
            method.endControlFlow();
            return;
        }
        final String wireListLocal = "wireList";
        final String elementLocal = "wireElement";
        final String replacementLocal = "replacement";
        final ParameterizedTypeName arrayListOfElement
            = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
        method.beginControlFlow("if ($N == null)", VALUE_PARAM)
            .addStatement(CLEAR_FIELD_TEMPLATE, BUILDER_LOCAL, fieldName)
            .addStatement(BUILD_RETURN_STATEMENT, BUILDER_LOCAL)
            .endControlFlow();
        method.beginControlFlow(INSTANCEOF_GUARD_TEMPLATE, VALUE_PARAM, WILDCARD_ITERABLE_TYPE, wireListLocal)
            .addStatement("throw new $T($S + $N.getClass().getSimpleName())",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                WHOLE_LIST_VALUE_TYPE_PREFIX + fieldName + WHOLE_LIST_VALUE_TYPE_SUFFIX, VALUE_PARAM)
            .endControlFlow();
        method.addStatement("final $T $N = new $T()", arrayListOfElement, replacementLocal, arrayListOfElement);
        method.beginControlFlow("for (final Object $N: $N)", elementLocal, wireListLocal)
            .addStatement(ADD_ELEMENT_TEMPLATE, replacementLocal,
                PatchValueCoercionDispatcher.coerce(elementType, false, elementLocal))
            .endControlFlow();
        method.addStatement(ASSIGN_UNMODIFIABLE_TEMPLATE, BUILDER_LOCAL, fieldName, SpringClassNames.COLLECTIONS,
            replacementLocal);
        method.addStatement(BUILD_RETURN_STATEMENT, BUILDER_LOCAL);
        method.endControlFlow();
    }

    private static
        void appendWorkingListLocals(final MethodSpec.Builder method, final String getter, final TypeName elementType) {

        final ParameterizedTypeName arrayListOfElement
            = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
        final ParameterizedTypeName listOfElement = ParameterizedTypeName.get(SpringClassNames.LIST, elementType.box());

        method.addStatement("final $T existing = $N.$N() != null ? $N.$N() : $T.<$T>of()", listOfElement, TARGET_PARAM,
            getter, TARGET_PARAM, getter, SpringClassNames.LIST, elementType.box());
        method.addStatement("final $T $N = new $T(existing)", listOfElement, WORKING_LOCAL, arrayListOfElement);
    }

    private static void appendSetIndexAndDispatch(
        final MethodSpec.Builder method, final String fieldName, final TypeName elementType,
        final @Nullable EmbeddableTypeInfo embeddable) {

        method.addStatement("final int $N = $T.parseArrayIndexAllowAppend($N[$N + 1], $N.size())", IDX_LOCAL,
            SpringClassNames.JSON_POINTERS, SEGMENTS_PARAM, INDEX_PARAM, WORKING_LOCAL);

        if (embeddable == null) {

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
        } else {

            appendSetEmbeddableElementDispatch(method, embeddable);
        }
    }

    private static
        void appendSetEmbeddableElementDispatch(final MethodSpec.Builder method, final EmbeddableTypeInfo embeddable) {

        final ClassName embType = embeddable.generatedClassName();
        final String embSimple = embType.simpleName();
        method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM);
        appendEmbeddableSubPathBranch(method, embType, embSimple);
        method.nextControlFlow(ELSE_BRANCH);
        appendEmbeddableLeafReplaceBranch(method, embType, embSimple);
        method.endControlFlow();
    }

    private static void appendEmbeddableSubPathBranch(
        final MethodSpec.Builder method, final ClassName embType, final String embSimple) {

        method
            .addStatement("final $T currentEmbeddable = $N < $N.size() ? $N.get($N) : new $T()", embType, IDX_LOCAL,
                WORKING_LOCAL, WORKING_LOCAL, IDX_LOCAL, embType)
            .addStatement("final $T patched = $N(currentEmbeddable, $N, $N + 2, $N, $N)", embType,
                JsonPatchVerbCases.walkerNameForSet(embSimple), SEGMENTS_PARAM, INDEX_PARAM, VALUE_PARAM,
                JsonPatchWalkerEmitter.INSERT_PARAM)
            .beginControlFlow(APPEND_POSITION_GUARD, IDX_LOCAL, WORKING_LOCAL)
            .addStatement("$N.add(patched)", WORKING_LOCAL)
            .nextControlFlow(ELSE_IF_INSERT_BRANCH, JsonPatchWalkerEmitter.INSERT_PARAM)
            .addStatement("$N.add($N, patched)", WORKING_LOCAL, IDX_LOCAL)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(SET_PATCHED_TEMPLATE, WORKING_LOCAL, IDX_LOCAL)
            .endControlFlow();
    }

    private static void appendEmbeddableLeafReplaceBranch(
        final MethodSpec.Builder method, final ClassName embType, final String embSimple) {

        final String mapLocal = "elementMap";
        final String errorMessage = "JSON Patch value for embeddable list element must be an object, got ";
        method
            .beginControlFlow(INSTANCEOF_GUARD_TEMPLATE, VALUE_PARAM, JsonPatchEmbeddableCases.WILDCARD_MAP_TYPE,
                mapLocal)
            .addStatement("throw new $T($S + ($N == null ? $S : $N.getClass().getSimpleName()))",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, errorMessage, VALUE_PARAM, "null", VALUE_PARAM)
            .endControlFlow();
        method.addStatement("final $T replacement = $N(new $T(), $N)", embType,
            JsonPatchEmbeddableCases.deepMergeHelperName(embSimple), embType, mapLocal);
        method.beginControlFlow(APPEND_POSITION_GUARD, IDX_LOCAL, WORKING_LOCAL)
            .addStatement("$N.add(replacement)", WORKING_LOCAL)
            .nextControlFlow(ELSE_IF_INSERT_BRANCH, JsonPatchWalkerEmitter.INSERT_PARAM)
            .addStatement("$N.add($N, replacement)", WORKING_LOCAL, IDX_LOCAL)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("$N.set($N, replacement)", WORKING_LOCAL, IDX_LOCAL)
            .endControlFlow();
    }

    private static void appendRemoveIndexAndDispatch(
        final MethodSpec.Builder method, final String fieldName, final @Nullable EmbeddableTypeInfo embeddable) {

        method.addStatement("final int $N = $T.parseArrayIndexExisting($N[$N + 1], $N.size())", IDX_LOCAL,
            SpringClassNames.JSON_POINTERS, SEGMENTS_PARAM, INDEX_PARAM, WORKING_LOCAL);

        if (embeddable == null) {

            appendScalarElementRemove(method, fieldName);
            return;
        }
        appendEmbeddableElementRemove(method, embeddable);
    }

    private static void appendScalarElementRemove(final MethodSpec.Builder method, final String fieldName) {

        method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                SUB_PATH_UNDER_SCALAR_PREFIX + fieldName + SUB_PATH_UNDER_SCALAR_SUFFIX)
            .endControlFlow();
        method.addStatement(REMOVE_AT_TEMPLATE, WORKING_LOCAL, IDX_LOCAL);
    }

    private static
        void appendEmbeddableElementRemove(final MethodSpec.Builder method, final EmbeddableTypeInfo embeddable) {

        final ClassName embType = embeddable.generatedClassName();
        method.beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement("final $T currentEmbeddable = $N.get($N)", embType, WORKING_LOCAL, IDX_LOCAL)
            .addStatement("final $T patched = $N(currentEmbeddable, $N, $N + 2)", embType,
                JsonPatchVerbCases.walkerNameForRemove(embType.simpleName()), SEGMENTS_PARAM, INDEX_PARAM)
            .addStatement(SET_PATCHED_TEMPLATE, WORKING_LOCAL, IDX_LOCAL)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(REMOVE_AT_TEMPLATE, WORKING_LOCAL, IDX_LOCAL)
            .endControlFlow();
    }

    /**
     * Element-type lookup function shared by the per-verb
     * dispatch helpers — given the list element {@link TypeName},
     * returns the {@link EmbeddableTypeInfo} for the element when
     * it is an embeddable, or {@code null} when the element is a
     * scalar / enum / temporal / etc.
     */
    @FunctionalInterface
    interface ElementEmbeddableLookup {

        /**
         * Returns the embeddable type info for a list element, or
         * {@code null}.
         *
         * @param  elementType the list element {@link TypeName}.
         * @return             the embeddable type info, or
         *                     {@code null}.
         */
        @Nullable
        EmbeddableTypeInfo lookup(TypeName elementType);
    }

    /**
     * Distinguishes the three walker verbs whose entity-level
     * value-collection case is dispatched through {@link #tryAppend}.
     */
    enum Verb {

        /** Set walker case — handles {@code add /tags/N}, {@code add /tags/-}, {@code replace /tags/N}. */
        SET,

        /** Remove walker case — handles {@code remove /tags/N}. */
        REMOVE,

        /** Read walker case — handles {@code copy} / {@code move} / {@code test} reads. */
        READ
    }
}
