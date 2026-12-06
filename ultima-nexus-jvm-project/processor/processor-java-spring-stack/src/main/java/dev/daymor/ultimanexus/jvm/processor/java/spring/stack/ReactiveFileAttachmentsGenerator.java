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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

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

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.UploadLimitsField;

/**
 * Generates the non-blocking {@code {Entity}FileAttachments} service holding an uploaded attachment's
 * write pipeline on the reactive stack.
 *
 * <p>
 * The reactive peer of the blocking attachment service, with the same order: inspectors and
 * derivations read the file before anything is written — on Reactor's bounded worker pool, since both
 * are blocking CPU work that would stall an event loop — then the file is stored and its row inserted,
 * each derived file is stored and inserted against the same owner, and, for an attachment holding one
 * file or one others derive from, the rows the upload replaced are removed, then their objects. A
 * failure part-way removes every row and object the operation wrote, attaching any failure of that
 * cleanup to the original one as suppressed.
 * </p>
 *
 * <p>
 * An attachment nothing reads before storing keeps the streaming upload: its bytes flow from the request
 * to the store without being held, and its length is read once the store completes.
 * </p>
 *
 * <p>
 * An attachment derived in the background is left out of the pipeline: once the upload is recorded, current
 * and announced, the service enqueues its derivation on the reactive job queue, and the generated
 * {@code ReactiveJobHandler} derives it — a conditional upload only when it won the empty slot.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile service = new ReactiveFileAttachmentsGenerator(config, shape).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentShape
 * @since  0.9.0
 */
final class ReactiveFileAttachmentsGenerator {

    /** The storage port field name. */
    static final String PORT_FIELD = "fileStoragePort";

    /** The entity template field name. */
    static final String TEMPLATE_FIELD = "template";

    /** The bucket constant name. */
    static final String BUCKET_FIELD = "BUCKET";

    /** The owner id parameter name. */
    static final String ID_PARAM = "id";

    /** The write-log parameter name. */
    static final String LOG_PARAM = "log";

    /** The owner-id column the metadata tables share. */
    static final String OWNER_ID_COLUMN = "owner_id";

    /** The upload identifier every row an upload records carries, bound under the same name. */
    static final String SOURCE_PARAM = "sourceId";

    /** The source-id column the metadata tables share. */
    static final String SOURCE_ID_COLUMN = "source_id";

    /** The transaction the current upload moves in. */
    static final String TRANSACTIONS_FIELD = "transactions";

    /** The owner binding of the current-upload statements. */
    static final String OWNER_BINDING = "ownerId";

    /** A criteria on the owner and upload columns. */
    static final String UPLOAD_CRITERIA = "$T.where($S).is($N).and($S).is($L)";

    /** The helper deleting objects whose rows were removed. */
    static final String DELETE_OBJECTS = "deleteObjects";

    /** The helper undoing a failed operation's writes. */
    static final String UNDO = "undo";

    /** The field holding the reactive job queue background derivations are scheduled on. */
    static final String JOB_QUEUE_FIELD = "jobQueue";

    /** The field publishing the stored-file and removed-file announcements. */
    static final String EVENTS_FIELD = "events";

    /** How many bytes of a file are read, and offered to the store, at a time. */
    private static final int CHUNK_BYTES = 64 * 1024;

    /** Opens the {@code try} of a generated read loop. */
    private static final String TRY_OPEN = "    try {\n";

    /** Opens the {@code catch} of a generated read loop. */
    private static final String CATCH_OPEN = "    } catch ($T failure) {\n";

    /** Closes a generated block. */
    private static final String BLOCK_CLOSE = "    }\n";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The upload parameter name. */
    private static final String UPLOAD_PARAM = "upload";

    /** The derived-files parameter name. */
    private static final String DERIVED_PARAM = "derived";

    /** The filename parameter name. */
    private static final String FILENAME_PARAM = "filename";

    /** The content-type parameter name. */
    private static final String CONTENT_TYPE_PARAM = "contentType";

    /** The content parameter name. */
    private static final String CONTENT_PARAM = "content";

    /** The stored-length parameter name. */
    private static final String STORED_LENGTH_PARAM = "storedLength";

    /** The file parameter name of the per-file helpers. */
    private static final String FILE_PARAM = "file";

    /** The local holding the upload an attach replaced. */
    private static final String REPLACED_LOCAL = "replaced";

    /** The helper turning a file into a byte publisher. */
    private static final String CONTENT_OF = "contentOf";

    /** The pipeline's writing half. */
    private static final String WRITE = "write";

    /** The private write making an upload current only when the owner holds none. */
    private static final String WRITE_IF_EMPTY = "writeIfEmpty";

