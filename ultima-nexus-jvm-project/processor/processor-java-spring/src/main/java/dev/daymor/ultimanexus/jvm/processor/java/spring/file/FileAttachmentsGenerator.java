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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;

/**
 * Generates the blocking {@code {Entity}FileAttachments} service holding an uploaded attachment's
 * write pipeline.
 *
 * <p>
 * The generated upload endpoint and any server-side caller store a file through the same service, so a
 * cover an application extracts from an audio file is checked and derived exactly like one a person
 * uploads. {@code attach} runs in a defined order: every inspector reads the file, every derivation
 * computes its files — both before anything is written, so a refusal stores nothing — then the file is
 * stored and recorded, each derived file is stored and recorded against the same owner and upload, and,
 * for an attachment holding one file or one files are derived from, the upload becomes the owner's
 * current one — decided in the database, so two overlapping uploads leave the later one — and only the
 * upload it replaced is removed. A failure part-way takes back every write made so far. {@code detach}
 * removes a file and, for a source, the files derived from it: rows first, then objects, so a failure
 * between them leaves only unreachable objects, never a row whose download fails.
 * </p>
 *
 * <p>
 * An attachment derived in the background is left out of {@code attach}: nothing derives it before the upload is
 * answered. Once the upload is recorded, current and announced, {@code attach} enqueues its derivation on the
 * framework's job queue, keyed by the owner, and the generated job handler derives it. The conditional
 * {@code attachIfEmpty} enqueues only when it won the empty slot. Its files are still removed with the upload
 * they were derived from, like any derived file.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile service = new FileAttachmentsGenerator(config, shape).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentShape
 * @since  0.9.0
 */
public final class FileAttachmentsGenerator {

    /** The field holding the tenant of the unit of work, for the attachment of a tenant-scoped entity. */
    static final String TENANT_FIELD = "tenantContext";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The storage port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The repository field name. */
    private static final String REPO_FIELD = "fileRepository";

    /** The bucket constant name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The owner id parameter name. */
    private static final String ID_PARAM = "id";

    /** The upload parameter name. */
    private static final String UPLOAD_PARAM = "upload";

    /** The write-record parameter name. */
    private static final String WRITES_PARAM = "writes";

    /** The upload identifier every row an upload records carries. */
    private static final String SOURCE_PARAM = "sourceId";

    /** The helper removing the rows one upload recorded. */
    private static final String REMOVE_UPLOAD = "removeUpload";

    /** The local holding the upload an attach replaced. */
    private static final String PREVIOUS_LOCAL = "previous";

    /** Opens a try block. */
    private static final String TRY = "try";

    /** Returns the list of objects whose rows were removed. */
    private static final String RETURN_ABANDONED = "return abandoned";

    /** Whether a conditional upload claimed the owner's empty slot. */
    private static final String CLAIMED_LOCAL = "claimed";

    /** The field holding the ledger of the objects the deduplicated files share. */
    private static final String BLOBS_FIELD = DerivedFileWrites.BLOBS_FIELD;

    /** The constant naming the ledger table. */
    private static final String BLOB_TABLE_FIELD = "BLOB_TABLE";

    /** The JDBC operations parameter the ledger is built from. */
    private static final String JDBC_PARAM = "jdbc";

    /** The field publishing the stored-file announcement. */
    private static final String EVENTS_FIELD = "events";

