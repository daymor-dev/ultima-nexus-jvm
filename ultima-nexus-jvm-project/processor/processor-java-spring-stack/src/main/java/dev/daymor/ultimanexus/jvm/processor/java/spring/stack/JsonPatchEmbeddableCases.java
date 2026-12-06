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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the JSON Patch / Merge Patch walker's
 * embeddable handling — both the entity-level {@code case "field"
 * -> ...} arms and the per-embeddable deep-merge / sub-path
 * walker bodies.
 *
 * <p>
 * The embeddable model is a plain class with private fields, an
 * all-args constructor, and {@code getX()} accessors (no builder).
 * That means embeddable mutations cannot use the {@code toBuilder()
 * / build()} pattern that the entity walker relies on; instead the
 * helpers here read the current state into locals, mutate the
 * local matching the patched segment, and reconstruct the
 * embeddable through its all-args constructor.
 * </p>
 *
 * <p>
 * Pulled out of {@link JsonPatchWalkerEmitter} so that class stays
 * under PMD's God-Class threshold.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class JsonPatchEmbeddableCases {

    /** Reusable {@code Map<?, ?>} type used for deep-merge helper bodies — also reused by the embeddable walker. */
    static final ParameterizedTypeName WILDCARD_MAP_TYPE = ParameterizedTypeName.get(ClassName.get(Map.class),
        WildcardTypeName.subtypeOf(Object.class), WildcardTypeName.subtypeOf(Object.class));

    /** Reusable {@code Iterable<?>} parameterised type for the whole-list value pattern match. */
    private static final ParameterizedTypeName ITERABLE_WILDCARD_TYPE
        = ParameterizedTypeName.get(ClassName.get(Iterable.class), WildcardTypeName.subtypeOf(Object.class));

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN = "case $S ->";

    /** Code template for the {@code if (index + 1 >= segments.length)} guard. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Branch keyword shared by the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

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

    /** Code template for setting a local variable to {@code null}. */
    private static final String NULL_LOCAL_TEMPLATE = "$N = null";

    /** Code template for the {@code case "field" -> throw new InvalidPatchOperationException(message);} arm. */
    private static final String CASE_THROW_TEMPLATE = "case $S -> throw new $T($S);\n";

    /** Convention name of the merge-patch map parameter inside the deep-merge helper. */
    private static final String PATCH_PARAM = "patch";

    /** Convention name of the entry iterator variable inside the deep-merge helper. */
    private static final String ENTRY_LOCAL = "entry";

    /** Convention name of the field-name local variable inside the deep-merge helper. */
    private static final String NAME_LOCAL = "name";

    /**
     * Convention name of the entry value local variable inside the deep-merge helper (same string as VALUE_PARAM by
     * design).
     */
    private static final String VALUE_LOCAL = VALUE_PARAM;

    /** Common prefix for the per-embeddable deep-merge helper method name. */
    private static final String DEEP_MERGE_PREFIX = "applyMergePatchOn";

    /** Code template for the {@code else if (X instanceof T name)} arm shared by embeddable cases. */
    private static final String ELSE_IF_INSTANCEOF_TEMPLATE = "else if ($N instanceof $T $N)";

    /**
     * Code template for the {@code throw new InvalidPatchOperationException(message + value.getClass()...)} statement.
     */
    private static final String THROW_WITH_TYPE_TEMPLATE = "throw new $T($S + $N.getClass().getSimpleName())";

    /** Common prefix for the {@code Merge Patch value for embeddable field 'X'} error messages. */
    private static final String MERGE_PATCH_FIELD_PREFIX = "Merge Patch value for embeddable field '";

    /** Common suffix shared by the "must be an object or null" error messages. */
    private static final String OBJECT_OR_NULL_SUFFIX = "' must be an object or null, got ";

    /** Code template for the {@code if (X == null)} guard shared by every embeddable case. */
    private static final String NULL_GUARD_TEMPLATE = "if ($N == null)";

    /** Code template for clearing a builder field with {@code builder.field(null)}. */
    private static final String NULL_BUILDER_TEMPLATE = "$N.$N(null)";

    /** Common phrase shared by "' on " infix error messages. */
    private static final String ON_OWNER_INFIX = "' on ";

    private JsonPatchEmbeddableCases() {

        // Not instantiable
    }

    /**
     * Returns the per-embeddable deep-merge helper method name —
     * {@code applyMergePatchOn{EmbeddableSimpleName}}.
     *
     * @param  embeddableSimpleName the embeddable simple name.
     * @return                      the helper method name.
     */
    static String deepMergeHelperName(final String embeddableSimpleName) {

        return DEEP_MERGE_PREFIX + embeddableSimpleName;
    }

    /**
     * Emits the entity-level {@code case "field" -> {...}} arm for
     * the JSON Patch set walker covering an embeddable property —
     * dispatches to the deep-merge helper when the path stops at
     * the embeddable boundary (RFC 6902 §4.3 whole-replace), and
     * recurses into the per-embeddable sub-path walker for deeper
     * paths (auto-creating the intermediate when {@code null}, per
     * RFC 6902 §4.1).
     *
     * <p>
     * Generated parameter names follow the conventions defined by
     * the parent walker: {@code builder} for the builder local,
     * {@code target} for the enclosing entity, {@code segments} /
     * {@code index} for the path cursor, and {@code value} for
     * the raw JSON value.
     * </p>
     *
     * @param method     the surrounding switch's
     *                   {@link MethodSpec.Builder}.
     * @param property   the embeddable property descriptor.
     * @param embeddable the embeddable type info.
     */
    static void appendSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final ClassName embType = embeddable.generatedClassName();
        final String getter = GetterNames.toGetterName(fieldName, property.type());
        final String mapLocal = "replaceMap";
        final String errorMessage = "JSON Patch value for embeddable field '" + fieldName + OBJECT_OR_NULL_SUFFIX;

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .beginControlFlow(NULL_GUARD_TEMPLATE, VALUE_PARAM)
            .addStatement(NULL_BUILDER_TEMPLATE, BUILDER_LOCAL, fieldName)
            .nextControlFlow(ELSE_IF_INSTANCEOF_TEMPLATE, VALUE_PARAM, WILDCARD_MAP_TYPE, mapLocal)
            .addStatement("$N.$N($N(null, $N))", BUILDER_LOCAL, fieldName, deepMergeHelperName(embType.simpleName()),
                mapLocal)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_WITH_TYPE_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, errorMessage,
                VALUE_PARAM)
            .endControlFlow()
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("final $T currentEmbeddable = $N.$N() != null ? $N.$N() : $L", embType, TARGET_PARAM, getter,
                TARGET_PARAM, getter, EmbeddableInstantiation.blankInstance(embeddable))
            .addStatement("$N.$N($N(currentEmbeddable, $N, $N + 1, $N, $N))", BUILDER_LOCAL, fieldName,
                JsonPatchVerbCases.walkerNameForSet(embType.simpleName()), SEGMENTS_PARAM, INDEX_PARAM, VALUE_PARAM,
                JsonPatchWalkerEmitter.INSERT_PARAM)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits the entity-level {@code case "field" -> {...}} arm for
     * the JSON Patch remove walker covering an embeddable property
     * — sets the field to {@code null} when the path ends at the
     * embeddable boundary, otherwise recurses into the per-
     * embeddable sub-path remove walker (no auto-create on
     * {@code remove} — null intermediate is treated as a no-op).
     *
     * @param method     the surrounding switch's
     *                   {@link MethodSpec.Builder}.
     * @param property   the embeddable property descriptor.
     * @param embeddable the embeddable type info.
     */
    static void appendRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final ClassName embType = embeddable.generatedClassName();
        final String getter = GetterNames.toGetterName(fieldName, property.type());

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(NULL_BUILDER_TEMPLATE, BUILDER_LOCAL, fieldName)
            .nextControlFlow(ELSE_BRANCH)
            .beginControlFlow("if ($N.$N() != null)", TARGET_PARAM, getter)
            .addStatement("$N.$N($N($N.$N(), $N, $N + 1))", BUILDER_LOCAL, fieldName,
                JsonPatchVerbCases.walkerNameForRemove(embType.simpleName()), TARGET_PARAM, getter, SEGMENTS_PARAM,
                INDEX_PARAM)
            .endControlFlow()
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits the entity-level {@code case "field" -> ...} arm for
     * the JSON Patch read walker covering an embeddable property —
     * recurses into the per-embeddable read walker.
     *
     * @param method     the surrounding switch's
     *                   {@link MethodSpec.Builder}.
     * @param property   the embeddable property descriptor.
     * @param embeddable the embeddable type info.
     * @param getter     the embeddable getter name on
     *                   {@code target}.
     */
    static void appendReadCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo embeddable,
        final String getter) {

        method.addCode("case $S -> $N.$N() == null ? null : $N($N.$N(), $N, $N + 1);\n", property.fieldName(),
            TARGET_PARAM, getter, JsonPatchVerbCases.walkerNameForRead(embeddable.generatedClassName().simpleName()),
            TARGET_PARAM, getter, SEGMENTS_PARAM, INDEX_PARAM);
    }

    /**
     * Emits the {@code case "field" -> { ... }} arm for the
     * Merge Patch (RFC 7396) walker on an embeddable property —
     * delegates to the per-embeddable deep-merge helper when the
     * value is an object, clears the field when the value is
     * {@code null}, and rejects non-object non-null values with a
     * clean diagnostic.
     *
     * @param method     the surrounding switch's
     *                   {@link MethodSpec.Builder}.
     * @param property   the embeddable property descriptor.
     * @param embeddable the embeddable type info.
     */
    static void appendMergePatchCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo embeddable) {

        final String fieldName = property.fieldName();
        final ClassName embType = embeddable.generatedClassName();
        final String mergeValueLocal = "mergeValue";
        final String mergeMapLocal = "mergeMap";

        final String errorMessage = MERGE_PATCH_FIELD_PREFIX + fieldName + OBJECT_OR_NULL_SUFFIX;

        method.beginControlFlow(CASE_OPEN, fieldName)
            .addStatement("final $T $N = $N", Object.class, mergeValueLocal, VALUE_LOCAL)
            .beginControlFlow(NULL_GUARD_TEMPLATE, mergeValueLocal)
            .addStatement(NULL_BUILDER_TEMPLATE, BUILDER_LOCAL, fieldName)
            .nextControlFlow(ELSE_IF_INSTANCEOF_TEMPLATE, mergeValueLocal, WILDCARD_MAP_TYPE, mergeMapLocal)
            .addStatement("$N.$N($N($N.$N(), $N))", BUILDER_LOCAL, fieldName, deepMergeHelperName(embType.simpleName()),
                TARGET_PARAM, GetterNames.toGetterName(fieldName, property.type()), mergeMapLocal)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_WITH_TYPE_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, errorMessage,
                mergeValueLocal)
            .endControlFlow()
            .endControlFlow();
    }

    /**
     * Emits the per-embeddable deep-merge helper —
     * {@code applyMergePatchOn{Embeddable}(target, patch)} — that
     * walks the patch map's entries, dispatching scalar fields
     * through {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchValueCoercion},
     * recursing through nested embeddable fields, and rejecting
     * relationship / collection fields with a clean diagnostic.
     *
     * @param  embeddable      the embeddable type info.
     * @param  check           the configured pointer-check policy
     *                         (drives the unknown-key default arm).
     * @param  embeddableInfos lookup from a property type to its
     *                         {@link EmbeddableTypeInfo} — used to
     *                         recurse through nested embeddables.
     * @return                 the generated helper method.
     */
    static MethodSpec buildDeepMergeHelper(
        final EmbeddableTypeInfo embeddable, final PointerCheck check, final EmbeddableLookup embeddableInfos) {

        final ClassName embType = embeddable.generatedClassName();
        final String embSimple = embType.simpleName();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(deepMergeHelperName(embSimple))
            .addModifiers(Modifier.PRIVATE)
            .returns(embType)
            .addParameter(buildNullableTargetParam(embType))
            .addParameter(ParameterSpec.builder(WILDCARD_MAP_TYPE, PATCH_PARAM).addModifiers(Modifier.FINAL).build());

        declareFieldLocals(method, embeddable);

        method.beginControlFlow("for (final var $N : $N.entrySet())", ENTRY_LOCAL, PATCH_PARAM)
            .addStatement("final $T $N = ($T) $N.getKey()", String.class, NAME_LOCAL, String.class, ENTRY_LOCAL)
            .addStatement("final $T $N = $N.getValue()", Object.class, VALUE_LOCAL, ENTRY_LOCAL)
            .beginControlFlow("switch ($N)", NAME_LOCAL);

        for (final PropertyDescriptor nested: embeddable.properties()) {

            appendDeepMergeFieldCase(method, nested, embeddableInfos, embSimple);
        }
        appendDeepMergeUnknownKeyDefault(method, embSimple, check);
        method.endControlFlow();
        method.endControlFlow();

        appendCtorReturn(method, embeddable);
        return method.build();
    }

    private static ParameterSpec buildNullableTargetParam(final ClassName embType) {

        return ParameterSpec.builder(embType, TARGET_PARAM)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static void declareFieldLocals(final MethodSpec.Builder method, final EmbeddableTypeInfo embeddable) {

        for (final PropertyDescriptor nested: embeddable.properties()) {

            if (isCollectionRelationship(nested)) {

                continue;
            }
            final String getter = EmbeddableInstantiation.accessorName(embeddable, nested);
            method.addStatement("$T $N = $N != null ? $N.$N() : null", nested.type(), nested.fieldName(), TARGET_PARAM,
                TARGET_PARAM, getter);
        }
    }

    private static void appendCtorReturn(final MethodSpec.Builder method, final EmbeddableTypeInfo embeddable) {

        final StringBuilder ctorArgs = new StringBuilder();
        boolean first = true;

        for (final PropertyDescriptor nested: embeddable.properties()) {

            if (isCollectionRelationship(nested)) {

                continue;
            }

            if (!first) {

                ctorArgs.append(", ");
            }
            ctorArgs.append(nested.fieldName());
            first = false;
        }

        if (first) {

            method.addStatement("return $L", EmbeddableInstantiation.blankInstance(embeddable));
        } else {

            method.addStatement("return new $T($L)", embeddable.generatedClassName(), ctorArgs.toString());
        }
    }

    private static void appendDeepMergeFieldCase(
        final MethodSpec.Builder method, final PropertyDescriptor nested, final EmbeddableLookup embeddableInfos,
        final String ownerSimpleName) {

        if (isCollectionRelationship(nested)) {

            return;
        }
        final EmbeddableTypeInfo nestedEmb = embeddableInfos.lookup(nested);

        if (nestedEmb != null) {

            appendDeepMergeNestedEmbeddableCase(method, nested, nestedEmb, ownerSimpleName);
            return;
        }

        if (appendDeepMergeRelationshipOrElementCollection(method, nested, ownerSimpleName)) {

            return;
        }
        method.addCode("case $S -> $N = $L;\n", nested.fieldName(), nested.fieldName(),
            PatchValueCoercionDispatcher.coerce(nested.type(), nested.isEnum(), VALUE_LOCAL));
    }

    private static boolean appendDeepMergeRelationshipOrElementCollection(
        final MethodSpec.Builder method, final PropertyDescriptor nested, final String ownerSimpleName) {

        if (nested.isRelationship()) {

            method.addCode(CASE_THROW_TEMPLATE, nested.fieldName(), SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Merge Patch on relationship field '"
                    + nested.fieldName()
                    + "' inside embeddable '"
                    + ownerSimpleName
                    + "' is not supported — PATCH the related resource directly via its own endpoint");
            return true;
        }
        return appendDeepMergeElementCollectionCase(method, nested, ownerSimpleName);
    }

    private static boolean appendDeepMergeElementCollectionCase(
        final MethodSpec.Builder method, final PropertyDescriptor nested, final String ownerSimpleName) {

        final ParameterizedTypeName collection = JsonPatchElementCollectionCases.asParameterizedCollection(nested);

        if (collection == null) {

            return false;
        }

        final TypeName elementType = collection.typeArguments.get(0);
        final String fieldName = nested.fieldName();
        final String wireListLocal = "wireList";
        final String elementLocal = "wireElement";
        final String replacementLocal = "replacement";
        final boolean isSet = collection.rawType.equals(SpringClassNames.SET);
        final ParameterizedTypeName replacementType;
        final String wrapMethod;

        if (isSet) {

            replacementType = ParameterizedTypeName.get(ClassName.get(LinkedHashSet.class), elementType.box());
            wrapMethod = "unmodifiableSet";
        } else {

            replacementType = ParameterizedTypeName.get(SpringClassNames.ARRAY_LIST, elementType.box());
            wrapMethod = "unmodifiableList";
        }

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(NULL_GUARD_TEMPLATE, VALUE_LOCAL)
            .addStatement(NULL_LOCAL_TEMPLATE, fieldName)
            .nextControlFlow(ELSE_IF_INSTANCEOF_TEMPLATE, VALUE_LOCAL, ITERABLE_WILDCARD_TYPE, wireListLocal)
            .addStatement("final $T $N = new $T()", replacementType, replacementLocal, replacementType)
            .beginControlFlow("for (final Object $N: $N)", elementLocal, wireListLocal)
            .addStatement("$N.add($L)", replacementLocal,
                PatchValueCoercionDispatcher.coerce(elementType, false, elementLocal))
            .endControlFlow()
            .addStatement("$N = $T.$N($N)", fieldName, SpringClassNames.COLLECTIONS, wrapMethod, replacementLocal)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_WITH_TYPE_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Merge Patch value for element-collection field '"
                    + fieldName
                    + ON_OWNER_INFIX
                    + ownerSimpleName
                    + " must be a JSON array or null, got ",
                VALUE_LOCAL)
            .endControlFlow()
            .endControlFlow();
        return true;
    }

    private static void appendDeepMergeNestedEmbeddableCase(
        final MethodSpec.Builder method, final PropertyDescriptor nested, final EmbeddableTypeInfo nestedEmb,
        final String ownerSimpleName) {

        final String fieldName = nested.fieldName();
        final ClassName nestedType = nestedEmb.generatedClassName();
        final String nestedMergeMapLocal = "nestedMergeMap";

        final String errorMessage = MERGE_PATCH_FIELD_PREFIX
            + fieldName
            + ON_OWNER_INFIX
            + ownerSimpleName
            + " must be an object or null, got ";

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(NULL_GUARD_TEMPLATE, VALUE_LOCAL)
            .addStatement(NULL_LOCAL_TEMPLATE, fieldName)
            .nextControlFlow(ELSE_IF_INSTANCEOF_TEMPLATE, VALUE_LOCAL, WILDCARD_MAP_TYPE, nestedMergeMapLocal)
            .addStatement("$N = $N($N, $N)", fieldName, deepMergeHelperName(nestedType.simpleName()), fieldName,
                nestedMergeMapLocal)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_WITH_TYPE_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, errorMessage,
                VALUE_LOCAL)
            .endControlFlow()
            .endControlFlow();
    }

    private static void appendDeepMergeUnknownKeyDefault(
        final MethodSpec.Builder method, final String embeddableSimpleName, final PointerCheck check) {

        if (check == PointerCheck.STRICT) {

            method.addCode("default -> throw new $T($S + $N + $S);\n",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, "Merge Patch references unknown field '",
                NAME_LOCAL, ON_OWNER_INFIX + embeddableSimpleName);
        } else {

            method.addCode("default -> {\n    // PointerCheck.LENIENT — silently ignore unknown key on "
                + embeddableSimpleName
                + "\n}\n");
        }
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }

    /**
     * Functional contract for resolving a property to its
     * {@link EmbeddableTypeInfo}. Implemented by the parent walker
     * which has visibility into both the entity and the
     * source-vs-generated embeddable lookup tables.
     */
    @FunctionalInterface
    interface EmbeddableLookup {

        /**
         * Returns the {@link EmbeddableTypeInfo} for the given
         * property, or {@code null} if the property is not an
         * embeddable.
         *
         * @param  property the property to look up.
         * @return          the embeddable type info, or
         *                  {@code null}.
         */
        @Nullable
        EmbeddableTypeInfo lookup(PropertyDescriptor property);
    }
}