    /** The public conditional attach. */
    private static final String ATTACH_IF_EMPTY = "attachIfEmpty";

    /** The generated attachment method's name. */
    private static final String ATTACH = "attach";

    /** The generated check of an upload against the declared limits. */
    private static final String WITHIN_LIMITS = "withinLimits";

    /** Draws a new file identifier. */
    private static final String NEW_FILE_ID = "final $T fileId = $T.randomUUID()";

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
    ReactiveFileAttachmentsGenerator(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Generates the attachment service.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(shape.attachmentsType().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ReactiveFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(AttachmentFields.constant(BUCKET_FIELD, config.bucket()))
            .addField(UploadLimitsField.of(ReactiveFileClassNames.FILE_UPLOAD_LIMITS, config.contentTypes(),
                config.maximumBytes()));
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.REACTIVE_FILE_STORAGE_PORT, PORT_FIELD);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE_FIELD);
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.APPLICATION_EVENT_PUBLISHER, EVENTS_FIELD);
        ReactiveTenantKeys.inject(builder, constructor, shape.tenantScoped());
        ReactiveDedupe.inject(builder, constructor, shape);

        if (shape.keepsCurrent()) {

            builder.addField(
                FieldSpec
                    .builder(ReactiveFileClassNames.TRANSACTIONAL_OPERATOR, TRANSACTIONS_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
            constructor
                .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.REACTIVE_TRANSACTION_MANAGER,
                    "transactionManager"))
                .addStatement("this.$N = $T.create(transactionManager)", TRANSACTIONS_FIELD,
                    ReactiveFileClassNames.TRANSACTIONAL_OPERATOR);
        }

        for (final ClassName inspector: shape.inspectors()) {

            AttachmentFields.inject(builder, constructor, inspector, AttachmentFields.fieldNameOf(inspector));
        }

        for (final DerivedAttachment derived: shape.derivations()) {

            builder.addField(AttachmentFields.constant(derived.bucketConstant(), derived.bucket()));
        }

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            AttachmentFields.inject(builder, constructor, derived.derivationType(), derived.derivationField());
            builder.addMethod(recordOneMethod(config.ownerIdType(), derived, shape.tenantScoped()));
        }

        if (!shape.backgroundDerivations().isEmpty()) {

            AttachmentFields.inject(builder, constructor, SpringFileClassNames.REACTIVE_JOB_QUEUE_PORT,
                JOB_QUEUE_FIELD);
        }
        builder.addMethod(constructor.build())
            .addMethods(attachMethods())
            .addMethod(writeMethod(false))
            .addMethods(new ReactiveDetachMethods(config, shape).methods())
            .addMethod(undoMethod(shape.deduplicated()))
            .addMethods(ReactiveDedupe.helpers(config, shape))
            .addMethod(deleteObjectsMethod())
            .addMethod(contentOfMethod())
            .addMethod(withinLimitsMethod());

        if (shape.examined()) {

            builder.addMethod(examineMethod());
        }

        if (shape.keepsCurrent()) {

            builder.addMethods(new ReactiveCurrentUploadMethods(config, shape).methods())
                .addMethod(attachIfEmptyMethod())
                .addMethod(writeMethod(true));
        }

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private List<MethodSpec> attachMethods() {

        final MethodSpec attach = delegateUpload(attachBuilder().addParameter(
            ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.UPLOADED_FILE, UPLOAD_PARAM)), WRITE);

        if (shape.examined()) {

            return List.of(attach);
        }

        // Nothing reads an unexamined upload before it is stored, so its bytes stream from the request
        // to the store and its length is read once the store has counted them.
        // The streamed overload checks the type up front; its size is counted by the endpoint while the bytes
        // stream, which is where a length that is not known in advance can be enforced.
        final MethodSpec streamed = attachBuilder().addParameters(streamedParameters())
            .addStatement(
                "return $T.fromRunnable(() -> $N.rejectUnsupportedType(contentType))"
                    + ".then($T.defer(() -> $N($N, filename, contentType, content, storedLength, $T.of())))",
                ReactorClassNames.MONO, UploadLimitsField.NAME, ReactorClassNames.MONO, WRITE, ID_PARAM, List.class)
            .build();

        return List.of(attach, streamed);
    }

    // The declaration binds every caller, not only the upload endpoint: server code attaching a file it
    // received elsewhere is held to the same types and size, and a refusal is an error signal, not a throw.
    private static MethodSpec withinLimitsMethod() {

        return MethodSpec.methodBuilder(WITHIN_LIMITS)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Void.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.UPLOADED_FILE, UPLOAD_PARAM))
            .addStatement(
                "return $T.fromRunnable(() -> {\n$N.rejectUnsupportedType($N.contentType());\n"
                    + "$N.rejectOversized($N.size());\n})",
                ReactorClassNames.MONO, UploadLimitsField.NAME, UPLOAD_PARAM, UploadLimitsField.NAME, UPLOAD_PARAM)
            .build();
    }

    private MethodSpec.Builder attachBuilder() {

        return MethodSpec.methodBuilder(ATTACH)
            .addModifiers(Modifier.PUBLIC)
            .returns(ReactiveAttachmentTypes.monoOf(config.fileEntityType()))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM));
    }

    private MethodSpec examineMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("examine")
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.derivedListType())
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.UPLOADED_FILE, UPLOAD_PARAM));

        for (final ClassName inspector: shape.inspectors()) {

            method.addStatement("$N.inspect($N)", AttachmentFields.fieldNameOf(inspector), UPLOAD_PARAM);
        }
        final CodeBlock.Builder derivations = CodeBlock.builder();

        for (final DerivedAttachment derived: shape.onUploadDerivations()) {

            if (!derivations.isEmpty()) {

                derivations.add(", ");
            }
            derivations.add("batch.take($N.derive($N))", derived.derivationField(), UPLOAD_PARAM);
        }

        // A derivation may leave its files on disk: when a later derivation of the same upload fails, the files
        // an earlier one produced are released before the failure goes on.
        return method
            .addStatement("final $T batch = new $T()", SpringFileClassNames.DERIVED_FILE_BATCH,
                SpringFileClassNames.DERIVED_FILE_BATCH)
            .beginControlFlow("try")
            .addStatement("return $T.of($L)", List.class, derivations.build())
            .nextControlFlow("catch (final $T failure)", RuntimeException.class)
            .addStatement("batch.releaseQuietly()")
            .addStatement("throw failure")
            .endControlFlow()
            .build();
    }

    // The object is recorded before it is written and the row once inserted, so a failure anywhere after
    // takes back exactly what was written. The replaced rows go only once everything new is recorded.
    private MethodSpec writeMethod(final boolean ifEmpty) {

        final CodeBlock.Builder chain
            = CodeBlock.builder().add(ReactiveDedupe.storeAndRecord(shape, config.fileEntityType()));

        final List<DerivedAttachment> onUpload = shape.onUploadDerivations();

        for (int index = 0; index < onUpload.size(); index++) {

            final DerivedAttachment derived = onUpload.get(index);
            chain.add("    .flatMap(row -> $T.fromIterable($N.get($L))\n", ReactorClassNames.FLUX, DERIVED_PARAM, index)
                .add("        .concatMap(file -> $N($N, $N, $N, file))\n", derived.recordMethod(), ID_PARAM,
                    SOURCE_PARAM, LOG_PARAM)
                .add("        .then()\n        .thenReturn(row))\n");
        }

        if (ifEmpty) {

            chain.add(
                "    .flatMap(row -> $N($N, $N).filter($T::booleanValue).map(claimed -> row)\n"
                    + "        .switchIfEmpty($T.defer(() -> $N($N))))\n",
                ReactiveCurrentUploadMethods.CLAIM_IF_EMPTY, ID_PARAM, SOURCE_PARAM, Boolean.class,
                ReactorClassNames.MONO, ReactiveCurrentUploadMethods.TAKE_BACK, LOG_PARAM);
        } else if (shape.keepsCurrent()) {

            chain.add("    .flatMap(row -> $N($N, $N).doOnNext($N::set).thenReturn(row))\n",
                ReactiveCurrentUploadMethods.PROMOTE, ID_PARAM, SOURCE_PARAM, REPLACED_LOCAL);
        }
        chain.add("    .onErrorResume(failure -> $N($N, failure))", UNDO, LOG_PARAM);

        if (!ifEmpty && shape.keepsCurrent()) {

            chain.add(
                "\n    .flatMap(row -> $T.justOrEmpty($N.get()).flatMap(previous -> $N($N, previous)).thenReturn(row))",
                ReactorClassNames.MONO, REPLACED_LOCAL, ReactiveCurrentUploadMethods.REMOVE_UPLOAD, ID_PARAM);
        }
        chain.add(ReactiveDedupe.publishFormat(shape), EVENTS_FIELD, SpringFileClassNames.ATTACHMENT_STORED,
            config.ownerName(), config.pathSegment(), ID_PARAM, SOURCE_PARAM, ReactiveFileClassNames.STORED_FILE);
        chain.add(ReactiveDerivationJobGenerator.enqueueSteps(shape));

        // Derived files on disk go however the write ends: recorded, failed or cancelled.
        if (!onUpload.isEmpty()) {

            chain.add("\n    .doFinally(signal -> $N.forEach($T::releaseQuietly))", DERIVED_PARAM,
                SpringFileClassNames.DERIVED_FILES);
        }

        final MethodSpec.Builder method = MethodSpec.methodBuilder(writeName(ifEmpty))
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(config.fileEntityType()))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameters(streamedParameters())
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveAttachmentTypes.derivedListType(), DERIVED_PARAM))
            .addStatement("final $T $N = new $T()", ReactiveFileClassNames.ATTACHMENT_WRITE_LOG, LOG_PARAM,
                ReactiveFileClassNames.ATTACHMENT_WRITE_LOG)
            .addStatement("final $T $N = $T.randomUUID()", UUID.class, SOURCE_PARAM, UUID.class);

        if (!ifEmpty && shape.keepsCurrent()) {

            method.addStatement("final $T<$T> $N = new $T<>()", AtomicReference.class, UUID.class, REPLACED_LOCAL,
                AtomicReference.class);
        }
        return method.addStatement(NEW_FILE_ID, UUID.class, UUID.class)
            .addCode(ReactiveDedupe.hashing(shape))
            .addCode(ReactiveTenantKeys.keyedChain(shape.tenantScoped(), FILENAME_PARAM, BUCKET_FIELD, chain.build()))
            .build();
    }

    /**
     * The private method storing and inserting one derived file, logged so a failure takes it back.
     *
     * <p>
     * Shared with the generated background derivation, so a file derived by a job is stored and recorded
     * exactly as one derived inside the upload.
     * </p>
     *
     * @param  ownerIdType  the owning entity's id type.
     * @param  derived      the derived attachment the file belongs to.
     * @param  tenantScoped whether a tenant owns the attachment, so the object is stored under the tenant's prefix.
     * @return              the method, named {@link DerivedAttachment#recordMethod()}.
     */
    static MethodSpec recordOneMethod(
        final TypeName ownerIdType, final DerivedAttachment derived, final boolean tenantScoped) {

        final CodeBlock chain = CodeBlock.of(
            "$T.$N($N.store(new $T($N, key, file.contentType(), $N(file.asUpload()), file.size())))\n"
                + "    .then($T.defer(() -> $N.insert(new $T(fileId, $N, $N, key, file.name(), file.contentType(), "
                + "file.size()))))\n    .map(row -> $N.row(fileId, row))",
            ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, PORT_FIELD,
            ReactiveFileClassNames.REACTIVE_FILE_STORAGE_REQUEST, derived.bucketConstant(), CONTENT_OF,
            ReactorClassNames.MONO, TEMPLATE_FIELD, derived.fileEntityType(), ID_PARAM, SOURCE_PARAM, LOG_PARAM);
        return MethodSpec.methodBuilder(derived.recordMethod())
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(derived.fileEntityType()))
            .addParameter(ReactiveAttachmentTypes.parameter(ownerIdType, ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), SOURCE_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.ATTACHMENT_WRITE_LOG, LOG_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.DERIVED_FILE, FILE_PARAM))
            .addStatement(NEW_FILE_ID, UUID.class, UUID.class)
            .addCode(ReactiveTenantKeys.keyedChain(tenantScoped, "file.name()", derived.bucketConstant(), chain))
            .build();
    }

    // Rows go first, newest first, then objects. A cleanup failure is attached to the failure that
    // interrupted the operation rather than replacing it, so the caller still learns why it failed.
    static MethodSpec undoMethod(final boolean deduplicated) {

        final TypeVariableName row = TypeVariableName.get("T");

        return MethodSpec.methodBuilder(UNDO)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(row)
            .returns(ReactiveAttachmentTypes.monoOf(row))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.ATTACHMENT_WRITE_LOG, LOG_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(Throwable.class), "failure"))
            .addStatement(
                "return $L\n"
                    + "    .then()\n"
                    + "    .onErrorResume(cleanup -> {\n"
                    + "        failure.addSuppressed(cleanup);\n"
                    + "        return $T.empty();\n"
                    + "    })\n"
                    + "    .then($T.error(failure))",
                ReactiveCurrentUploadMethods.discardWritten(deduplicated), ReactorClassNames.MONO,
                ReactorClassNames.MONO)
            .build();
    }

    private static String writeName(final boolean ifEmpty) {

        if (ifEmpty) {

            return WRITE_IF_EMPTY;
        }
        return WRITE;
    }

    // The conditional attach writes exactly as the plain one and differs only in how it becomes current: it
    // claims the owner's empty slot rather than moving the slot to itself, and completes empty — taking back
    // what it wrote — when another upload already holds it. Deciding emptiness before writing would race.
    private MethodSpec attachIfEmptyMethod() {

        final MethodSpec.Builder attach = MethodSpec.methodBuilder(ATTACH_IF_EMPTY)
            .addModifiers(Modifier.PUBLIC)
            .returns(ReactiveAttachmentTypes.monoOf(config.fileEntityType()))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.UPLOADED_FILE, UPLOAD_PARAM));

        return delegateUpload(attach, WRITE_IF_EMPTY);
    }

    // An examined upload is read on the bounded pool before anything is written; any other streams straight
    // to the write.
    private MethodSpec delegateUpload(final MethodSpec.Builder method, final String write) {

        if (shape.examined()) {

            return method
                .addStatement(
                    "return $N($N).then($T.fromCallable(() -> examine($N))\n    .subscribeOn($T.boundedElastic())\n"
                        + "    .flatMap($N -> $N($N, $N.filename(), $N.contentType(), $N($N), $N::size, $N)))",
                    WITHIN_LIMITS, UPLOAD_PARAM, ReactorClassNames.MONO, UPLOAD_PARAM,
                    ReactiveFileClassNames.SCHEDULERS, DERIVED_PARAM, write, ID_PARAM, UPLOAD_PARAM, UPLOAD_PARAM,
                    CONTENT_OF, UPLOAD_PARAM, UPLOAD_PARAM, DERIVED_PARAM)
                .build();
        }

        return method.addStatement(
            "return $N($N).then($T.defer(() -> $N($N, $N.filename(), $N.contentType(), $N($N), $N::size, $T.of())))",
            WITHIN_LIMITS, UPLOAD_PARAM, ReactorClassNames.MONO, write, ID_PARAM, UPLOAD_PARAM, UPLOAD_PARAM,
            CONTENT_OF, UPLOAD_PARAM, UPLOAD_PARAM, List.class).build();
    }

    static MethodSpec deleteObjectsMethod() {

        return MethodSpec.methodBuilder(DELETE_OBJECTS)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Void.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(
                ParameterizedTypeName.get(ClassName.get(List.class), ReactiveFileClassNames.FILE_REF), "objects"))
            .addStatement("return $T.fromIterable(objects).concatMap(object -> $T.$N($N.delete(object))).then()",
                ReactorClassNames.FLUX, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, PORT_FIELD)
            .build();
    }

    // Read on the bounded pool: a server-side caller may hand in a file that opens a disk stream.
    static MethodSpec contentOfMethod() {

        return MethodSpec.methodBuilder(CONTENT_OF)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(ReactiveAttachmentTypes.publisherOfBytes())
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.UPLOADED_FILE, FILE_PARAM))
            .addStatement(
                "return $T.$N($T.<$T, $T>generate(file::openStream, (stream, sink) -> {\n"
                    + TRY_OPEN
                    + "        final byte[] chunk = stream.readNBytes($L);\n"
                    + "        if (chunk.length == 0) {\n"
                    + "            sink.complete();\n"
                    + "        } else {\n"
                    + "            sink.next($T.wrap(chunk));\n"
                    + "        }\n"
                    + CATCH_OPEN
                    + "        sink.error(failure);\n"
                    + BLOCK_CLOSE
                    + "    return stream;\n"
                    + "}, stream -> {\n"
                    + TRY_OPEN
                    + "        stream.close();\n"
                    + CATCH_OPEN
                    + "        throw new $T(failure);\n"
                    + BLOCK_CLOSE
                    + "}).subscribeOn($T.boundedElastic()))",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLOW, ReactorClassNames.FLUX, ByteBuffer.class,
                InputStream.class, CHUNK_BYTES, ByteBuffer.class, IOException.class, IOException.class,
                UncheckedIOException.class, ReactiveFileClassNames.SCHEDULERS)
            .build();
    }

    // The file a caller streams in: its name, declared type, bytes, and a length read once they are stored.
    private static List<ParameterSpec> streamedParameters() {

        return List.of(ReactiveAttachmentTypes.parameter(TypeName.get(String.class), FILENAME_PARAM),
            ReactiveAttachmentTypes.parameter(TypeName.get(String.class), CONTENT_TYPE_PARAM),
            ReactiveAttachmentTypes.parameter(ReactiveAttachmentTypes.publisherOfBytes(), CONTENT_PARAM),
            ReactiveAttachmentTypes.parameter(TypeName.get(LongSupplier.class), STORED_LENGTH_PARAM));
    }
}
