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
import java.util.function.BiConsumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Code-emission helpers for the per-owner RFC 6902 {@code test}
 * verb walkers and the per-embeddable whole-object equality
 * helpers — the typed-equality counterpart of the
 * {@code set} / {@code remove} / {@code read} walker triple
 * emitted by {@link JsonPatchEmbeddableWalkers} and
 * {@link JsonPatchWalkerEmitter}.
 *
 * <p>
 * The walker mirrors the read walker's recursion shape but
 * dispatches each leaf comparison through the typed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchTestEquality}
 * helpers selected by {@link PatchTestEqualityDispatcher}, so
 * that a {@code test "/revenue" 1.0} succeeds against an
 * underlying {@link java.math.BigDecimal} of {@code "1.00"}
 * (RFC 6902 §4.6 numeric equivalence) and a
 * {@code test "/address" {…}} succeeds against an embeddable
 * with field-equal contents (RFC 6902 §4.6 object set-equality).
 * </p>
 *
 * <p>
 * Pulled out of {@link JsonPatchWalkerEmitter} so that class stays
 * under PMD's God-Class threshold; co-located with
 * {@link JsonPatchEmbeddableCases} and
 * {@link JsonPatchEmbeddableWalkers} because it shares the
 * embeddable-walker emission pattern.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @see    JsonPatchEmbeddableCases
 * @since  0.9.0
 */
final class JsonPatchTestEqualityEmitter {

    /** Generated parameter name for the existing target value. */
    private static final String TARGET_PARAM = "target";

    /** Generated parameter name for the segment array. */
    private static final String SEGMENTS_PARAM = "segments";

    /** Generated parameter name for the current segment index. */
    private static final String INDEX_PARAM = "index";

    /** Generated parameter name for the wire value carried by the {@code test} operation. */
    private static final String WIRE_PARAM = "wire";

    /** Generated parameter name for the wire map at the per-embeddable whole-object helper. */
    private static final String WIRE_MAP_LOCAL = "wireMap";

    /** Generated local variable name for the typed value read from the model at a scalar leaf. */
    private static final String TYPED_LOCAL = "typed";

    /** Common prefix shared by both the per-owner walker name and the per-embeddable whole-object helper name. */
    private static final String TEST_EQUAL_PREFIX = "testEqualOn";

    /** Common suffix appended to the per-owner walker name. */
    private static final String TEST_EQUAL_WALKER_SUFFIX = "At";

    /** Code template for opening a {@code case "field" ->} switch arm. */
    private static final String CASE_OPEN = "case $S ->";

    /** Branch keyword shared by the {@code if/else} arms below. */
    private static final String ELSE_BRANCH = "else";

    /** Code template for the {@code if (index + 1 < segments.length)} mid-path scalar guard. */
    private static final String SUB_PATH_GUARD = "if ($N + 1 < $N.length)";

    /** Code template for the {@code if (index + 1 >= segments.length)} leaf guard. */
    private static final String LEAF_GUARD = "if ($N + 1 >= $N.length)";

    /** Code template for the index-past-end guard at the top of every walker. */
    private static final String INDEX_PAST_END_GUARD = "if ($N >= $N.length)";

    /** Code template for the switch on the current segment shared by every walker. */
    private static final String SWITCH_RETURN = "return switch ($N[$N])";

    /** Common phrase shared by the "RFC 6902 'test' on relationship field" error messages. */
    private static final String RELATIONSHIP_REJECTION_PREFIX = "RFC 6902 'test' on relationship field '";

    /** Common phrase shared by the relationship rejection messages. */
    private static final String RELATIONSHIP_REJECTION_SUFFIX
        = "' is not supported — read the related resource via its own endpoint";

    /** Generated {@code return false} statement reused across the helper bail-out branches. */
    private static final String RETURN_FALSE_STATEMENT = "return false";

    /** Generated {@code yield false} statement reused across the per-owner walker case bodies. */
    private static final String YIELD_FALSE_STATEMENT = "yield false";

    /** Code template for the {@code case "field" -> throw new InvalidPatchOperationException(message);} arm. */
    private static final String CASE_THROW_TEMPLATE = "case $S -> throw new $T($S);\n";

    private JsonPatchTestEqualityEmitter() {

        // Not instantiable
    }

    /**
     * Returns the per-owner test-equal walker method name —
     * {@code testEqualOn{OwnerSimpleName}At}.
     *
     * @param  ownerSimpleName the owning entity / embeddable simple
     *                         name.
     * @return                 the walker method name.
     */
    static String walkerNameForTestEqualAt(final String ownerSimpleName) {

        return TEST_EQUAL_PREFIX + ownerSimpleName + TEST_EQUAL_WALKER_SUFFIX;
    }

