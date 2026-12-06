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
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;

/**
 * Emits the create-or-update and the replacement of a generated Spring Data JDBC output adapter, and for a versioned
 * or auditable entity the {@code saveVersioned} and {@code updateByIdVersioned} variants that report the stored row's
 * freshness coordinates.
 *
 * <p>
 * Split from {@link JdbcOutputAdapterGenerator}, which decides which methods an entity's surface has. The version and
 * the audit instants live on the stored entity alone, so the variant that reports them is the one body, and the plain
 * write delegates to it and drops the snapshot: the {@code ETag} a client receives and the row the store holds are read
 * from the same entity.
 * </p>
 *
 * {@snippet :
 *
 * JdbcWriteMethodsEmitter writes = new JdbcWriteMethodsEmitter(metadata, ownership, references, trash);
 * writes.addSave(builder, entityType, domainType);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcWriteMethodsEmitter {

    /** The injected aggregate-template field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The local holding the entity written to the database. */
    private static final String ENTITY_LOCAL = "entity";

    /** The local holding a freshly assigned id. */
    private static final String NEW_ID_LOCAL = "newId";

    /** The local holding the entity the store handed back. */
    private static final String SAVED_LOCAL = "saved";

    /** The {@code save} method name. */
    private static final String SAVE = "save";

    /** The {@code updateById} method name. */
    private static final String UPDATE_BY_ID = "updateById";

    /** The {@code List} type the batch surface returns. */
    private static final ClassName LIST_TYPE = ClassName.get(List.class);

    /** The {@code ArrayList} type the batch result accumulates into. */
    private static final ClassName ARRAY_LIST_TYPE = ClassName.get(ArrayList.class);

    /** The statement declaring the entity a write stores. */
    private static final String DECLARE_ENTITY = "final $T $N = $L";

    /** The prefix of a statement returning an expression. */
    private static final String RETURN_PREFIX = "return ";

    /** The trailing builder call re-applying an id. */
    private static final String BUILD_SUFFIX = ".build()";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** Emits the row-ownership narrowing of an owned entity's writes. */
    private final JdbcOwnershipEmitter ownership;

    /** Emits the read-scope check of a reference to an owned entity. */
    private final JdbcReferenceScope references;

    /** Emits the soft delete of a soft-deleting entity, which its writes must not resurrect. */
    private final JdbcSoftDeleteEmitter trash;

    /** Emits the audit stamping of the entity a write stores. */
    private final AuditStampEmitter audit;

    /** Whether the entity reports a version or an audit instant as a snapshot. */
    private final boolean snapshotted;

    /** Emits the write of the collections stored outside the aggregate. */
    private final JdbcCollectionLinks collections;

    /**
     * Creates the write-method emission for one entity.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's ownership narrowing.
     * @param referenceScope   the entity's reference read-scope checks.
     * @param softDelete       the entity's soft-delete emitter.
     * @param collectionLinks  the entity's collections stored outside the aggregate.
     */
    JdbcWriteMethodsEmitter(
        final EntityMetadata entityMetadata, final JdbcOwnershipEmitter ownershipEmitter,
        final JdbcReferenceScope referenceScope, final JdbcSoftDeleteEmitter softDelete,
        final JdbcCollectionLinks collectionLinks) {

        this.metadata = entityMetadata;
        this.collections = collectionLinks;
        this.ownership = ownershipEmitter;
        this.references = referenceScope;
        this.trash = softDelete;
        this.audit = new AuditStampEmitter(entityMetadata);
        this.snapshotted = EntitySnapshot.captured(entityMetadata);
    }

    /**
     * The audit stamping of the entity, which the compare-and-set write stamps its replacement with as well.
     *
     * @return the audit stamping.
     */
    AuditStampEmitter auditStamp() {

        return audit;
    }

    /**
     * Adds the audit-stamp field of an auditable entity.
     *
     * @param adapter the adapter under construction.
     */
    void addAuditField(final TypeSpec.Builder adapter) {

        audit.addField(adapter);
    }

    /**
     * Injects the application's auditor into the adapter of an auditable entity.
     *
     * @param constructor the adapter's constructor under construction.
     */
    void injectAudit(final MethodSpec.Builder constructor) {

        audit.inject(constructor);
    }

    // A versioned or auditable entity's domain type omits the version and the audit instants, so the write that
    // returns the stored row also reports them: the plain write delegates to it and drops the snapshot, which keeps
    // the one body the ETag and the stored row are both read from.
    void addSave(final TypeSpec.Builder builder, final ClassName entityType, final ClassName domainType) {

        if (!snapshotted) {

            builder.addMethod(saveMethod(entityType, domainType, false));
            return;
        }
        builder.addMethod(saveMethod(entityType, domainType, true))
            .addMethod(EntitySnapshot.plainWrite(SAVE, domainType, List.of(modelParameter(domainType))));
    }

    void addUpdateById(
        final TypeSpec.Builder builder, final ClassName entityType, final ClassName domainType, final TypeName idType) {

        if (!snapshotted) {

            builder.addMethod(updateByIdMethod(entityType, domainType, idType, false));
            return;
        }
        builder.addMethod(updateByIdMethod(entityType, domainType, idType, true))
            .addMethod(EntitySnapshot.plainWrite(UPDATE_BY_ID, domainType,
                List.of(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build(),
                    modelParameter(domainType))));
    }

    private static ParameterSpec modelParameter(final ClassName domainType) {

        return ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build();
    }

    // The statement returning what a write stored: the mapped domain model alone, or paired with the snapshot read off
    // the entity the store handed back, so the version and instants are those the write produced.
    private CodeBlock returnStored(final boolean mapped, final boolean versioned) {

        final String body;

        if (mapped) {

            body = MAPPER_FIELD + ".toDomain(" + SAVED_LOCAL + ")";
        } else {

            body = SAVED_LOCAL;
        }

        if (versioned) {

            return CodeBlock.builder()
                .addStatement("return new $T<>(" + body + ", " + EntitySnapshot.expression(metadata, SAVED_LOCAL) + ")",
                    SpringClassNames.VERSIONED_RESULT, SpringClassNames.VERSION_SNAPSHOT)
                .build();
        }
        return CodeBlock.builder().addStatement(RETURN_PREFIX + body).build();
    }

    private MethodSpec saveMethod(final ClassName entityType, final ClassName domainType, final boolean versioned) {

        final boolean mapped = !entityType.equals(domainType);
        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T " + NEW_ID_LOCAL + " = $N.getId() == null ? $T.randomUUID() : $N.getId()",
            metadata.boxedIdType(), MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM);
        code.add(audit.mark());
        code.addStatement(DECLARE_ENTITY, entityType, ENTITY_LOCAL, entityFrom(mapped, NEW_ID_LOCAL));
        code.add(references.checks(ENTITY_LOCAL));

        // Spring Data JDBC infers insert-versus-update from whether the aggregate looks new, so an
        // entity carrying a caller-assigned id would be treated as an update of a row that does not
        // exist. The explicit existence check restores the port's create-or-update contract.
        if (ownership.applies()) {

            appendOwnedUpsert(code, entityType, domainType);
        } else if (trash.applies()) {

            code.add(trash.upsert(entityType, domainType, ENTITY_LOCAL, NEW_ID_LOCAL, TEMPLATE_FIELD));
        } else {

            code.addStatement(
                "final $T saved = $N.existsById("
                    + NEW_ID_LOCAL
                    + ", $T.class)\n    ? $N.update($L)"
                    + "\n    : $N.insert($N)",
                entityType, TEMPLATE_FIELD, entityType, TEMPLATE_FIELD, updated(), TEMPLATE_FIELD, ENTITY_LOCAL);
        }

        code.add(collections.call(NEW_ID_LOCAL));
        code.add(returnStored(mapped, versioned));

        return MethodSpec.methodBuilder(EntitySnapshot.versionedName(SAVE, versioned))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(EntitySnapshot.writeResult(domainType, versioned))
            .addParameter(modelParameter(domainType))
            .addCode(code.build())
            .build();
    }

    // An owned row is replaced only when the caller may change it. A row with that id outside the writable
    // scope belongs to another subject, or is shared and read-only to this one: updating it would overwrite
    // that row, and inserting would collide with it, so the create is reported exactly as an absent id is.
    private
        void appendOwnedUpsert(final CodeBlock.Builder code, final ClassName entityType, final ClassName domainType) {

        code.addStatement("final $T saved", entityType)
            .beginControlFlow("if ($L)", ownership.writable(NEW_ID_LOCAL))
            .addStatement("saved = $N.update($L)", TEMPLATE_FIELD, updated())
            .nextControlFlow("else if ($N.existsById($N, $T.class))", TEMPLATE_FIELD, NEW_ID_LOCAL, entityType)
            .addStatement(ownership.notFound(domainType, NEW_ID_LOCAL))
            .nextControlFlow("else")
            .addStatement("saved = $N.insert($N)", TEMPLATE_FIELD, ENTITY_LOCAL)
            .endControlFlow();
    }

    // The entity handed to an update of an existing row. The model holds no version, so a versioned entity is first
    // given the version its row holds: Spring Data JDBC then checks and advances it, where an entity without one would
    // be written unchecked and leave two representations with the same ETag.
    private CodeBlock updated() {

        if (metadata.versioned()) {

            return CodeBlock.of("$N.withStoredVersion($N)", JdbcConditionalWriteEmitter.FIELD_NAME, ENTITY_LOCAL);
        }
        return CodeBlock.of("$N", ENTITY_LOCAL);
    }

    // The entity a write stores: the model mapped, given the identifier the write addresses and, for an auditable
    // entity, the mark of this write. Nothing the caller sent can reach the audit properties, as the model has none and
    // the stamp overwrites them either way.
    private CodeBlock entityFrom(final boolean mapped, final String idLocal) {

        final String source;

        if (mapped) {

            source = MAPPER_FIELD + ".toEntity(" + MODEL_PARAM + ")";
        } else {

            source = MODEL_PARAM;
        }
        return CodeBlock.of(source + ".toBuilder().id($N)" + audit.stamp() + BUILD_SUFFIX, idLocal);
    }

    private MethodSpec updateByIdMethod(
        final ClassName entityType, final ClassName domainType, final TypeName idType, final boolean versioned) {

        final boolean mapped = !entityType.equals(domainType);
        final CodeBlock.Builder code = CodeBlock.builder();

        if (ownership.applies()) {

            code.add(ownership.writableGate(domainType, ID_PARAM));
        }

        code.add(audit.mark());
        code.addStatement(DECLARE_ENTITY, entityType, ENTITY_LOCAL, entityFrom(mapped, ID_PARAM));
        code.add(references.checks(ENTITY_LOCAL));

        if (trash.applies()) {

            code.add(trash.replace(entityType, domainType, ENTITY_LOCAL, ID_PARAM));
        } else {

            code.addStatement("final $T saved = $N.update($L)", entityType, TEMPLATE_FIELD, updated());
        }

        code.add(collections.call(ID_PARAM));
        code.add(returnStored(mapped, versioned));

        return MethodSpec.methodBuilder(EntitySnapshot.versionedName(UPDATE_BY_ID, versioned))
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(EntitySnapshot.writeResult(domainType, versioned))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(modelParameter(domainType))
            .addCode(code.build())
            .build();
    }

    // Spring Data JDBC has no batch-write API of its own, and each item must keep the same
    // create-or-update decision a single save makes, so the batch is driven through the same
    // save path per item inside one transaction rather than a blind multi-row INSERT.
    MethodSpec saveAllMethod(final ClassName domainType) {

        final ParameterizedTypeName listOfDomain = ParameterizedTypeName.get(LIST_TYPE, domainType);
        final ParameterizedTypeName wildcardList
            = ParameterizedTypeName.get(LIST_TYPE, WildcardTypeName.subtypeOf(domainType));

        return MethodSpec.methodBuilder("saveAll")
            .addAnnotation(Override.class)
            .addAnnotation(ActionClassNames.TRANSACTIONAL)
            .addModifiers(Modifier.PUBLIC)
            .returns(listOfDomain)
            .addParameter(ParameterSpec.builder(wildcardList, "items").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T $N = new $T<>(items.size())", listOfDomain, SAVED_LOCAL, ARRAY_LIST_TYPE)
            .beginControlFlow("for (final $T item: items)", domainType)
            .addStatement(SAVED_LOCAL + ".add(save(item))")
            .endControlFlow()
            .addStatement(RETURN_PREFIX + SAVED_LOCAL)
            .build();
    }
}
