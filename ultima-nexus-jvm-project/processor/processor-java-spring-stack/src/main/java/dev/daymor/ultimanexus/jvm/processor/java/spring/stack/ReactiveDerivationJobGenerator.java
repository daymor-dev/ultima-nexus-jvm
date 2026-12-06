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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DerivationJobGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;

/**
 * Generates the reactive {@code {Entity}{Derived}Derivation} job handler computing an attachment derived in
 * the background.
 *
 * <p>
 * The {@code ReactiveJobHandler} peer of the blocking handler {@link DerivationJobGenerator} generates, with
 * the same steps in the same order: it completes empty when the upload it was scheduled for is no longer the
 * owner's current one; removes what an earlier attempt recorded for that upload; reads the stored source
 * through the reactive storage port, collecting its bytes into the {@code UploadedFile} the derivation
 * expects; derives the files on Reactor's bounded pool, since a derivation is blocking CPU work that would
 * stall an event loop; inserts each file against the owner and the upload through the same per-file step
 * the attachment service uses; and takes back what it wrote when a write fails, or when the upload stopped
 * being current while it derived. A derivation refusing the source fails the job without a retry.
 * </p>
 *
 * <p>
 * The source's bytes are held whole, like an upload a derivation reads inside the request: the source
 * declares its maximum size, which is what bounds them.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile handler = new ReactiveDerivationJobGenerator(config, shape, derived).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveDerivationJobGenerator {

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The storage port field name. */
    private static final String PORT_FIELD = ReactiveFileAttachmentsGenerator.PORT_FIELD;

    /** The entity template field name. */
    private static final String TEMPLATE_FIELD = ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD;

    /** The source bucket constant name. */
    private static final String BUCKET_FIELD = ReactiveFileAttachmentsGenerator.BUCKET_FIELD;

    /** The owner id variable name. */
    private static final String ID_PARAM = ReactiveFileAttachmentsGenerator.ID_PARAM;

    /** The upload identifier variable name. */
    private static final String SOURCE_PARAM = ReactiveFileAttachmentsGenerator.SOURCE_PARAM;

    /** The write-log variable name. */
    private static final String LOG_PARAM = ReactiveFileAttachmentsGenerator.LOG_PARAM;

    /** The claimed job parameter name, which the shared key-reading statements read. */
    private static final String JOB_PARAM = "job";

    /** The helper telling whether the upload is still the owner's current one. */
    private static final String IS_CURRENT = "isCurrent";

    /** The helper deriving the files from the stored source. */
    private static final String DERIVE = "derive";

    /** The helper recording the derived files. */
    private static final String RECORD = "record";

    /** The helper telling a derivation's refusal from any other failure. */
    private static final String IS_REFUSAL = "isRefusal";

    /** The source-row parameter name. */
    private static final String SOURCE_ROW = "source";

    /** Opens the reason a refused derivation fails its job with, before the refused file's name. */
    private static final String REFUSED_MESSAGE = "The derivation refused the stored file ";

    /** Joins the refused file's name and the reason the derivation gave. */
    private static final String REASON_SEPARATOR = ": ";

    /** Moves a reactive chain onto the bounded pool, where blocking work may run. */
    private static final String BOUNDED = "        .publishOn($T.boundedElastic())\n";

    /** The application event publisher field. */
    private static final String EVENTS_FIELD = "events";

    /** Names the owner and the upload, in the order every helper takes them. */
    private static final String OWNER_AND_UPLOAD = "$N, $N";

    /** The source attachment's storage and naming configuration. */
    private final FileControllerGeneratorConfig config;

    /** The source attachment's shape. */
    private final AttachmentShape shape;

    /** The attachment derived in the background. */
    private final DerivedAttachment derived;

    /**
     * Creates the generator.
     *
     * @param config  the source attachment's storage and naming configuration.
     * @param shape   the source attachment's shape, naming its current-upload table.
     * @param derived the attachment derived from it in the background.
     */
    ReactiveDerivationJobGenerator(
        final FileControllerGeneratorConfig config, final AttachmentShape shape, final DerivedAttachment derived) {

        this.config = config;
        this.shape = shape;
        this.derived = derived;
    }

    /**
     * The steps a reactive write chain appends to enqueue each background derivation of the upload it wrote.
     *
     * <p>
     * Appended after the stored file is announced, so a derivation is scheduled only for an upload that is
     * recorded and current — and, for a conditional upload, only for one that won the empty slot, since a lost
     * claim completes the chain empty before these steps.
     * </p>
     *
     * @param  shape the uploaded attachment's shape.
     * @return       the chained steps; empty when nothing is derived in the background.
     */
    static CodeBlock enqueueSteps(final AttachmentShape shape) {

        final CodeBlock.Builder steps = CodeBlock.builder();

        for (final DerivedAttachment background: shape.backgroundDerivations()) {

            steps.add(
                "\n    .flatMap(row -> $T.$N($N.enqueue($T.of($T.$N, $N.toString(), $N.toString())))\n"
                    + "        .thenReturn(row))",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_MONO,
                ReactiveFileAttachmentsGenerator.JOB_QUEUE_FIELD, SpringFileClassNames.JOB_REQUEST,
                background.jobHandlerType(), DerivationJobGenerator.KIND_CONSTANT, ID_PARAM, SOURCE_PARAM);
        }
        return steps.build();
    }

    /**
     * Generates the job handler.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(derived.jobHandlerType().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(SpringFileClassNames.REACTIVE_JOB_HANDLER)
            .addAnnotation(ReactiveFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(DerivationJobGenerator.kindField(config.ownerName(), derived.name()))
            .addField(AttachmentFields.constant(BUCKET_FIELD, config.bucket()))
            .addField(AttachmentFields.constant(derived.bucketConstant(), derived.bucket()));
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.REACTIVE_FILE_STORAGE_PORT, PORT_FIELD);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE_FIELD);
        AttachmentFields.inject(builder, constructor, derived.derivationType(), derived.derivationField());
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.APPLICATION_EVENT_PUBLISHER, EVENTS_FIELD);
        // The job runs under the tenant it was enqueued under, in its Reactor context: the files it derives are
        // that tenant's objects.
        ReactiveTenantKeys.inject(builder, constructor, shape.tenantScoped());
        DerivationJobGenerator.injectTuning(builder, constructor);

        builder.addMethod(constructor.build())
            .addMethod(DerivationJobGenerator.definitionMethod(SpringFileClassNames.JOB_DEFINITION,
                SpringFileClassNames.JOB_KEY_POLICY))
            .addMethod(handleMethod())
            .addMethod(lifecycleCallback("onRetry", "retrying", true))
            .addMethod(lifecycleCallback("onGiveUp", "failed", false))
            .addMethod(announceMethod())
            .addMethod(currentCheckMethod())
            .addMethod(deriveMethod())
            .addMethod(recordMethod())
            .addMethod(
                ReactiveFileAttachmentsGenerator.recordOneMethod(config.ownerIdType(), derived, shape.tenantScoped()))
            .addMethod(ReactiveCurrentUploadMethods.removeRowsMethod())
            .addMethod(ReactiveFileAttachmentsGenerator.deleteObjectsMethod())
            .addMethod(ReactiveFileAttachmentsGenerator.undoMethod(false))
            .addMethod(ReactiveFileAttachmentsGenerator.contentOfMethod())
            .addMethod(refusalCheckMethod());

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    // Removing what an earlier attempt recorded comes before deriving, so a retried job never leaves two sets of
    // derived files for one upload; the derivation is deferred so it starts only once that removal is done.
    private MethodSpec handleMethod() {

        return MethodSpec.methodBuilder("handle")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactiveFileClassNames.FLOW_PUBLISHER, ClassName.get(Void.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(SpringFileClassNames.JOB, JOB_PARAM))
            .addCode(DerivationJobGenerator.readKeyAndPayload(config.ownerIdType()))
            .addStatement(
                "return $T.$N($N("
                    + OWNER_AND_UPLOAD
                    + ")\n"
                    + "    .filter($T::booleanValue)\n"
                    + "    .flatMap(current -> $N.selectOne($T.query($L), $T.class))\n"
                    + "    .doOnNext($N -> announce($T.started($S, $S, $N, $N, $N.attempts())))\n"
                    + "    .flatMap($N -> $N($T.class, $N, $L, $T::getStorageKey)\n"
                    + "        .collectList()\n"
                    + "        .flatMap(this::$N)\n"
                    + "        .then($T.usingWhen($T.defer(() -> $N($N)),\n"
                    + "            files -> $N("
                    + OWNER_AND_UPLOAD
                    + ", files),\n"
                    + "            files -> $T.fromRunnable(() -> $T.releaseQuietly(files))\n"
                    + "                .subscribeOn($T.boundedElastic()))))\n"
                    + "    .then())",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLOW, IS_CURRENT, ID_PARAM, SOURCE_PARAM,
                Boolean.class, TEMPLATE_FIELD, ReactiveFileClassNames.QUERY, uploadCriteria(), config.fileEntityType(),
                SOURCE_ROW, SpringFileClassNames.DERIVATION_LIFECYCLE, config.ownerName(), derived.name(), ID_PARAM,
                SOURCE_PARAM, JOB_PARAM, SOURCE_ROW, ReactiveCurrentUploadMethods.REMOVE_ROWS, derived.fileEntityType(),
                derived.bucketConstant(), uploadCriteria(), derived.fileEntityType(),
                ReactiveFileAttachmentsGenerator.DELETE_OBJECTS, ReactorClassNames.MONO, ReactorClassNames.MONO, DERIVE,
                SOURCE_ROW, RECORD, ID_PARAM, SOURCE_PARAM, ReactorClassNames.MONO, SpringFileClassNames.DERIVED_FILES,
                ReactiveFileClassNames.SCHEDULERS)
            .build();
    }

    // The queue calls these once the transition is recorded, so what is announced has happened. The callback is a
    // publisher the queue subscribes to; a failure in it is logged by the queue and never undoes the transition.
    private MethodSpec lifecycleCallback(final String name, final String factory, final boolean withRetryAt) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactiveFileClassNames.FLOW_PUBLISHER, ClassName.get(Void.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(SpringFileClassNames.JOB, JOB_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(String.class), "reason"));

        if (withRetryAt) {

            method.addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(Instant.class), "retryAt"));
        }

        return method.addCode(DerivationJobGenerator.readKeyAndPayload(config.ownerIdType()))
            .addStatement(
                "return $T.$N($T.<$T>fromRunnable(() -> announce($T.$N($S, $S, $N, $N, $N.attempts(), reason))))",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLOW, ReactorClassNames.MONO, Void.class,
                SpringFileClassNames.DERIVATION_LIFECYCLE, factory, config.ownerName(), derived.name(), ID_PARAM,
                SOURCE_PARAM, JOB_PARAM)
            .build();
    }

    // A listener that fails must never fail the derivation or the queue's own bookkeeping.
    private static MethodSpec announceMethod() {

        return MethodSpec.methodBuilder("announce")
            .addModifiers(Modifier.PRIVATE)
            .addParameter(ReactiveAttachmentTypes.parameter(SpringFileClassNames.DERIVATION_LIFECYCLE, "event"))
            .addStatement("$T.publishQuietly($N::publishEvent, event)", SpringFileClassNames.DERIVATION_LIFECYCLE,
                EVENTS_FIELD)
            .build();
    }

    // One statement, and no lock: the job only asks whether its upload is still current, and holding the owner's
    // row while it derives would serialise every upload of the owner behind the job.
    private MethodSpec currentCheckMethod() {

        return MethodSpec.methodBuilder(IS_CURRENT)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Boolean.class)))
            .addParameters(ownerAndUpload())
            .addStatement(
                "return $N.getDatabaseClient().sql($S)\n    .bind($S, $N)\n"
                    + "    .map(row -> row.get($S, $T.class))\n    .one()\n    .map($N::equals)\n"
                    + "    .defaultIfEmpty(false)",
                TEMPLATE_FIELD, CurrentUploadQueries.of(config, shape).currentSourceSql(),
                ReactiveFileAttachmentsGenerator.OWNER_BINDING, ID_PARAM,
                ReactiveFileAttachmentsGenerator.SOURCE_ID_COLUMN, UUID.class, SOURCE_PARAM)
            .build();
    }

    // The stored source streams to a private file on the bounded pool, one buffer at a time, and the derivation
    // reads that file: no copy of the source is ever held whole. The file goes when the derivation ends, however
    // it ends, cancellation included. A refusal is final: the stored bytes are the same on every attempt, so a
    // retry could only fail the same way.
    private MethodSpec deriveMethod() {

        return MethodSpec.methodBuilder(DERIVE)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(derivedFiles()))
            .addParameter(ReactiveAttachmentTypes.parameter(config.fileEntityType(), SOURCE_ROW))
            .addStatement(
                "return $T.usingWhen(\n"
                    + "    $T.fromCallable(() -> $T.begin($N.getFilename(), $N.getContentType(), $N.getSize()))\n"
                    + "        .subscribeOn($T.boundedElastic()),\n"
                    + "    staged -> $T.$N($N.retrieve(new $T($N, $N.getStorageKey())))\n"
                    + "        .flatMapMany(content -> $T.$N(content.content()))\n"
                    + BOUNDED
                    + "        .doOnNext(staged::write)\n"
                    + "        .then($T.fromCallable(staged::finish))\n"
                    + BOUNDED
                    + "        .map(upload -> $T.distinctOrRelease($N.derive(upload))),\n"
                    + "    staged -> $T.fromRunnable(staged::close).subscribeOn($T.boundedElastic()))\n"
                    + "    .onErrorMap($T::$N, refused -> new $T(\n"
                    + "        $S + $N.getFilename() + $S + $T.describe(refused), refused))",
                ReactorClassNames.MONO, ReactorClassNames.MONO, SpringFileClassNames.STAGED_UPLOAD, SOURCE_ROW,
                SOURCE_ROW, SOURCE_ROW, ReactiveFileClassNames.SCHEDULERS, ReactorClassNames.REACTOR_FLOW,
                ReactorClassNames.TO_MONO, PORT_FIELD, ReactiveFileClassNames.FILE_REF, BUCKET_FIELD, SOURCE_ROW,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, ReactiveFileClassNames.SCHEDULERS,
                ReactorClassNames.MONO, ReactiveFileClassNames.SCHEDULERS, SpringFileClassNames.DERIVED_FILES,
                derived.derivationField(), ReactorClassNames.MONO, ReactiveFileClassNames.SCHEDULERS,
                derived.jobHandlerType(), IS_REFUSAL, SpringFileClassNames.NON_RETRYABLE_JOB, REFUSED_MESSAGE,
                SOURCE_ROW, REASON_SEPARATOR, SpringFileClassNames.JOB_FAILURES)
            .build();
    }

    // A newer upload may have become current while this one was derived, and its replacement removed this
    // upload's rows before these existed: they would be files no reader ever sees, so they are taken back. Only
    // files that stay are announced, with what the derivation reported about them.
    private MethodSpec recordMethod() {

        return MethodSpec.methodBuilder(RECORD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Void.class)))
            .addParameters(ownerAndUpload())
            .addParameter(ReactiveAttachmentTypes.parameter(derivedFiles(), "files"))
            .addStatement("final $T $N = new $T()", ReactiveFileClassNames.ATTACHMENT_WRITE_LOG, LOG_PARAM,
                ReactiveFileClassNames.ATTACHMENT_WRITE_LOG)
            .addStatement(
                "return $T.fromIterable(files)\n"
                    + "    .concatMap(file -> $N("
                    + OWNER_AND_UPLOAD
                    + ", $N, file)\n"
                    + "        .map(row -> new $T(row.getId(), file.name(), file.contentType(), "
                    + "file.size(), file.metadata())))\n"
                    + "    .collectList()\n"
                    + "    .onErrorResume(failure -> $N($N, failure))\n"
                    + "    .flatMap(announced -> $N("
                    + OWNER_AND_UPLOAD
                    + ")\n"
                    + "        .flatMap(current -> {\n"
                    + "            if (current) {\n"
                    + "                $N.publishEvent(new $T($S, $S, $N, $N, announced));\n"
                    + "                return $T.<$T>empty();\n"
                    + "            }\n"
                    + "            return $L\n                .then();\n"
                    + "        }))\n"
                    + "    .then()",
                ReactorClassNames.FLUX, derived.recordMethod(), ID_PARAM, SOURCE_PARAM, LOG_PARAM,
                SpringFileClassNames.DERIVED_FILES_STORED.nestedClass("Stored"), ReactiveFileAttachmentsGenerator.UNDO,
                LOG_PARAM, IS_CURRENT, ID_PARAM, SOURCE_PARAM, EVENTS_FIELD, SpringFileClassNames.DERIVED_FILES_STORED,
                config.ownerName(), derived.name(), ID_PARAM, SOURCE_PARAM, ReactorClassNames.MONO, Void.class,
                ReactiveCurrentUploadMethods.discardWritten(false))
            .build();
    }

    private static MethodSpec refusalCheckMethod() {

        return MethodSpec.methodBuilder(IS_REFUSAL)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(TypeName.BOOLEAN)
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(Throwable.class), "failure"))
            .addStatement("return failure instanceof $T || failure instanceof $T",
                SpringFileClassNames.UNSUPPORTED_FILE_TYPE, IllegalArgumentException.class)
            .build();
    }

    private static CodeBlock uploadCriteria() {

        return CodeBlock.of(ReactiveFileAttachmentsGenerator.UPLOAD_CRITERIA, ReactiveFileClassNames.CRITERIA,
            ReactiveFileAttachmentsGenerator.OWNER_ID_COLUMN, ID_PARAM,
            ReactiveFileAttachmentsGenerator.SOURCE_ID_COLUMN, CodeBlock.of("$N", SOURCE_PARAM));
    }

    private static TypeName derivedFiles() {

        return ParameterizedTypeName.get(ClassName.get(List.class), ReactiveFileClassNames.DERIVED_FILE);
    }

    private List<ParameterSpec> ownerAndUpload() {

        return List.of(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM),
            ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), SOURCE_PARAM));
    }
}
