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
import java.util.function.BiConsumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the per-embeddable JSON Patch
 * {@code set} / {@code remove} walker bodies — the recursive
 * counterparts of the entity-level walker emitted by
 * {@link JsonPatchWalkerEmitter}.
 *
 * <p>
 * The embeddable model is a plain class with private fields, an
 * all-args constructor, and {@code getX()} accessors. Embeddable
 * walkers therefore cannot use the {@code target.toBuilder()}
 * pattern that the entity walker uses; instead the helpers here
 * read each field into a local, mutate the local matching the
 * patched segment, and reconstruct the embeddable through its
 * all-args constructor.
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
final class JsonPatchEmbeddableWalkers {

    /** Generated parameter name for the existing target embeddable. */
    private static final String TARGET_PARAM = "target";

    /** Generated parameter name for the segment array. */
    private static final String SEGMENTS_PARAM = "segments";

    /** Generated parameter name for the current segment index. */
    private static final String INDEX_PARAM = "index";

    /** Generated parameter name for the JSON Patch operation value payload. */
    private static final String VALUE_PARAM = "value";

    /** Code template for emitting a {@code throw} statement with a fixed message. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN_TEMPLATE = "case $S ->";

    /** Code template for the {@code if (index + 1 >= segments.length)} leaf guard. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Branch keyword shared by the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

    /** Code template for setting a local variable to {@code null}. */
    private static final String NULL_LOCAL_TEMPLATE = "$N = null";

    /** Code template for the {@code case "field" -> throw new InvalidPatchOperationException(message);} arm. */
    private static final String CASE_THROW_TEMPLATE = "case $S -> throw new $T($S);\n";

    /** Code template for the index-past-end guard at the top of every walker. */
    private static final String INDEX_PAST_END_GUARD = "if ($N >= $N.length)";

    /** Code template for the switch on the current segment shared by every walker. */
    private static final String SWITCH_ON_SEGMENT = "switch ($N[$N])";

    /** Common suffix shared by the "is handled at the parent walker" error messages. */
    private static final String PARENT_WALKER_SUFFIX = " is handled at the parent walker — sub-path expected";

    /** Common phrase shared by the "inside embeddable" relationship-rejection error messages. */
    private static final String INSIDE_EMBEDDABLE_PHRASE = "' inside embeddable '";

    /** Common phrase shared by the "is not supported" suffixes. */
    private static final String NOT_SUPPORTED_SUFFIX = " is not supported";

    /** Common phrase shared by the {@code "' on "} infix in error messages. */
    private static final String ON_OWNER_INFIX = "' on ";

    /** Common prefix shared by the "JSON Patch on relationship field" error messages. */
    private static final String RELATIONSHIP_FIELD_PREFIX = "JSON Patch on relationship field '";

    /** Code template for the {@code if (X == null)} guard. */
    private static final String NULL_GUARD_TEMPLATE = "if ($N == null)";

    private JsonPatchEmbeddableWalkers() {

        // Not instantiable
    }