    /**
     * Returns the per-embeddable whole-object helper method name —
     * {@code testEqualOn{EmbeddableSimpleName}}.
     *
     * @param  embeddableSimpleName the embeddable simple name.
     * @return                      the helper method name.
     */
    static String wholeObjectHelperName(final String embeddableSimpleName) {

        return TEST_EQUAL_PREFIX + embeddableSimpleName;
    }

    /**
     * Emits the per-owner test-equal walker — a recursive
     * {@code boolean}-returning method that walks the patch path
     * and dispatches each leaf comparison through
     * {@link PatchTestEqualityDispatcher}.
     *
     * @param  ownerType          the owning entity / embeddable
     *                            type.
     * @param  properties         the owner's applicable properties.
     * @param  ownerSimpleName    the owning simple name.
     * @param  lookup             lookup from a property to its
     *                            {@link EmbeddableTypeInfo}.
     * @param  unknownPathDefault sink emitting the unknown-path
     *                            default arm respecting the
     *                            configured pointer-check policy.
     * @param  isEntityOwner      whether this walker is for the
     *                            entity (vs an embeddable) — drives
     *                            the index-past-end fallback.
     * @param  ownerShape         the owner type's read-accessor
     *                            shape (drives the leaf-equality
     *                            emit).
     * @return                    the generated walker method.
     */
    static MethodSpec buildWalker(
        final ClassName ownerType, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup,
        final BiConsumer<MethodSpec.Builder, String> unknownPathDefault, final boolean isEntityOwner,
        final GetterNames.OwnerShape ownerShape) {

        final TypeName ownerParamType;

        if (isEntityOwner) {

            ownerParamType = ownerType;
        } else {

            ownerParamType = ownerType.annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder(walkerNameForTestEqualAt(ownerSimpleName))
            .addModifiers(Modifier.PRIVATE)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(ownerParamType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(nullableWireParam());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM);
        method.addStatement("return $N($N, $N)", wholeObjectHelperName(ownerSimpleName), TARGET_PARAM, WIRE_PARAM);
        method.endControlFlow();
        method.beginControlFlow(SWITCH_RETURN, SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendWalkerCase(method, property, lookup, ownerShape);
        }
        unknownPathDefault.accept(method, ownerSimpleName);
        method.endControlFlow("");
        return method.build();
    }

    /**
     * Emits a whole-object equality helper for any owner type
     * (entity or embeddable). The entity overload is invoked from
     * {@link JsonPatchWalkerEmitter} for the root-pointer
     * {@code test ""} dispatch; the embeddable overload is
     * invoked once per reachable embeddable. Both produce the same
     * structural code: nullness short-circuit, wire-must-be-Map
     * guard, optional STRICT keyset check, and a per-property
     * equality accumulator (collection relationships skipped).
     *
     * @param  ownerType       the owning entity / embeddable type.
     * @param  properties      the owner's applicable properties.
     * @param  check           the configured pointer-check policy.
     * @param  embeddableInfos lookup from a property type to its
     *                         {@link EmbeddableTypeInfo}.
     * @param  ownerShape      the owner type's read-accessor shape
     *                         (drives the leaf-equality emit).
     * @return                 the generated helper method.
     */
    static MethodSpec buildWholeObjectHelper(
        final ClassName ownerType, final List<PropertyDescriptor> properties, final PointerCheck check,
        final JsonPatchEmbeddableCases.EmbeddableLookup embeddableInfos, final GetterNames.OwnerShape ownerShape) {

        final String ownerSimple = ownerType.simpleName();
        final TypeName nullableOwner
            = ownerType.annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
        final ParameterSpec ownerParam
            = ParameterSpec.builder(nullableOwner, TARGET_PARAM).addModifiers(Modifier.FINAL).build();

        final MethodSpec.Builder method = MethodSpec.methodBuilder(wholeObjectHelperName(ownerSimple))
            .addModifiers(Modifier.PRIVATE)
            .returns(boolean.class)
            .addParameter(ownerParam)
            .addParameter(nullableWireParam());

        method.beginControlFlow("if ($N == null || $N == null)", TARGET_PARAM, WIRE_PARAM)
            .addStatement("return $N == null && $N == null", TARGET_PARAM, WIRE_PARAM)
            .endControlFlow();
        method
            .beginControlFlow("if (!($N instanceof $T $N))", WIRE_PARAM, JsonPatchEmbeddableCases.WILDCARD_MAP_TYPE,
                WIRE_MAP_LOCAL)
            .addStatement(RETURN_FALSE_STATEMENT)
            .endControlFlow();
        appendStrictKeysetCheckForProperties(method, properties, check);
        appendPerFieldEqualityAccumulatorForProperties(method, properties, embeddableInfos, ownerShape);
        return method.build();
    }

    private static ParameterSpec nullableWireParam() {

        return ParameterSpec.builder(Object.class, WIRE_PARAM)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }

    private static void appendWalkerCase(
        final MethodSpec.Builder method, final PropertyDescriptor property,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup, final GetterNames.OwnerShape ownerShape) {

        if (dispatchRelationshipCase(method, property, ownerShape)) {

            return;
        }
        final EmbeddableTypeInfo nested = lookup.lookup(property);

        if (nested != null) {

            appendNestedEmbeddableCase(method, property, nested, ownerShape);
            return;
        }
        final ParameterizedTypeName collection = JsonPatchElementCollectionCases.asParameterizedCollection(property);

        if (collection != null) {

            appendListLeafCase(method, property, collection, lookup, ownerShape);
            return;
        }
        appendScalarLeafCase(method, property, ownerShape);
    }

    private static boolean dispatchRelationshipCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final GetterNames.OwnerShape ownerShape) {

        if (isCollectionRelationship(property)) {

            method.addCode(CASE_THROW_TEMPLATE, property.fieldName(),
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                RELATIONSHIP_REJECTION_PREFIX + property.fieldName() + RELATIONSHIP_REJECTION_SUFFIX);
            return true;
        }

        if (property.isRelationship()) {

            final String fieldName = property.fieldName();
            method.beginControlFlow(CASE_OPEN, fieldName)
                .beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
                .addStatement(YIELD_FALSE_STATEMENT)
                .endControlFlow()
                .addStatement("yield $T.relationshipIdEqual($N.$N(), $N)", SpringClassNames.PATCH_TEST_EQUALITY,
                    TARGET_PARAM, GetterNames.toAccessorName(fieldName, property.type(), ownerShape), WIRE_PARAM)
                .endControlFlow();
            return true;
        }
        return false;
    }

