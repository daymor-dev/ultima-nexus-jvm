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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.common.DomainShape;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the RFC 6902 {@code applyJsonPatch} entry point and the
 * recursive set / remove / read walkers it relies on for a given
 * entity, plus one triple of walkers per nested
 * {@code @Embeddable} value-object reachable from the entity, plus
 * one RFC 7396 deep-merge helper per embeddable.
 *
 * <p>
 * Extracted from {@link PatchApplierGenerator} so the latter does
 * not blow past the per-class method-count budget enforced by
 * PMD's {@code TooManyMethods} rule. The two classes share the
 * {@link EntityMetadata} and the {@link EmbeddableTypeInfo} lookup
 * tables; the entry-point class is thin and ferries the
 * generated methods back to {@link PatchApplierGenerator#generate()}.
 * </p>
 *
 * <p>
 * The embeddable model is a plain class with private fields, an
 * all-args constructor, and {@code getX()} accessors (no builder),
 * so embeddable set / remove walkers cannot use the
 * {@code target.toBuilder()} pattern that the entity walker uses.
 * They are emitted with a constructor-based body — read each
 * field into a local, mutate the local matching the patched
 * segment, return a fresh embeddable instance through its
 * all-args constructor. See
 * {@link JsonPatchEmbeddableCases} for the helper emission.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @since  0.9.0
 */
final class JsonPatchWalkerEmitter {

    /**
     * Generated parameter name distinguishing RFC 6902 {@code add} (insert-shift) from {@code replace} (set-in-place).
     */
    static final String INSERT_PARAM = "insert";

    /** Generated parameter name for the existing target model. */
    private static final String TARGET_PARAM = "target";

    /** Generated parameter name for the patch wrapper carrier. */
    private static final String PATCH_PARAM = "patch";

    /** Generated parameter name for a single RFC 6902 operation. */
    private static final String OP_PARAM = "op";

    /** Generated parameter name for the segment array (also reused as the entry-method local). */
    private static final String SEGMENTS_PARAM = "segments";

    /** Generated parameter name for the current segment index. */
    private static final String INDEX_PARAM = "index";

    /** Generated parameter name for the JSON Patch operation value payload (also reused as the entry-method local). */
    private static final String VALUE_PARAM = "value";

    /** Generated local variable name for the entity builder. */
    private static final String BUILDER_LOCAL = "builder";

    /** Generated local variable name for the running model across operations. */
    private static final String CURRENT_LOCAL = "current";

    /** Code template for opening the entity builder from a target instance. */
    private static final String OPEN_BUILDER_TEMPLATE = "final var $N = $N.toBuilder()";

    /** Code template for closing the entity builder back to an immutable instance. */
    private static final String BUILD_RETURN_TEMPLATE = "return $N.build()";

    /** Code template for emitting a {@code throw} statement with a fixed message. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /**
     * Code template for the typed-coercion {@code case} arm — produces
     * {@code case "field" -> builder.field(<coerce>);}.
     */
    private static final String COERCE_CASE_TEMPLATE = "case $S -> $N.$N($L);\n";

    /** Code template for the read-walker {@code return current} statement. */
    private static final String RETURN_FIELD_TEMPLATE = "return $N";

    /** Code template for the index-past-end guard shared by every walker. */
    private static final String INDEX_PAST_END_GUARD = "if ($N >= $N.length)";

    /** Code template for the switch on the current segment shared by every walker. */
    private static final String SWITCH_ON_SEGMENT = "switch ($N[$N])";

    /** Common prefix for the "JSON Patch on relationship field" error messages. */
    private static final String RELATIONSHIP_FIELD_PREFIX = "JSON Patch on relationship field '";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** How each relationship of the entity is patched. */
    private final RelationshipPatchPolicy relationships;

    /** Lookup from the source value-object class to its generated {@link EmbeddableTypeInfo}. */
    private final Map<ClassName, EmbeddableTypeInfo> embeddableBySourceType;

    /** Lookup from the generated embeddable class to its {@link EmbeddableTypeInfo}. */
    private final Map<ClassName, EmbeddableTypeInfo> embeddableByGeneratedType;

    JsonPatchWalkerEmitter(final EntityMetadata metadata) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.relationships = new RelationshipPatchPolicy(metadata);
        this.embeddableBySourceType = new HashMap<>();
        this.embeddableByGeneratedType = new HashMap<>();

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            embeddableBySourceType.put(info.sourceTypeName(), info);
            embeddableByGeneratedType.put(info.generatedClassName(), info);
        }
    }

    /**
     * Returns the {@link EmbeddableTypeInfo} for the given property
     * — non-null when the property's type matches a source or
     * generated embeddable.
     *
     * @param  property the property to look up.
     * @return          the embeddable type info, or {@code null}.
     */
    @Nullable
    EmbeddableTypeInfo lookupEmbeddable(final PropertyDescriptor property) {

        if (!(property.type() instanceof final ClassName className)) {

            return null;
        }
        final EmbeddableTypeInfo bySource = embeddableBySourceType.get(className);

        if (bySource != null) {

            return bySource;
        }
        return embeddableByGeneratedType.get(className);
    }

    /**
     * Adds the {@code applyJsonPatch} entry point, every recursive
     * walker triple, and every per-embeddable deep-merge helper to
     * the given class builder.
     *
     * @param builder    the generated class builder.
     * @param entityType the entity {@link ClassName}.
     */
    void addAll(final TypeSpec.Builder builder, final ClassName entityType) {

        final PointerCheck check = metadata.patch().pointerCheck();
        final BiConsumer<MethodSpec.Builder, String> setRemoveDefault = (m, owner) -> JsonPatchUnknownPathCases
            .appendSetOrRemoveDefault(m, SEGMENTS_PARAM, INDEX_PARAM, owner, check);
        final BiConsumer<MethodSpec.Builder, String> testEqualDefault = (m, owner) -> JsonPatchUnknownPathCases
            .appendTestEqualDefault(m, SEGMENTS_PARAM, INDEX_PARAM, owner, check);

        builder.addMethod(buildEntry(entityType));
        final List<PropertyDescriptor> entityProps
            = new ArrayList<>(metadata.properties().size() + metadata.parentProperties().size());
        entityProps.addAll(metadata.parentProperties());
        entityProps.addAll(ValueObjectGrouping.addressableOn(metadata, entityType));
        final String entitySimple = entityType.simpleName();
        builder.addMethod(buildEntitySetWalker(entityType, entityProps, entitySimple,
            "Cannot replace the entire " + entitySimple + " at the root pointer — patch individual fields instead"));
        builder.addMethod(buildEntityRemoveWalker(entityType, entityProps, entitySimple,
            "Cannot remove the entire " + entitySimple + " at the root pointer"));
        builder.addMethod(buildReadWalker(entityType, entityProps, entitySimple, DomainShape.of(metadata)));
        builder.addMethod(JsonPatchTestEqualityEmitter.buildWalker(entityType, entityProps, entitySimple,
            this::lookupEmbeddable, testEqualDefault, true, DomainShape.of(metadata)));
        builder.addMethod(JsonPatchTestEqualityEmitter.buildWholeObjectHelper(entityType, entityProps, check,
            this::lookupEmbeddable, DomainShape.of(metadata)));

        for (final EmbeddableTypeInfo info: EmbeddableReachability.compute(entityProps, this::lookupEmbeddable)) {

            final ClassName embType = info.generatedClassName();
            final List<PropertyDescriptor> embProps = info.properties();
            final String embSimple = embType.simpleName();
            builder.addMethod(JsonPatchEmbeddableWalkers.buildSetWalker(info, embProps, embSimple,
                this::lookupEmbeddable, this::lookupEmbeddableForElement, setRemoveDefault));
            builder.addMethod(JsonPatchEmbeddableWalkers.buildRemoveWalker(info, embProps, embSimple,
                this::lookupEmbeddable, this::lookupEmbeddableForElement, setRemoveDefault));
            builder.addMethod(buildReadWalker(embType, embProps, embSimple, info.accessorShape()));
            builder.addMethod(JsonPatchEmbeddableCases.buildDeepMergeHelper(info, check, this::lookupEmbeddable));
            builder.addMethod(JsonPatchTestEqualityEmitter.buildWalker(embType, embProps, embSimple,
                this::lookupEmbeddable, testEqualDefault, false, info.accessorShape()));
            builder.addMethod(JsonPatchTestEqualityEmitter.buildWholeObjectHelper(info.generatedClassName(),
                info.properties(), check, this::lookupEmbeddable, info.accessorShape()));
        }
    }

    private MethodSpec buildEntry(final ClassName entityType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("applyJsonPatch")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.JSON_PATCH, PATCH_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("$T $N = $N", entityType, CURRENT_LOCAL, TARGET_PARAM)
            .beginControlFlow("for (final $T $N : $N.operations())", SpringClassNames.JSON_PATCH_OPERATION, OP_PARAM,
                PATCH_PARAM)
            .addStatement("final $T[] $N = $T.segments($N.path())", String.class, SEGMENTS_PARAM,
                SpringClassNames.JSON_POINTERS, OP_PARAM);
        JsonPatchVerbCases.appendRootPointerDispatch(method, metadata.patch().rootPointer(), entityType);
        method.beginControlFlow("switch ($N.op())", OP_PARAM);

        final String setWalkerName = JsonPatchVerbCases.walkerNameForSet(entityType.simpleName());
        method.addCode("case $T.ADD -> $N = $N($N, $N, 0, $N.value(), true);\n", SpringClassNames.JSON_PATCH_OP,
            CURRENT_LOCAL, setWalkerName, CURRENT_LOCAL, SEGMENTS_PARAM, OP_PARAM);
        method.addCode("case $T.REPLACE -> $N = $N($N, $N, 0, $N.value(), false);\n", SpringClassNames.JSON_PATCH_OP,
            CURRENT_LOCAL, setWalkerName, CURRENT_LOCAL, SEGMENTS_PARAM, OP_PARAM);
        method.addCode("case $T.REMOVE -> $N = $N($N, $N, 0);\n", SpringClassNames.JSON_PATCH_OP, CURRENT_LOCAL,
            JsonPatchVerbCases.walkerNameForRemove(entityType.simpleName()), CURRENT_LOCAL, SEGMENTS_PARAM);
        JsonPatchVerbCases.appendMoveCase(method, entityType);
        JsonPatchVerbCases.appendCopyCase(method, entityType);
        JsonPatchVerbCases.appendTestCase(method, entityType);

        method.endControlFlow();
        method.endControlFlow();
        method.addStatement(RETURN_FIELD_TEMPLATE, CURRENT_LOCAL);
        return method.build();
    }

    private MethodSpec buildEntitySetWalker(
        final ClassName ownerType, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final String replacementErrorMessage) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(JsonPatchVerbCases.walkerNameForSet(ownerSimpleName))
            .addModifiers(Modifier.PRIVATE)
            .returns(ownerType)
            .addParameter(ParameterSpec.builder(ownerType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, VALUE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(boolean.class, INSERT_PARAM).addModifiers(Modifier.FINAL).build());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, replacementErrorMessage)
            .endControlFlow();

        method.addStatement(OPEN_BUILDER_TEMPLATE, BUILDER_LOCAL, TARGET_PARAM);
        method.beginControlFlow(SWITCH_ON_SEGMENT, SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendEntitySetCase(method, property, ownerType);
        }
        JsonPatchUnknownPathCases.appendSetOrRemoveDefault(method, SEGMENTS_PARAM, INDEX_PARAM, ownerSimpleName,
            metadata.patch().pointerCheck());
        method.endControlFlow();
        method.addStatement(BUILD_RETURN_TEMPLATE, BUILDER_LOCAL);
        return method.build();
    }

    private void appendEntitySetCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (dispatchEntitySetSpecial(method, property, patchedType)) {

            return;
        }
        method.addCode(COERCE_CASE_TEMPLATE, property.fieldName(), BUILDER_LOCAL, property.fieldName(),
            PatchValueCoercionDispatcher.coerce(property.type(), property.isEnum(), VALUE_PARAM));
    }

    private boolean dispatchEntitySetSpecial(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (StateFieldPatchRefusal.appendIfStateField(method, metadata, property)
            || handleEntitySetRelationship(method, property, patchedType)) {

            return true;
        }
        final EmbeddableTypeInfo embeddable = lookupEmbeddable(property);

        if (embeddable != null) {

            JsonPatchEmbeddableCases.appendSetCase(method, property, embeddable);
            return true;
        }
        return JsonPatchElementCollectionCases.tryAppend(method, property, this::lookupEmbeddableForElement,
            JsonPatchElementCollectionCases.Verb.SET);
    }

    private boolean handleEntitySetRelationship(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (isCollectionRelationship(property)) {

            if (property.relationship().codegen().patchable()) {

                JsonPatchRelationshipCases.appendCollectionWholesaleReplaceSetCase(method, property,
                    property.relationship().targetEntityType(),
                    JsonPatchRelationshipCases.assignedType(property, patchedType, metadata.entityTypeName()),
                    JsonPatchRelationshipCases.ReferenceShape.of(metadata.adapterPlan(),
                        patchedType.equals(metadata.entityTypeName())),
                    InverseOneToManyReconciler.reconciles(metadata.adapterPlan(), property));
            } else {

                JsonPatchRelationshipCases.appendSetRejection(method, property, RELATIONSHIP_FIELD_PREFIX);
            }
            return true;
        }

        if (property.isRelationship()) {

            if (relationships.rebuildsReference(property, patchedType)) {

                JsonPatchRelationshipCases.appendSingularSetCase(method, property,
                    property.relationship().targetEntityType(),
                    JsonPatchRelationshipCases.assignedType(property, patchedType, metadata.entityTypeName()),
                    JsonPatchRelationshipCases.ReferenceShape.of(metadata.adapterPlan(),
                        patchedType.equals(metadata.entityTypeName())));
            } else {

                JsonPatchRelationshipCases.appendSetRejection(method, property, RELATIONSHIP_FIELD_PREFIX);
            }
            return true;
        }
        return false;
    }

    @Nullable
    private EmbeddableTypeInfo lookupEmbeddableForElement(final TypeName elementType) {

        if (!(elementType instanceof final ClassName className)) {

            return null;
        }
        final EmbeddableTypeInfo bySource = embeddableBySourceType.get(className);

        if (bySource != null) {

            return bySource;
        }
        return embeddableByGeneratedType.get(className);
    }

    private MethodSpec buildEntityRemoveWalker(
        final ClassName ownerType, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final String removalErrorMessage) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(JsonPatchVerbCases.walkerNameForRemove(ownerSimpleName))
                .addModifiers(Modifier.PRIVATE)
                .returns(ownerType)
                .addParameter(ParameterSpec.builder(ownerType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(
                    ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, removalErrorMessage)
            .endControlFlow();

        method.addStatement(OPEN_BUILDER_TEMPLATE, BUILDER_LOCAL, TARGET_PARAM);
        method.beginControlFlow(SWITCH_ON_SEGMENT, SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendEntityRemoveCase(method, property, ownerType);
        }
        JsonPatchUnknownPathCases.appendSetOrRemoveDefault(method, SEGMENTS_PARAM, INDEX_PARAM, ownerSimpleName,
            metadata.patch().pointerCheck());
        method.endControlFlow();
        method.addStatement(BUILD_RETURN_TEMPLATE, BUILDER_LOCAL);
        return method.build();
    }

    private void appendEntityRemoveCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (dispatchEntityRemoveSpecial(method, property, patchedType)) {

            return;
        }

        // A primitive has no absent state to remove to — there is no value that means "not set" — so
        // RFC 6902 remove cannot apply to one. Rejecting it is the honest answer; nulling it would not
        // even compile.
        if (property.type().isPrimitive()) {

            method.addCode("case $S -> throw new $T($S);\n", property.fieldName(),
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Cannot remove '" + property.fieldName() + "' — it has no absent state to remove to.");
            return;
        }
        method.addCode("case $S -> $N.$N(null);\n", property.fieldName(), BUILDER_LOCAL, property.fieldName());
    }

    private boolean dispatchEntityRemoveSpecial(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (StateFieldPatchRefusal.appendIfStateField(method, metadata, property)
            || handleEntityRemoveRelationship(method, property, patchedType)) {

            return true;
        }
        final EmbeddableTypeInfo embeddable = lookupEmbeddable(property);

        if (embeddable != null) {

            JsonPatchEmbeddableCases.appendRemoveCase(method, property, embeddable);
            return true;
        }
        return JsonPatchElementCollectionCases.tryAppend(method, property, this::lookupEmbeddableForElement,
            JsonPatchElementCollectionCases.Verb.REMOVE);
    }

    private boolean handleEntityRemoveRelationship(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        if (isCollectionRelationship(property)) {

            if (property.relationship().codegen().patchable()) {

                JsonPatchRelationshipCases.appendCollectionWholesaleReplaceRemoveCase(method, property,
                    JsonPatchRelationshipCases.assignedType(property, patchedType, metadata.entityTypeName()),
                    InverseOneToManyReconciler.reconciles(metadata.adapterPlan(), property));
            } else {

                JsonPatchRelationshipCases.appendSetRejection(method, property, RELATIONSHIP_FIELD_PREFIX);
            }
            return true;
        }

        if (property.isRelationship()) {

            JsonPatchRelationshipCases.appendRemoveCase(method, property);
            return true;
        }
        return false;
    }

    private MethodSpec buildReadWalker(
        final ClassName ownerType, final List<PropertyDescriptor> properties, final String ownerSimpleName,
        final GetterNames.OwnerShape ownerShape) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(JsonPatchVerbCases.walkerNameForRead(ownerSimpleName))
                .addModifiers(Modifier.PRIVATE)
                .returns(Object.class)
                .addParameter(ParameterSpec.builder(ownerType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(
                    ParameterSpec.builder(String[].class, SEGMENTS_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(int.class, INDEX_PARAM).addModifiers(Modifier.FINAL).build());

        method.beginControlFlow(INDEX_PAST_END_GUARD, INDEX_PARAM, SEGMENTS_PARAM)
            .addStatement(RETURN_FIELD_TEMPLATE, TARGET_PARAM)
            .endControlFlow();
        method.beginControlFlow("return switch ($N[$N])", SEGMENTS_PARAM, INDEX_PARAM);

        for (final PropertyDescriptor property: properties) {

            appendReadCase(method, property, ownerShape);
        }
        JsonPatchUnknownPathCases.appendReadDefault(method, SEGMENTS_PARAM, INDEX_PARAM, ownerSimpleName,
            metadata.patch().pointerCheck());
        method.endControlFlow("");
        return method.build();
    }

    private void appendReadCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final GetterNames.OwnerShape ownerShape) {

        final String getter = GetterNames.toAccessorName(property.fieldName(), property.type(), ownerShape);

        if (dispatchReadSpecial(method, property, getter)) {

            return;
        }
        method.addCode("case $S -> $N.$N();\n", property.fieldName(), TARGET_PARAM, getter);
    }

    private boolean dispatchReadSpecial(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String getter) {

        if (isCollectionRelationship(property) || property.isRelationship()) {

            JsonPatchRelationshipCases.appendReadCase(method, property, getter);
            return true;
        }
        final EmbeddableTypeInfo embeddable = lookupEmbeddable(property);

        if (embeddable != null) {

            JsonPatchEmbeddableCases.appendReadCase(method, property, embeddable, getter);
            return true;
        }
        return JsonPatchElementCollectionCases.tryAppend(method, property, this::lookupEmbeddableForElement,
            JsonPatchElementCollectionCases.Verb.READ);
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }
}