    /**
     * Emits the per-embeddable {@code set} walker — recursive
     * counterpart of the entity walker for sub-path JSON Patch
     * operations whose target lives inside the embeddable.
     *
     * @param  info               the embeddable type info.
     * @param  properties         the embeddable's applicable
     *                            properties.
     * @param  ownerSimpleName    the embeddable simple name.
     * @param  lookup             lookup from a property type to
     *                            its {@link EmbeddableTypeInfo}.
     * @param  elementLookup      lookup from a list element
     *                            {@link com.squareup.javapoet.TypeName}
     *                            to its {@link EmbeddableTypeInfo}
     *                            — drives the
     *                            {@code List<Embeddable>} rejection
     *                            in nested element-collection
     *                            handling.
     * @param  unknownPathDefault sink that emits the unknown-
     *                            path default arm respecting the
     *                            configured pointer-check policy.
     * @return                    the generated walker method.
     */
    static MethodSpec buildSetWalker(
        final EmbeddableTypeInfo info, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup,
        final BiConsumer<MethodSpec.Builder, String> unknownPathDefault) {

        final ClassName ownerType = info.generatedClassName();
        final MethodSpec.Builder method = MethodSpec.methodBuilder(JsonPatchVerbCases.walkerNameForSet(ownerSimpleName))
            .addModifiers(Modifier.PRIVATE)
            .returns(ownerType)
            .addParameter(ParameterSpec.builder(ownerType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, VALUE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(boolean.class, JsonPatchWalkerEmitter.INSERT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Whole-embeddable replace of " + ownerSimpleName + PARENT_WALKER_SUFFIX)
            .endControlFlow();

        declareFieldLocals(method, info, properties);
        method.beginControlFlow(SWITCH_ON_SEGMENT, SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendSetCase(method, property, ownerSimpleName, lookup, elementLookup);
        }
        unknownPathDefault.accept(method, ownerSimpleName);
        method.endControlFlow();
        appendCtorReturn(method, info, properties);
        return method.build();
    }

    /**
     * Emits the per-embeddable {@code remove} walker.
     *
     * @param  info               the embeddable type info.
     * @param  properties         the embeddable's applicable
     *                            properties.
     * @param  ownerSimpleName    the embeddable simple name.
     * @param  lookup             lookup from a property type to
     *                            its {@link EmbeddableTypeInfo}.
     * @param  elementLookup      lookup from a list element
     *                            {@link com.squareup.javapoet.TypeName}
     *                            to its {@link EmbeddableTypeInfo}
     *                            — drives the
     *                            {@code List<Embeddable>} rejection
     *                            in nested element-collection
     *                            handling.
     * @param  unknownPathDefault sink that emits the unknown-
     *                            path default arm respecting the
     *                            configured pointer-check policy.
     * @return                    the generated walker method.
     */
    static MethodSpec buildRemoveWalker(
        final EmbeddableTypeInfo info, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup,
        final BiConsumer<MethodSpec.Builder, String> unknownPathDefault) {

        final ClassName ownerType = info.generatedClassName();
        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(JsonPatchVerbCases.walkerNameForRemove(ownerSimpleName))
                .addModifiers(Modifier.PRIVATE)
                .returns(ownerType)
                .addParameter(ParameterSpec.builder(ownerType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(
                    ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Whole-embeddable remove of " + ownerSimpleName + PARENT_WALKER_SUFFIX)
            .endControlFlow();

        declareFieldLocals(method, info, properties);
        method.beginControlFlow(SWITCH_ON_SEGMENT, SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendRemoveCase(method, property, ownerSimpleName, lookup, elementLookup);
        }
        unknownPathDefault.accept(method, ownerSimpleName);
        method.endControlFlow();
        appendCtorReturn(method, info, properties);
        return method.build();
    }

    private static void appendSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        if (handleNonScalarSet(method, property, ownerSimpleName, lookup, elementLookup)) {

            return;
        }
        final String fieldName = property.fieldName();
        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement("$N = $L", fieldName,
                PatchValueCoercionDispatcher.coerce(property.type(), property.isEnum(), VALUE_PARAM))
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "JSON Patch sub-path under scalar field '"
                    + fieldName
                    + ON_OWNER_INFIX
                    + ownerSimpleName
                    + NOT_SUPPORTED_SUFFIX)
            .endControlFlow()
            .endControlFlow();
    }

    private static boolean handleNonScalarSet(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        if (isCollectionRelationship(property)) {

            return true;
        }
        final EmbeddableTypeInfo nested = lookup.lookup(property);

        if (nested != null) {

            appendNestedSetCase(method, property, nested);
            return true;
        }
        return JsonPatchEmbeddableElementCollectionCases.tryAppendSet(method, property, elementLookup)
            || appendInvalidSetField(method, property, ownerSimpleName);
    }

    private static boolean appendInvalidSetField(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName) {

        final String fieldName = property.fieldName();

        if (property.isRelationship()) {

            method.addCode(CASE_THROW_TEMPLATE, fieldName, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                RELATIONSHIP_FIELD_PREFIX
                    + fieldName
                    + INSIDE_EMBEDDABLE_PHRASE
                    + ownerSimpleName
                    + "' is not supported — PATCH the related resource directly via its own endpoint");
            return true;
        }
        return false;
    }

    private static void appendNestedSetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo nested) {

        final String fieldName = property.fieldName();
        final ClassName nestedType = nested.generatedClassName();
        final String mapLocal = "replaceMap";
        final String errorMessage
            = "JSON Patch value for embeddable field '" + fieldName + "' must be an object or null, got ";

        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .beginControlFlow(NULL_GUARD_TEMPLATE, VALUE_PARAM)
            .addStatement(NULL_LOCAL_TEMPLATE, fieldName)
            .nextControlFlow("else if ($N instanceof $T $N)", VALUE_PARAM, JsonPatchEmbeddableCases.WILDCARD_MAP_TYPE,
                mapLocal)
            .addStatement("$N = $N(null, $N)", fieldName,
                JsonPatchEmbeddableCases.deepMergeHelperName(nestedType.simpleName()), mapLocal)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("throw new $T($S + $N.getClass().getSimpleName())",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, errorMessage, VALUE_PARAM)
            .endControlFlow()
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("final $T currentNested = $N != null ? $N : $L", nestedType, fieldName, fieldName,
                EmbeddableInstantiation.blankInstance(nested))
            .addStatement("$N = $N(currentNested, $N, $N + 1, $N, $N)", fieldName,
                JsonPatchVerbCases.walkerNameForSet(nestedType.simpleName()), SEGMENTS_PARAM, INDEX_PARAM, VALUE_PARAM,
                JsonPatchWalkerEmitter.INSERT_PARAM)
            .endControlFlow()
            .endControlFlow();
    }

    private static void appendRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        if (handleNonScalarRemove(method, property, ownerSimpleName, lookup, elementLookup)) {

            return;
        }
        final String fieldName = property.fieldName();
        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(NULL_LOCAL_TEMPLATE, fieldName)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "JSON Patch remove sub-path under scalar field '"
                    + fieldName
                    + ON_OWNER_INFIX
                    + ownerSimpleName
                    + NOT_SUPPORTED_SUFFIX)
            .endControlFlow()
            .endControlFlow();
    }

    private static boolean handleNonScalarRemove(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final JsonPatchElementCollectionCases.ElementEmbeddableLookup elementLookup) {

        if (isCollectionRelationship(property)) {

            return true;
        }
        final EmbeddableTypeInfo nested = lookup.lookup(property);

        if (nested != null) {

            appendNestedRemoveCase(method, property, nested);
            return true;
        }
        return JsonPatchEmbeddableElementCollectionCases.tryAppendRemove(method, property, elementLookup)
            || appendInvalidRemoveField(method, property, ownerSimpleName);
    }

    private static boolean appendInvalidRemoveField(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String ownerSimpleName) {

        final String fieldName = property.fieldName();

        if (property.isRelationship()) {

            method.addCode(CASE_THROW_TEMPLATE, fieldName, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "JSON Patch remove on relationship field '"
                    + fieldName
                    + INSIDE_EMBEDDABLE_PHRASE
                    + ownerSimpleName
                    + "'"
                    + NOT_SUPPORTED_SUFFIX);
            return true;
        }
        return false;
    }

    private static void appendNestedRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo nested) {

        final String fieldName = property.fieldName();
        final ClassName nestedType = nested.generatedClassName();

        method.beginControlFlow(CASE_OPEN_TEMPLATE, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(NULL_LOCAL_TEMPLATE, fieldName)
            .nextControlFlow("else if ($N != null)", fieldName)
            .addStatement("$N = $N($N, $N, $N + 1)", fieldName,
                JsonPatchVerbCases.walkerNameForRemove(nestedType.simpleName()), fieldName, SEGMENTS_PARAM, INDEX_PARAM)
            .endControlFlow()
            .endControlFlow();
    }

    private static void declareFieldLocals(
        final MethodSpec.Builder method, final EmbeddableTypeInfo info, final List<PropertyDescriptor> properties) {

        for (final PropertyDescriptor property: properties) {

            final String getter = EmbeddableInstantiation.accessorName(info, property);
            method.addStatement("$T $N = $N.$N()", property.type(), property.fieldName(), TARGET_PARAM, getter);
        }
    }

    private static void appendCtorReturn(
        final MethodSpec.Builder method, final EmbeddableTypeInfo info, final List<PropertyDescriptor> properties) {

        final StringBuilder ctorArgs = new StringBuilder();
        boolean first = true;

        for (final PropertyDescriptor property: properties) {

            if (!first) {

                ctorArgs.append(", ");
            }
            ctorArgs.append(property.fieldName());
            first = false;
        }

        if (first) {

            method.addStatement("return $L", EmbeddableInstantiation.blankInstance(info));
        } else {

            method.addStatement("return new $T($L)", info.generatedClassName(), ctorArgs.toString());
        }
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }
}