    private static void appendListLeafCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ParameterizedTypeName collection,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup, final GetterNames.OwnerShape ownerShape) {

        final String fieldName = property.fieldName();
        final String getter = GetterNames.toAccessorName(fieldName, property.type(), ownerShape);
        final TypeName elementType = collection.typeArguments.get(0);
        final EmbeddableTypeInfo elementEmbeddable = lookupElementEmbeddable(elementType, lookup);
        final String comparatorMethod;

        if (collection.rawType.equals(SpringClassNames.SET)) {

            comparatorMethod = "multisetEqual";
        } else {

            comparatorMethod = "listEqual";
        }

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(YIELD_FALSE_STATEMENT)
            .endControlFlow()
            .addStatement("yield $T.$N($N.$N(), $N, $L)", SpringClassNames.PATCH_TEST_EQUALITY, comparatorMethod,
                TARGET_PARAM, getter, WIRE_PARAM,
                listElementComparator(elementType, elementEmbeddable, property.isEnum()))
            .endControlFlow();
    }

    @Nullable
    private static EmbeddableTypeInfo lookupElementEmbeddable(
        final TypeName elementType, final JsonPatchEmbeddableCases.EmbeddableLookup lookup) {

        if (!(elementType instanceof final ClassName className)) {

            return null;
        }
        final PropertyDescriptor synthetic
            = new PropertyDescriptor("__element", className, List.<AnnotationSpec>of(), false, true, false, null);
        return lookup.lookup(synthetic);
    }

    private static CodeBlock listElementComparator(
        final TypeName elementType, final @Nullable EmbeddableTypeInfo elementEmbeddable, final boolean isEnum) {

        if (elementEmbeddable != null) {

            return CodeBlock.of("(t, w) -> $N(($T) t, w)",
                wholeObjectHelperName(elementEmbeddable.generatedClassName().simpleName()),
                elementEmbeddable.generatedClassName());
        }
        return CodeBlock.of("(t, w) -> $L", PatchTestEqualityDispatcher.equality(elementType, isEnum, "t", "w"));
    }

    private static void appendScalarLeafCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final GetterNames.OwnerShape ownerShape) {

        final String fieldName = property.fieldName();
        final String getter = GetterNames.toAccessorName(fieldName, property.type(), ownerShape);

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(SUB_PATH_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(YIELD_FALSE_STATEMENT)
            .endControlFlow()
            .addStatement("final $T $N = $N.$N()", property.type(), TYPED_LOCAL, TARGET_PARAM, getter)
            .addStatement("yield $L",
                PatchTestEqualityDispatcher.equality(property.type(), property.isEnum(), TYPED_LOCAL, WIRE_PARAM))
            .endControlFlow();
    }

    private static void appendNestedEmbeddableCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final EmbeddableTypeInfo nested,
        final GetterNames.OwnerShape ownerShape) {

        final String fieldName = property.fieldName();
        final ClassName nestedType = nested.generatedClassName();
        final String getter = GetterNames.toAccessorName(fieldName, property.type(), ownerShape);

        method.beginControlFlow(CASE_OPEN, fieldName)
            .beginControlFlow(LEAF_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement("yield $N($N.$N(), $N)", wholeObjectHelperName(nestedType.simpleName()), TARGET_PARAM, getter,
                WIRE_PARAM)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("yield $N.$N() != null && $N($N.$N(), $N, $N + 1, $N)", TARGET_PARAM, getter,
                walkerNameForTestEqualAt(nestedType.simpleName()), TARGET_PARAM, getter, SEGMENTS_PARAM, INDEX_PARAM,
                WIRE_PARAM)
            .endControlFlow()
            .endControlFlow();
    }

    private static void appendStrictKeysetCheckForProperties(
        final MethodSpec.Builder method, final List<PropertyDescriptor> properties, final PointerCheck check) {

        if (check != PointerCheck.STRICT) {

            return;
        }
        final StringBuilder fieldsLiteral = new StringBuilder();
        boolean first = true;

        for (final PropertyDescriptor nested: properties) {

            if (isCollectionRelationship(nested)) {

                continue;
            }

            if (!first) {

                fieldsLiteral.append(", ");
            }
            fieldsLiteral.append('"').append(nested.fieldName()).append('"');
            first = false;
        }

        method
            .beginControlFlow("if (!$T.mapKeySetEqualUnderStrict($N, $T.of($L)))", SpringClassNames.PATCH_TEST_EQUALITY,
                WIRE_MAP_LOCAL, Set.class, fieldsLiteral.toString())
            .addStatement(RETURN_FALSE_STATEMENT)
            .endControlFlow();
    }

    private static void appendPerFieldEqualityAccumulatorForProperties(
        final MethodSpec.Builder method, final List<PropertyDescriptor> properties,
        final JsonPatchEmbeddableCases.EmbeddableLookup embeddableInfos, final GetterNames.OwnerShape ownerShape) {

        method.addStatement("boolean equal = true");

        for (final PropertyDescriptor nested: properties) {

            if (isCollectionRelationship(nested)) {

                continue;
            }
            appendPerFieldEqualityCheck(method, nested, embeddableInfos, ownerShape);
        }
        method.addStatement("return equal");
    }

    private static void appendPerFieldEqualityCheck(
        final MethodSpec.Builder method, final PropertyDescriptor nested,
        final JsonPatchEmbeddableCases.EmbeddableLookup embeddableInfos, final GetterNames.OwnerShape ownerShape) {

        final String fieldName = nested.fieldName();
        final EmbeddableTypeInfo nestedEmb = embeddableInfos.lookup(nested);

        if (nestedEmb != null) {

            final ClassName nestedType = nestedEmb.generatedClassName();
            final String getter = GetterNames.toAccessorName(fieldName, nested.type(), ownerShape);
            method.addStatement("equal = equal && $N($N.$N(), $N.get($S))",
                wholeObjectHelperName(nestedType.simpleName()), TARGET_PARAM, getter, WIRE_MAP_LOCAL, fieldName);
            return;
        }

        if (nested.isRelationship()) {

            final String relGetter = GetterNames.toAccessorName(fieldName, nested.type(), ownerShape);
            method.addStatement("equal = equal && $T.relationshipIdEqual($N.$N(), $N.get($S))",
                SpringClassNames.PATCH_TEST_EQUALITY, TARGET_PARAM, relGetter, WIRE_MAP_LOCAL, fieldName);
            return;
        }
        final String getter = GetterNames.toAccessorName(fieldName, nested.type(), ownerShape);
        final String typedExpr = TARGET_PARAM + "." + getter + "()";
        final String wireExpr = WIRE_MAP_LOCAL + ".get(\"" + fieldName + "\")";
        method.addStatement("equal = equal && $L",
            PatchTestEqualityDispatcher.equality(nested.type(), nested.isEnum(), typedExpr, wireExpr));
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }
}