    /** The field holding the job queue background derivations are scheduled on. */
    private static final String JOB_QUEUE_FIELD = "jobQueue";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates the generator.
     *
     * @param config the attachment's storage and naming configuration.
     * @param shape  the attachment's shape.
     */
    public FileAttachmentsGenerator(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Generates the attachment service.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(shape.attachmentsType().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(AttachmentFields.constant(BUCKET_FIELD, config.bucket()))
            .addField(UploadLimitsField.of(SpringFileClassNames.FILE_UPLOAD_LIMITS, config.contentTypes(),
                config.maximumBytes()));

        if (shape.deduplicated()) {

            builder.addField(AttachmentFields.constant(BLOB_TABLE_FIELD, shape.blobTable()));
        }

        for (final DerivedAttachment derived: shape.derivations()) {

            builder.addField(AttachmentFields.constant(derived.bucketConstant(), derived.bucket()));
        }
        addFieldsAndConstructor(builder);
        builder.addMethod(attachMethod(plainArrival()))
            .addMethods(new AttachmentDetachMethods(config, shape).methods());

        if (shape.keepsCurrent()) {

            builder.addMethod(attachMethod(Arrival.CLAIM));
        }

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            builder.addMethod(DerivedFileWrites.recordMethod(config.ownerIdType(), derived));
        }

        if (shape.keepsCurrent()) {

            builder.addMethod(removeUploadMethod());
        }

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void addFieldsAndConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.FILE_STORAGE_PORT, PORT_FIELD);
        AttachmentFields.inject(builder, constructor, config.fileRepositoryType(), REPO_FIELD);
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.APPLICATION_EVENT_PUBLISHER, EVENTS_FIELD);

        // The objects of a tenant-scoped entity's attachment live under their tenant's prefix, and its ledger of
        // shared objects is the tenant's own: neither is ever shared with another tenant.
        if (shape.tenantScoped()) {

            AttachmentFields.inject(builder, constructor, SpringFileClassNames.TENANT_CONTEXT, TENANT_FIELD);
        }

        if (shape.deduplicated()) {

            builder.addField(
                FieldSpec.builder(SpringFileClassNames.CONTENT_BLOBS, BLOBS_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructor.addParameter(ParameterSpec.builder(SpringFileClassNames.JDBC_OPERATIONS, JDBC_PARAM)
                .addModifiers(Modifier.FINAL)
                .build()).addCode(ledger());
        }

        for (final ClassName inspector: shape.inspectors()) {

            AttachmentFields.inject(builder, constructor, inspector, AttachmentFields.fieldNameOf(inspector));
        }

        // Every derived attachment's rows go with the upload they were derived from, so each repository is
        // injected; only a derivation run inside the upload is.
        for (final DerivedAttachment derived: shape.derivations()) {

            AttachmentFields.inject(builder, constructor, derived.fileRepositoryType(), derived.repositoryField());
        }

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            AttachmentFields.inject(builder, constructor, derived.derivationType(), derived.derivationField());
        }

        if (!shape.backgroundDerivations().isEmpty()) {

            AttachmentFields.inject(builder, constructor, SpringFileClassNames.JOB_QUEUE_PORT, JOB_QUEUE_FIELD);
        }
        builder.addMethod(constructor.build());
    }

    // The ledger of a tenant-scoped attachment is the tenant's: one row per tenant and checksum under the row-level
    // strategy, the table of the tenant's own schema under the schema strategy. Either refuses to run without a tenant.
    private CodeBlock ledger() {

        final String factory;

        switch (shape.tenancy()) {

            case ROW_LEVEL -> factory = "rowLevel";

            case SCHEMA -> factory = "schemaPerTenant";

            default -> {

                return CodeBlock.builder()
                    .addStatement("this.$N = new $T($N, $N)", BLOBS_FIELD, SpringFileClassNames.JDBC_CONTENT_BLOBS,
                        JDBC_PARAM, BLOB_TABLE_FIELD)
                    .build();
            }
        }
        return CodeBlock.builder()
            .addStatement("this.$N = $T.$N($N, $N, $N::requireTenantId)", BLOBS_FIELD,
                SpringFileClassNames.JDBC_CONTENT_BLOBS, factory, JDBC_PARAM, BLOB_TABLE_FIELD, TENANT_FIELD)
            .build();
    }

    /**
     * The statement declaring the record of one operation's writes: its keys start with the tenant's prefix when a
     * tenant owns the attachment.
     *
     * @param  name         the local's name.
     * @param  tenantScoped whether a tenant owns the attachment.
     * @return              the statement.
     */
    static CodeBlock newWrites(final String name, final boolean tenantScoped) {

        if (tenantScoped) {

            return CodeBlock.builder()
                .addStatement("final $T $N = new $T($N.requireTenantId())", SpringFileClassNames.FILE_WRITES, name,
                    SpringFileClassNames.FILE_WRITES, TENANT_FIELD)
                .build();
        }
        return CodeBlock.builder()
            .addStatement("final $T $N = new $T()", SpringFileClassNames.FILE_WRITES, name,
                SpringFileClassNames.FILE_WRITES)
            .build();
    }

    // The conditional attach writes exactly as the plain one and differs only in how it becomes current: it
    // claims the owner's empty slot rather than moving the slot to itself, and takes back everything it wrote
    // when another upload already holds it. Deciding emptiness before writing would race a concurrent upload.
    private MethodSpec attachMethod(final Arrival arrival) {

        final MethodSpec.Builder method = signature(arrival).addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringFileClassNames.UPLOADED_FILE, UPLOAD_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            // The declaration binds every caller, not only the upload endpoint: server code attaching a file
            // it received elsewhere is held to the same types and size.
            .addStatement("$N.rejectUnsupportedType($N.contentType())", UploadLimitsField.NAME, UPLOAD_PARAM)
            .addStatement("$N.rejectOversized($N.size())", UploadLimitsField.NAME, UPLOAD_PARAM);

        for (final ClassName inspector: shape.inspectors()) {

            method.addStatement("$N.inspect($N)", AttachmentFields.fieldNameOf(inspector), UPLOAD_PARAM);
        }

        final boolean derivesOnUpload = !shape.onUploadDerivations().isEmpty();

        // A derivation may leave its files on disk: they are released however the upload ends, and also when a
        // later derivation of the same upload fails after an earlier one produced its files.
        if (derivesOnUpload) {

            method
                .addStatement("final $T batch = new $T()", SpringFileClassNames.DERIVED_FILE_BATCH,
                    SpringFileClassNames.DERIVED_FILE_BATCH)
                .beginControlFlow(TRY);
        }

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            method.addStatement("final $T<$T> $N = batch.take($N.derive($N))", List.class,
                SpringFileClassNames.DERIVED_FILE, derived.filesVariable(), derived.derivationField(), UPLOAD_PARAM);
        }
        method.addCode(newWrites(WRITES_PARAM, shape.tenantScoped()));
        method.addStatement("final $T $N = $T.randomUUID()", UUID.class, SOURCE_PARAM, UUID.class);
        method.addCode(arrival.local());
        method.addStatement("final $T metadata", config.fileEntityType());
        method.beginControlFlow(TRY);
        addStoreAndRecord(method);

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            method
                .beginControlFlow("for (final $T derived: $N)", SpringFileClassNames.DERIVED_FILE,
                    derived.filesVariable())
                .addStatement("$N($N, $N, $N, derived)", derived.recordMethod(), WRITES_PARAM, ID_PARAM, SOURCE_PARAM)
                .endControlFlow();
        }

        method.addCode(arrival.becomeCurrent())
            .nextControlFlow("catch (final $T exception)", RuntimeException.class)
            .addCode(DerivedFileWrites.undoAll())
            .addStatement("throw exception")
            .endControlFlow()
            .addCode(settle(arrival))
            .addStatement(publishFormat(), EVENTS_FIELD, SpringFileClassNames.ATTACHMENT_STORED, config.ownerName(),
                config.pathSegment(), ID_PARAM, SOURCE_PARAM, SpringFileClassNames.STORED_FILE, UPLOAD_PARAM,
                UPLOAD_PARAM, UPLOAD_PARAM)
            .addCode(enqueueBackgroundDerivations())
            .addCode(arrival.result());

        if (derivesOnUpload) {

            method.nextControlFlow("finally").addStatement("batch.releaseQuietly()").endControlFlow();
        }

        return method.build();
    }

    // A deduplicating attachment stores by content: the object may be one an earlier file already holds, and the
    // row carries the checksum that names it. The reference the file takes is given back by the undo steps.
    private void addStoreAndRecord(final MethodSpec.Builder method) {

        if (shape.deduplicated()) {

            method.addStatement("final $T stored = $N.storeDeduplicated($N, $N, $N, $N)",
                SpringFileClassNames.STORED_CONTENT, WRITES_PARAM, PORT_FIELD, BUCKET_FIELD, UPLOAD_PARAM, BLOBS_FIELD)
                .addStatement(
                    "metadata = $N.record(() -> $N.save(new $T($N, $N, stored.key(), $N.filename(), "
                        + "$N.contentType(), $N.size(), stored.checksum())), $N::delete)",
                    WRITES_PARAM, REPO_FIELD, config.fileEntityType(), ID_PARAM, SOURCE_PARAM, UPLOAD_PARAM,
                    UPLOAD_PARAM, UPLOAD_PARAM, REPO_FIELD);
            return;
        }
        method
            .addStatement("final $T key = $N.store($N, $N, $N)", String.class, WRITES_PARAM, PORT_FIELD, BUCKET_FIELD,
                UPLOAD_PARAM)
            .addStatement(
                "metadata = $N.record(() -> $N.save(new $T($N, $N, key, $N.filename(), $N.contentType(), $N.size())), "
                    + "$N::delete)",
                WRITES_PARAM, REPO_FIELD, config.fileEntityType(), ID_PARAM, SOURCE_PARAM, UPLOAD_PARAM, UPLOAD_PARAM,
                UPLOAD_PARAM, REPO_FIELD);
    }

    // Enqueued only once the upload is current: a job claimed any earlier would find another upload current and
    // complete without deriving anything. The owner is the key, so the kind's REPLACE policy lets a newer upload
    // cancel the derivation of an older one still waiting.
    private CodeBlock enqueueBackgroundDerivations() {

        final CodeBlock.Builder code = CodeBlock.builder();

        for (final DerivedAttachment derived: shape.backgroundDerivations()) {

            code.addStatement("$N.enqueue($T.of($T.$N, $N.toString(), $N.toString()))", JOB_QUEUE_FIELD,
                SpringFileClassNames.JOB_REQUEST, derived.jobHandlerType(), DerivationJobGenerator.KIND_CONSTANT,
                ID_PARAM, SOURCE_PARAM);
        }
        return code.build();
    }

    // How a plain attach arrives depends on the attachment; the conditional one always claims.
    private Arrival plainArrival() {

        if (shape.keepsCurrent()) {

            return Arrival.PROMOTE;
        }
        return Arrival.APPEND;
    }

    private MethodSpec.Builder signature(final Arrival arrival) {

        if (arrival == Arrival.CLAIM) {

            return MethodSpec.methodBuilder("attachIfEmpty")
                .returns(ParameterizedTypeName.get(ClassName.get(Optional.class), config.fileEntityType()));
        }
        return MethodSpec.methodBuilder("attach").returns(config.fileEntityType());
    }

    // A conditional upload that lost the slot takes back what it wrote; nothing failed, so nothing is thrown.
    private CodeBlock settle(final Arrival arrival) {

        if (arrival == Arrival.CLAIM) {

            return CodeBlock.builder()
                .beginControlFlow("if (!$N)", CLAIMED_LOCAL)
                .addStatement("$N.undoSteps().forEach($T::run)", WRITES_PARAM, Runnable.class)
                .addStatement("return $T.empty()", Optional.class)
                .endControlFlow()
                .build();
        }
        return replacementBlock();
    }

    // The upload this one replaced is removed only once this one, and every file derived from it, is
    // recorded and current, so a reader sees the old files or the new ones and never neither. Its objects go
    // last: a failure between the two leaves objects no row points at, never a row whose download fails.
    private CodeBlock replacementBlock() {

        if (!shape.keepsCurrent()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .addStatement("$N.ifPresent(replaced -> $N($N, replaced).forEach($N::delete))", PREVIOUS_LOCAL,
                REMOVE_UPLOAD, ID_PARAM, PORT_FIELD)
            .build();
    }

    private String publishFormat() {

        if (shape.deduplicated()) {

            return AttachmentStoredEvent.PUBLISH_CHECKSUMMED_FORMAT;
        }
        return AttachmentStoredEvent.PUBLISH_FORMAT;
    }

    private CodeBlock ownRemovalLoop() {

        final CodeBlock upload = CodeBlock.of("$N", SOURCE_PARAM);

        if (shape.deduplicated()) {

            return DerivedFileWrites.releasingRemovalLoop(config.fileEntityType(), REPO_FIELD, BUCKET_FIELD, upload);
        }
        return DerivedFileWrites.removalLoop(config.fileEntityType(), REPO_FIELD, BUCKET_FIELD, upload);
    }

    // An attachment holding one file removes the upload's own row; the files derived from it go in every case.
    private MethodSpec removeUploadMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(REMOVE_UPLOAD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.FILE_REF))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(UUID.class, SOURCE_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(DerivedFileWrites.ABANDONED_LIST, List.class, SpringFileClassNames.FILE_REF, ArrayList.class);

        if (shape.single()) {

            method.addCode(ownRemovalLoop());
        }

        for (final DerivedAttachment derived: shape.derivations()) {

            method.addCode(DerivedFileWrites.removalLoop(derived.fileEntityType(), derived.repositoryField(),
                derived.bucketConstant(), CodeBlock.of("$N", SOURCE_PARAM)));
        }
        return method.addStatement(RETURN_ABANDONED).build();
    }

    /** How an attached upload becomes part of the attachment. */
    private enum Arrival {

        /** Added beside the files already there. */
        APPEND,

        /** Made the current one, replacing the upload that was. */
        PROMOTE,

        /** Made the current one only when there is none, and taken back otherwise. */
        CLAIM;

        private static CodeBlock currentCall(final String local, final String query) {

            return CodeBlock.builder()
                .addStatement("$N = $N.$N($N, $N)", local, REPO_FIELD, query, ID_PARAM, SOURCE_PARAM)
                .build();
        }

        /**
         * Declares what the write learns on becoming current, assigned inside the write's {@code try}.
         *
         * @return the declaration; empty when an upload is only added.
         */
        CodeBlock local() {

            return switch (this) {

                case CLAIM -> CodeBlock.builder().addStatement("final boolean $N", CLAIMED_LOCAL).build();
                case PROMOTE -> CodeBlock.builder()
                    .addStatement("final $T<$T> $N", Optional.class, UUID.class, PREVIOUS_LOCAL)
                    .build();
                case APPEND -> CodeBlock.of("");
            };
        }

        /**
         * Makes the recorded upload current, as the last step inside the write's {@code try}.
         *
         * @return the statement; empty when an upload is only added.
         */
        CodeBlock becomeCurrent() {

            return switch (this) {

                case CLAIM -> currentCall(CLAIMED_LOCAL, CurrentUploadQueries.CLAIM_IF_EMPTY);
                case PROMOTE -> currentCall(PREVIOUS_LOCAL, CurrentUploadQueries.PROMOTE);
                case APPEND -> CodeBlock.of("");
            };
        }

        /**
         * Returns the recorded row: wrapped, for a claim that may have lost.
         *
         * @return the return statement.
         */
        CodeBlock result() {

            if (this == CLAIM) {

                return CodeBlock.builder().addStatement("return $T.of(metadata)", Optional.class).build();
            }
            return CodeBlock.builder().addStatement("return metadata").build();
        }
    }
}
