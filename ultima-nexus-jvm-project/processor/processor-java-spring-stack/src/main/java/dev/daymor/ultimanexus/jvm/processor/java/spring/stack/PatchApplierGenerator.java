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
import java.util.Objects;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.TypeVariableName;
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.processor.common.DomainShape;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates a Spring {@code @Component}
 * {@code dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier}
 * implementation for an entity.
 *
 * <p>
 * The emitted class implements all three apply paths from the
 * {@code PatchApplier} SPI with reflection-free, per-field
 * generated code:
 * </p>
 * <ul>
 * <li><b>{@code applyMergeDto}</b> — walks the entity's known
 * scalar / value-object / single-relationship properties, applying
 * the configured {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic} (IGNORE / DELETE
 * / REJECT) per field. Skips collection relationships, which are
 * managed through dedicated sub-resource endpoints.</li>
 * <li><b>{@code applyMergePatch}</b> — RFC 7396 walker over the
 * patch's insertion-ordered field map; {@code null} clears the
 * field on the builder, present-non-null values set it, and
 * unknown keys raise
 * {@code InvalidPatchOperationException} with the offending field
 * name.</li>
 * <li><b>{@code applyJsonPatch}</b> — RFC 6902 walker driven by
 * {@code dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPointers}.
 * Supports all six verbs ({@code ADD}, {@code REMOVE},
 * {@code REPLACE}, {@code MOVE}, {@code COPY}, {@code TEST}) over
 * top-level scalar fields, single-relationship fields, and
 * arbitrarily-nested {@code @Embeddable} value-object paths. The
 * configured {@link PointerCheck} policy decides whether unknown
 * paths raise {@code InvalidPatchOperationException}
 * ({@link PointerCheck#STRICT}) or are silently ignored
 * ({@link PointerCheck#LENIENT}). Collection-relationship paths
 * (e.g. {@code /employees/0}) are not supported — collections are
 * managed via the entity's sub-resource endpoints, and a JSON
 * Patch reaching a collection field raises
 * {@code InvalidPatchOperationException} regardless of policy.
 * The recursive walker triple ({@code set} / {@code remove} /
 * {@code read}) is emitted by the dedicated
 * {@link JsonPatchWalkerEmitter} helper.</li>
 * </ul>
 *
 * {@snippet :
 *
 * PatchApplierGenerator gen = new PatchApplierGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier"
 * @see    JsonPatchWalkerEmitter
 * @see    PatchInfo
 * @since  0.9.0
 */
public final class PatchApplierGenerator {

    /** Suffix appended to the entity simple-name to form the applier class name. */
    private static final String SUFFIX = "PatchApplier";

    /** Generated parameter name for the existing target model. */
    private static final String TARGET_PARAM = "target";

    /** Generated parameter name for the patch wrapper carrier. */
    private static final String PATCH_PARAM = "patch";

    /** Generated local variable name for the entity builder. */
    private static final String BUILDER_LOCAL = "builder";

    /** Generated local variable name for the field-name iterator key. */
    private static final String NAME_LOCAL = "name";

    /** Generated local variable name for the field-value iterator value. */
    private static final String VALUE_LOCAL = "value";

    /** {@code @Generated.value} attribute name forwarded to the generator annotation. */
    private static final String GENERATED_VALUE_ATTR = VALUE_LOCAL;

    /** Code template for opening the entity builder from a target instance. */
    private static final String OPEN_BUILDER_TEMPLATE = "final var $N = $N.toBuilder()";

    /** Code template for closing the entity builder back to an immutable instance. */
    private static final String BUILD_RETURN_TEMPLATE = "return $N.build()";

    /** Code template for emitting a {@code throw} statement with a fixed message. */
    private static final String THROW_TEMPLATE = "throw new $T($S)";

    /** Code template for the {@code if (value == null)} guard used by collection-relationship cases. */
    private static final String NULL_GUARD = "if ($N == null)";

    /** Branch keyword for {@code else} arms in nested if/else blocks. */
    private static final String ELSE_BRANCH = "else";

    /** Generated field name carrying the injected JPA entity manager (singular-FK loader only). */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** Generated parameter name for the target relationship class on the FK loader helper. */
    private static final String LOADER_TYPE_PARAM = "targetType";

    /** {@code IdentifiableReference} — a related row named by its id alone. */
    private static final ClassName IDENTIFIABLE_REFERENCE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.patch", "IdentifiableReference");

    /** The diagnostic a FK swap raises when the wire value carries no id. */
    private static final String FK_NULL_ID_MESSAGE = "Relationship FK swap requires a non-null 'id' value";

    /** Generated parameter name for the raw wire id on the FK loader helper. */
    private static final String LOADER_RAW_ID_PARAM = "rawId";

    /** Generated local name for the resolved Java id type during FK loading. */
    private static final String LOADER_ID_JAVA_TYPE = "idJavaType";

    /** Generated local name for the coerced id during FK loading. */
    private static final String LOADER_COERCED_ID = "coercedId";

    /** Generated local name for the resolved entity returned by {@code EntityManager.find}. */
    private static final String LOADER_RESOLVED = "resolved";

    /** Code template for the {@code else if (idJavaType == X.class)} arms in the FK loader. */
    private static final String LOADER_TYPE_BRANCH = "else if ($N == $T.class)";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /**
     * Field names the {@code MERGE_DTO} path may read, or
     * {@code null} when the partial source is the domain type itself
     * (SAME / SINGLE topology) and every applicable property is
     * mergeable. Non-null only in split topology, where a read-only
     * field excluded from the {@code *PatchRequest} record has no
     * accessor for {@code applyMergeDto} to read.
     */
    @Nullable
    private final Set<String> patchRequestMembers;

    /** Helper that emits the RFC 6902 walker triple — keeps this class under the method-count budget. */
    private final JsonPatchWalkerEmitter jsonPatchEmitter;

    /** Helper that emits the {@code asScalarAssignments} override used by single-statement filtered PATCH. */
    private final ScalarAssignmentEmitter scalarAssignmentEmitter;

    /** Helper that emits the {@code applyMergeDto} override. */
    private final MergeDtoMethodEmitter mergeDtoEmitter;

    /**
     * Creates a new applier generator whose {@code applyMergeDto}
     * reads every applicable property — used when the partial source
     * is the domain type itself (SAME / SINGLE topology) and by test
     * harnesses.
     *
     * @param metadata      the entity metadata
     * @param processorName the canonical processor name for the
     *                      {@code @Generated} annotation
     */
    public PatchApplierGenerator(final EntityMetadata metadata, final String processorName) {

        this(metadata, processorName, null);
    }

    /**
     * Creates a new applier generator constrained to the given
     * {@code *PatchRequest} member field names.
     *
     * <p>
     * In SPLIT topology the {@code MERGE_DTO} partial is the
     * generated {@code *PatchRequest} record, which omits read-only
     * and server-allocated fields. {@code applyMergeDto} can only
     * read accessors that exist on that record, so the emitted
     * field copies are narrowed to {@code patchRequestMembers}.
     * </p>
     *
     * @param metadata            the entity metadata
     * @param processorName       the canonical processor name for the
     *                            {@code @Generated} annotation
     * @param patchRequestMembers the field names present in the
     *                            {@code *PatchRequest} record, or
     *                            {@code null} for no narrowing
     */
    public PatchApplierGenerator(
        final EntityMetadata metadata, final String processorName, final @Nullable Set<String> patchRequestMembers) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");

        if (patchRequestMembers == null || metadata.bodyTypes().patchRequest() == null) {

            this.patchRequestMembers = null;
        } else {

            this.patchRequestMembers = Set.copyOf(patchRequestMembers);
        }
        final Set<String> immutableFields = PatchPropertyClassifier.businessKeyFieldNames(metadata);
        this.jsonPatchEmitter = new JsonPatchWalkerEmitter(metadata);
        this.scalarAssignmentEmitter = new ScalarAssignmentEmitter(metadata, this.patchRequestMembers, immutableFields);
        this.mergeDtoEmitter = new MergeDtoMethodEmitter(metadata.patch().mergeNullSemantic(), immutableFields)
            .rebuildingReferencesOf(metadata);
    }

    /**
     * Generates the per-entity {@code PatchApplier} class.
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final ClassName targetType = domainType();
        final ClassName partialType = partialType(metadata);
        final ClassName generatedName = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SUFFIX);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(generatedName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(GENERATED_VALUE_ATTR, "$S", processorName)
                .build())
            .addSuperinterface(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, targetType));

        if (new RelationshipPatchPolicy(metadata).loadsReferences(targetType)) {

            if (metadata.adapterPlan().hasJpaOutput()) {

                builder.addField(FieldSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD)
                    .addAnnotation(SpringClassNames.PERSISTENCE_CONTEXT)
                    .addModifiers(Modifier.PRIVATE)
                    .build());
                builder.addMethod(buildLoadReferenceHelper());
            } else {

                builder.addMethod(buildStorelessLoadReferenceHelper());
            }
        }
        builder.addMethod(buildConstructor(targetType));
        builder
            .addMethod(mergeDtoEmitter.build(targetType, partialType, mergeDtoProperties(), DomainShape.of(metadata)));
        builder.addMethod(buildApplyMergePatch(targetType));
        jsonPatchEmitter.addAll(builder, targetType);
        scalarAssignmentEmitter.addTo(builder, targetType, partialType);

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Resolves the application-layer domain type the applier
     * targets — the entity type itself in {@code SAME} mode, the
     * user-declared domain type otherwise.
     *
     * @return the domain target {@link ClassName}.
     */
    private ClassName domainType() {

        return DomainTypes.domainOf(metadata);
    }

    /**
     * Resolves the {@code MERGE_DTO} partial source type — the
     * dedicated {@code {Entity}PatchRequest} record when present, or
     * the request body type for the entity's DTO topology. In the
     * collapsed (NONE) topology the request body and the domain
     * type coincide; in SINGLE topology the request body is the
     * unified {@code {Entity}Dto} the parser deserialises into.
     * The {@code MergeDtoPatchParser} bean must stay aligned.
     *
     * @param  metadata the entity metadata.
     * @return          the partial source {@link ClassName}.
     */
    static ClassName partialType(final EntityMetadata metadata) {

        final ClassName patchRequest = metadata.bodyTypes().patchRequest();

        if (patchRequest != null) {

            return patchRequest;
        }
        return metadata.bodyTypes().request();
    }

    private MethodSpec buildConstructor(final ClassName targetType) {

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        // The static holder is how the Spring Data JPA repository fragment reaches this applier when it
        // patches rows selected by a filter, and it is JPA-only. A reactive entity has no such fragment
        // — its applier is reached through the reactive patch service — so registering there would drag
        // the JPA persistence module onto a stack that does not have it.
        if (metadata.adapterPlan().hasJpaOutput()) {

            builder.addStatement("$T.register($T.class, this)", SpringClassNames.PATCH_APPLIER_HOLDER, targetType);
        } else {

            builder.addComment("Reached through the entity's patch service; no filter-driven registry to join.");
        }
        return builder.build();
    }

    /**
     * Builds the FK-swap id resolver for a store with no JPA metamodel.
     *
     * <p>
     * The JPA form reads the related entity's id type from the metamodel
     * and loads the row to prove it exists. Neither is available — nor
     * needed — elsewhere: the id type is known at compile time, and the
     * swap writes a foreign key the database's own constraint validates
     * on write. The helper therefore only coerces the raw value, and
     * keeps the JPA form's shape — a carrier the caller reads the id back
     * off — so both stores share one emission at every call site.
     * </p>
     *
     * @return the id-resolving helper.
     */
    private MethodSpec buildStorelessLoadReferenceHelper() {

        final TypeVariableName typeVar = TypeVariableName.get("T");
        final ParameterizedTypeName classOfT = ParameterizedTypeName.get(ClassName.get(Class.class), typeVar);
        final TypeName idType = metadata.boxedIdType();

        return MethodSpec.methodBuilder(JsonPatchRelationshipCases.LOAD_REFERENCE_HELPER)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(typeVar)
            .returns(ParameterizedTypeName.get(IDENTIFIABLE_REFERENCE, idType))
            .addParameter(ParameterSpec.builder(classOfT, LOADER_TYPE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, LOADER_RAW_ID_PARAM)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .addModifiers(Modifier.FINAL)
                .build())
            .beginControlFlow(NULL_GUARD, LOADER_RAW_ID_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, FK_NULL_ID_MESSAGE)
            .endControlFlow()
            .addStatement("return new $T<>($L)", IDENTIFIABLE_REFERENCE, coerceIdExpression(idType))
            .build();
    }

    /**
     * Returns the expression coercing a raw patch value into the id type.
     *
     * @param  idType the entity's boxed id type.
     * @return        the coercion expression.
     */
    private static CodeBlock coerceIdExpression(final TypeName idType) {

        if (ClassName.get(Long.class).equals(idType)) {

            return CodeBlock.of("$T.toLongValue($N)", SpringClassNames.PATCH_VALUE_COERCION, LOADER_RAW_ID_PARAM);
        }

        if (ClassName.get(String.class).equals(idType)) {

            return CodeBlock.of("$T.toStringValue($N)", SpringClassNames.PATCH_VALUE_COERCION, LOADER_RAW_ID_PARAM);
        }
        return CodeBlock.of("$T.toUuid($N)", SpringClassNames.PATCH_VALUE_COERCION, LOADER_RAW_ID_PARAM);
    }

    private MethodSpec buildLoadReferenceHelper() {

        final TypeVariableName typeVar = TypeVariableName.get("T");
        final ParameterizedTypeName classOfT = ParameterizedTypeName.get(ClassName.get(Class.class), typeVar);
        final ParameterizedTypeName wildcardClass
            = ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class));

        final MethodSpec.Builder method = MethodSpec.methodBuilder(JsonPatchRelationshipCases.LOAD_REFERENCE_HELPER)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(typeVar)
            .returns(typeVar)
            .addParameter(ParameterSpec.builder(classOfT, LOADER_TYPE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, LOADER_RAW_ID_PARAM)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .addModifiers(Modifier.FINAL)
                .build());

        method.beginControlFlow(NULL_GUARD, LOADER_RAW_ID_PARAM)
            .addStatement(THROW_TEMPLATE, SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, FK_NULL_ID_MESSAGE)
            .endControlFlow();
        method.addStatement("final $T $N = $N.getMetamodel().entity($N).getIdType().getJavaType()", wildcardClass,
            LOADER_ID_JAVA_TYPE, ENTITY_MANAGER_FIELD, LOADER_TYPE_PARAM);
        method.addStatement("final $T $N", Object.class, LOADER_COERCED_ID);
        method.beginControlFlow("if ($N == $T.class)", LOADER_ID_JAVA_TYPE, ClassName.get("java.util", "UUID"))
            .addStatement("$N = $T.toUuid($N)", LOADER_COERCED_ID, SpringClassNames.PATCH_VALUE_COERCION,
                LOADER_RAW_ID_PARAM)
            .nextControlFlow(LOADER_TYPE_BRANCH, LOADER_ID_JAVA_TYPE, ClassName.get(Long.class))
            .addStatement("$N = $T.toLongValue($N)", LOADER_COERCED_ID, SpringClassNames.PATCH_VALUE_COERCION,
                LOADER_RAW_ID_PARAM)
            .nextControlFlow(LOADER_TYPE_BRANCH, LOADER_ID_JAVA_TYPE, ClassName.get(String.class))
            .addStatement("$N = $T.toStringValue($N)", LOADER_COERCED_ID, SpringClassNames.PATCH_VALUE_COERCION,
                LOADER_RAW_ID_PARAM)
            .nextControlFlow(ELSE_BRANCH)
            .addStatement("throw new $T($S + $N.getName())", SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
                "Unsupported relationship id type for PATCH FK swap: ", LOADER_ID_JAVA_TYPE)
            .endControlFlow();
        method.addStatement("final $T $N = $N.find($N, $N)", typeVar, LOADER_RESOLVED, ENTITY_MANAGER_FIELD,
            LOADER_TYPE_PARAM, LOADER_COERCED_ID);
        method.beginControlFlow(NULL_GUARD, LOADER_RESOLVED)
            .addStatement("throw new $T($S + $N.getSimpleName() + $S + $N)",
                SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, "No ", LOADER_TYPE_PARAM, " exists for id ",
                LOADER_COERCED_ID)
            .endControlFlow();
        method.addStatement("return $N", LOADER_RESOLVED);
        return method.build();
    }

    private MethodSpec buildApplyMergePatch(final ClassName targetType) {

        final List<PropertyDescriptor> properties = applicableProperties();
        final MethodSpec.Builder method = MethodSpec.methodBuilder("applyMergePatch")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(targetType)
            .addParameter(ParameterSpec.builder(targetType, TARGET_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.MERGE_PATCH, PATCH_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(OPEN_BUILDER_TEMPLATE, BUILDER_LOCAL, TARGET_PARAM)
            .beginControlFlow("for (final var entry : $N.fields().entrySet())", PATCH_PARAM)
            .addStatement("final $T $N = entry.getKey()", String.class, NAME_LOCAL)
            .addStatement("final $T $N = entry.getValue()", Object.class, VALUE_LOCAL)
            .beginControlFlow("switch ($N)", NAME_LOCAL);

        if (PatchPropertyClassifier.hasParameterisedCollection(properties)) {

            method.addAnnotation(AnnotationSpec.builder(SuppressWarnings.class)
                .addMember(GENERATED_VALUE_ATTR, "$S", "unchecked")
                .build());
        }

        for (final PropertyDescriptor property: properties) {

            if (!StateFieldPatchRefusal.appendIfStateField(method, metadata, property)) {

                appendMergePatchCase(method, property, targetType);
            }
        }
        method.addCode("default -> throw new $T($S + $N + $S);\n", SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION,
            "MergePatch references unknown field '", NAME_LOCAL, "'");
        method.endControlFlow();
        method.endControlFlow();
        method.addStatement(BUILD_RETURN_TEMPLATE, BUILDER_LOCAL);
        return method.build();
    }

    private void appendMergePatchCase(
        final MethodSpec.Builder method, final PropertyDescriptor property, final ClassName patchedType) {

        final EmbeddableTypeInfo embeddable = jsonPatchEmitter.lookupEmbeddable(property);

        if (embeddable != null) {

            JsonPatchEmbeddableCases.appendMergePatchCase(method, property, embeddable);
        } else if (property.isRelationship()) {

            if (PatchPropertyClassifier.isCollectionRelationship(property)
                && property.relationship().codegen().patchable()) {

                MergePatchWholesaleReplaceCases.appendCollectionRelationshipCase(method, property,
                    JsonPatchRelationshipCases.assignedType(property, patchedType, metadata.entityTypeName()),
                    JsonPatchRelationshipCases.ReferenceShape.of(metadata.adapterPlan(),
                        patchedType.equals(metadata.entityTypeName())),
                    InverseOneToManyReconciler.reconciles(metadata.adapterPlan(), property));
            } else if (!property.relationship().isCollection()
                && JsonPatchRelationshipCases.ReferenceShape.of(metadata.adapterPlan(),
                    patchedType.equals(metadata.entityTypeName()))
                    == JsonPatchRelationshipCases.ReferenceShape.MANAGED_ROW) {

                MergePatchWholesaleReplaceCases.appendSingularRelationshipCase(method, property);
            } else {

                appendMergePatchRelationshipRejectCase(method, property);
            }
        } else if (MergePatchWholesaleReplaceCases.isSetElementCollection(property)) {

            MergePatchWholesaleReplaceCases.appendSetElementCollectionCase(method, property);
        } else {

            method.addCode("case $S -> $N.$N($L);\n", property.fieldName(), BUILDER_LOCAL, property.fieldName(),
                PatchValueCoercionDispatcher.coerce(property.type(), property.isEnum(), VALUE_LOCAL));
        }
    }

    private List<PropertyDescriptor> applicableProperties() {

        final List<PropertyDescriptor> all
            = new ArrayList<>(metadata.parentProperties().size() + metadata.properties().size());

        for (final PropertyDescriptor property: metadata.parentProperties()) {

            if (PatchPropertyClassifier.isApplicable(property)) {

                all.add(property);
            }
        }

        // A grouped holder is skipped when the domain never declared it: the merge writes through the
        // domain's own builder, which has a setter per flat component and none for the holder. The
        // grouping is carried by the generated mapper instead, which has a type on each end and can
        // bridge between them; here there is only one shape, and it is the flat one.
        final boolean skipHolders = ValueObjectGrouping.domainKeepsFlatMembers(metadata, domainType());

        for (final PropertyDescriptor property: metadata.properties()) {

            if (PatchPropertyClassifier.isApplicable(property)
                && !(skipHolders && ValueObjectGrouping.isHolder(metadata, property))) {

                all.add(property);
            }
        }
        return all;
    }

    private List<PropertyDescriptor> mergeDtoProperties() {

        final Set<String> members = patchRequestMembers;
        final List<PropertyDescriptor> chosen;

        if (members == null) {

            chosen = withoutStateField(applicableProperties());
        } else {

            chosen = narrowedTo(withoutStateField(applicableProperties()), members);
        }

        // The descriptors must describe the partial the method casts to: the generated patch record
        // carries boxed primitives so a field can be left out, whereas a request DTO reused as the
        // partial keeps the entity's own types.
        if (metadata.bodyTypes().patchRequest() == null) {

            return chosen;
        }
        return PatchShape.boxed(chosen);
    }

    private List<PropertyDescriptor> withoutStateField(final List<PropertyDescriptor> properties) {

        final List<PropertyDescriptor> kept = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            if (!metadata.stateMachine().isStateField(property.fieldName())) {

                kept.add(property);
            }
        }
        return kept;
    }

    private static
        List<PropertyDescriptor> narrowedTo(final List<PropertyDescriptor> applicable, final Set<String> members) {

        final List<PropertyDescriptor> narrowed = new ArrayList<>(applicable.size());

        for (final PropertyDescriptor property: applicable) {

            if (members.contains(property.fieldName())) {

                narrowed.add(property);
            }
        }
        return narrowed;
    }

    private static void appendMergePatchRelationshipRejectCase(
        final MethodSpec.Builder method, final PropertyDescriptor property) {

        final String reason = "Merge Patch on relationship field '"
            + property.fieldName()
            + "' is not supported — PATCH the related resource directly via its own endpoint";
        method.addCode("case $S -> throw new $T($S);\n", property.fieldName(),
            SpringClassNames.INVALID_PATCH_OPERATION_EXCEPTION, reason);
    }
}
