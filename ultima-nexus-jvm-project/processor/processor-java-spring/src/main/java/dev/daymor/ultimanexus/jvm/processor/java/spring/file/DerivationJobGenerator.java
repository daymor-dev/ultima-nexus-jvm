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

import java.time.Instant;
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
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;

/**
 * Generates the blocking {@code {Entity}{Derived}Derivation} job handler computing an attachment derived in
 * the background.
 *
 * <p>
 * The upload of the source enqueues one job per background derivation, keyed by the owner and carrying the
 * upload's identifier. The handler runs it on the job worker, never on a request thread:
 * </p>
 * <ol>
 * <li>it completes without doing anything when the upload it was scheduled for is no longer the owner's
 * current one — a newer upload replaced it, and its own job derives the newer file;</li>
 * <li>it removes whatever an earlier attempt of this job recorded for that upload, so a retried job never
 * leaves two sets of derived files;</li>
 * <li>it reads the stored source through the storage port, lazily, as the {@code UploadedFile} the
 * derivation expects, and derives the files;</li>
 * <li>it stores and records each file against the owner and the upload, exactly as a derivation inside the
 * upload does, taking back everything it wrote when a write fails;</li>
 * <li>it takes back what it wrote when the upload stopped being current while it derived, since the newer
 * upload's replacement may have run before these rows existed.</li>
 * </ol>
 *
 * <p>
 * A derivation refusing the source — {@code UnsupportedFileTypeException}, the refusal that answers
 * {@code 415} on upload, or an {@code IllegalArgumentException} — fails the job without a retry: the stored
 * bytes will not change between attempts. Any other failure is retried on the job queue's schedule. The kind
 * uses {@code JobKeyPolicy.REPLACE}, so a newer upload cancels the waiting derivation of an older one.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile handler = new DerivationJobGenerator(config, derived).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivedFileWrites
 * @since  0.9.0
 */
public final class DerivationJobGenerator {

    /** The suffix of a generated background derivation, after the derived attachment's type-name stem. */
    public static final String SUFFIX = "Derivation";

    /** The constant a generated background derivation publishes its job kind as. */
    public static final String KIND_CONSTANT = "KIND";

    /** The name of the method answering the job definition. */
    private static final String DEFINITION_METHOD = "definition";

    /** The constructor parameter supplying the optional tuning. */
    private static final String TUNING_PARAM = "tuning";

    /** The application event publisher field. */
    private static final String EVENTS_FIELD = "events";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The source repository field name. */
    private static final String REPO_FIELD = "fileRepository";

    /** The source bucket constant name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The reason parameter name of the queue's callbacks. */
    private static final String REASON_PARAM = "reason";

    /** The claimed job parameter name. */
    private static final String JOB_PARAM = "job";

    /** The helper telling whether the upload is still the owner's current one. */
    private static final String IS_CURRENT = "isCurrent";

    /** The helper removing what an earlier attempt recorded. */
    private static final String REMOVE_DERIVED = "removeDerived";

    /** The helper deriving the files from the stored source. */
    private static final String DERIVE = "derive";

    /** The source-row parameter name. */
    private static final String SOURCE_ROW = "source";

    /** Opens the reason a refused derivation fails its job with, before the refused file's name. */
    private static final String REFUSED_MESSAGE = "The derivation refused the stored file ";

    /** Joins the refused file's name and the reason the derivation gave. */
    private static final String REASON_SEPARATOR = ": ";

    /** Declares a method's owner and upload parameters in the order every helper takes them. */
    private static final String OWNER_AND_UPLOAD = "$N, $N";

    /** Opens the branch taken when the upload is no longer the owner's current one. */
    private static final String IF_NOT_CURRENT = "if (!$N(" + OWNER_AND_UPLOAD + "))";

    /** Ends the job without doing anything. */
    private static final String RETURN = "return";

    /** The source attachment's storage and naming configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment derived in the background. */
    private final DerivedAttachment derived;

    /** How the owning entity's tenants share the attachment. */
    private final AttachmentShape.Tenancy tenancy;

    /**
     * Creates the generator of an attachment no tenant owns.
     *
     * @param config  the source attachment's storage and naming configuration.
     * @param derived the attachment derived from it in the background.
     */
    public DerivationJobGenerator(final FileControllerGeneratorConfig config, final DerivedAttachment derived) {

        this(config, derived, AttachmentShape.Tenancy.NONE);
    }

    /**
     * Creates the generator.
     *
     * @param config  the source attachment's storage and naming configuration.
     * @param derived the attachment derived from it in the background.
     * @param tenancy how the owning entity's tenants share the attachment: the derived objects are stored under
     *                the tenant's key prefix when a tenant owns it.
     */
    public DerivationJobGenerator(
        final FileControllerGeneratorConfig config, final DerivedAttachment derived,
        final AttachmentShape.Tenancy tenancy) {

        this.config = config;
        this.derived = derived;
        this.tenancy = tenancy;
    }

    /**
     * The generated background derivation of a derived attachment.
     *
     * <p>
     * The one place the name is decided: the upload enqueuing the job, the handler running it and the endpoint
     * reporting on it all refer to the handler's {@link #KIND_CONSTANT}.
     * </p>
     *
     * @param  packageName the entity package.
     * @param  stem        the derived attachment's type-name stem, for example {@code RecordingArtworkBackdrop}.
     * @return             the handler's type.
     */
    public static ClassName handlerType(final String packageName, final String stem) {

        return ClassName.get(packageName, stem + SUFFIX);
    }

    /**
     * Generates the job handler.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(derived.jobHandlerType().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(SpringFileClassNames.JOB_HANDLER)
            .addAnnotation(SpringFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(kindField(config.ownerName(), derived.name()))
            .addField(AttachmentFields.constant(BUCKET_FIELD, config.bucket()))
            .addField(AttachmentFields.constant(derived.bucketConstant(), derived.bucket()));
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.FILE_STORAGE_PORT,
            DerivedFileWrites.PORT_FIELD);
        AttachmentFields.inject(builder, constructor, config.fileRepositoryType(), REPO_FIELD);
        AttachmentFields.inject(builder, constructor, derived.fileRepositoryType(), derived.repositoryField());
        AttachmentFields.inject(builder, constructor, derived.derivationType(), derived.derivationField());
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.APPLICATION_EVENT_PUBLISHER, EVENTS_FIELD);

        // The job runs under the tenant it was enqueued under, and the files it derives are that tenant's objects.
        if (tenancy != AttachmentShape.Tenancy.NONE) {

            AttachmentFields.inject(builder, constructor, SpringFileClassNames.TENANT_CONTEXT,
                FileAttachmentsGenerator.TENANT_FIELD);
        }
        injectTuning(builder, constructor);

        builder.addMethod(constructor.build())
            .addMethod(definitionMethod(SpringFileClassNames.JOB_DEFINITION, SpringFileClassNames.JOB_KEY_POLICY))
            .addMethod(handleMethod())
            .addMethod(lifecycleCallback("onRetry", "retrying", true))
            .addMethod(lifecycleCallback("onGiveUp", "failed", false))
            .addMethod(announceMethod())
            .addMethod(currentCheckMethod())
            .addMethod(removeDerivedMethod())
            .addMethod(deriveMethod())
            .addMethod(DerivedFileWrites.recordMethod(config.ownerIdType(), derived));

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    /**
     * The public constant naming a background derivation's job kind.
     *
     * @param  ownerName      the owning entity's simple name.
     * @param  attachmentName the derived attachment's name.
     * @return                the constant.
     */
    public static FieldSpec kindField(final String ownerName, final String attachmentName) {

        return FieldSpec.builder(String.class, KIND_CONSTANT, Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .initializer("$S", AttachmentNames.derivationJobKind(ownerName, attachmentName))
            .build();
    }

    /**
     * Injects the optional tuning of the handler's job definition.
     *
     * <p>
     * The tuning is asked for through an {@code ObjectProvider}, so an application that configures nothing needs no
     * bean and runs the defaults, unchanged. Asking happens in {@code definition()}, not the constructor, which
     * therefore cannot fail.
     * </p>
     *
     * @param builder     the handler class.
     * @param constructor the handler's constructor.
     */
    public static void injectTuning(final TypeSpec.Builder builder, final MethodSpec.Builder constructor) {

        AttachmentFields.inject(builder, constructor,
            ParameterizedTypeName.get(SpringFileClassNames.OBJECT_PROVIDER, SpringFileClassNames.JOB_DEFINITION_TUNING),
            TUNING_PARAM);
    }

    /**
     * The handler's {@code definition()}: its kind, replacing a waiting job of the same owner, adjusted by the
     * application's {@code JobDefinitionTuning} when it has one.
     *
     * @param  definition the {@code JobDefinition} type.
     * @param  keyPolicy  the {@code JobKeyPolicy} type.
     * @return            the method.
     */
    public static MethodSpec definitionMethod(final ClassName definition, final ClassName keyPolicy) {

        return MethodSpec.methodBuilder(DEFINITION_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(definition)
            .addStatement("return $N.getIfAvailable(() -> $T.NONE).tune($T.of($N).withKeyPolicy($T.REPLACE))",
                TUNING_PARAM, SpringFileClassNames.JOB_DEFINITION_TUNING, definition, KIND_CONSTANT, keyPolicy)
            .build();
    }

    /**
     * The statements reading the owner and the upload a job was scheduled for.
     *
     * @param  ownerIdType the owning entity's id type.
     * @return             the statements declaring {@code id} and {@code sourceId}.
     */
    public static CodeBlock readKeyAndPayload(final TypeName ownerIdType) {

        return CodeBlock.builder()
            .addStatement("final $T $N = $L", ownerIdType, DerivedFileWrites.ID_PARAM,
                OwnerIdKeys.parse(ownerIdType, CodeBlock.of("$N.key()", JOB_PARAM)))
            .addStatement("final $T $N = $T.fromString($N.payload())", UUID.class, DerivedFileWrites.SOURCE_PARAM,
                UUID.class, JOB_PARAM)
            .build();
    }

    private MethodSpec handleMethod() {

        final String id = DerivedFileWrites.ID_PARAM;
        final String sourceId = DerivedFileWrites.SOURCE_PARAM;
        final String writes = DerivedFileWrites.WRITES_PARAM;

        return MethodSpec.methodBuilder("handle")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(SpringFileClassNames.JOB, JOB_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(readKeyAndPayload(config.ownerIdType()))
            .beginControlFlow(IF_NOT_CURRENT, IS_CURRENT, id, sourceId)
            .addStatement(RETURN)
            .endControlFlow()
            .addStatement("final $T<$T> $N = $N.$N(" + OWNER_AND_UPLOAD + ").stream().findFirst()", Optional.class,
                config.fileEntityType(), SOURCE_ROW, REPO_FIELD, CurrentUploadQueries.FIND_BY_SOURCE, id, sourceId)
            .beginControlFlow("if ($N.isEmpty())", SOURCE_ROW)
            .addStatement(RETURN)
            .endControlFlow()
            .addStatement("announce($T.started($S, $S, $N, $N, $N.attempts()))",
                SpringFileClassNames.DERIVATION_LIFECYCLE, config.ownerName(), derived.name(), id, sourceId, JOB_PARAM)
            .addStatement("$N(" + OWNER_AND_UPLOAD + ")", REMOVE_DERIVED, id, sourceId)
            .addStatement("final $T<$T> files = $N($N.get())", List.class, SpringFileClassNames.DERIVED_FILE, DERIVE,
                SOURCE_ROW)
            .addCode(FileAttachmentsGenerator.newWrites(writes, tenancy != AttachmentShape.Tenancy.NONE))
            .addStatement("final $T<$T> announced = new $T<>()", List.class, announcedType(), ArrayList.class)
            .beginControlFlow("try")
            .beginControlFlow("for (final $T derived: files)", SpringFileClassNames.DERIVED_FILE)
            .addStatement("final $T row = $N($N, " + OWNER_AND_UPLOAD + ", derived)", derived.fileEntityType(),
                derived.recordMethod(), writes, id, sourceId)
            .addStatement("announced.add(new $T(row.getId(), derived.name(), derived.contentType(), derived.size(), "
                + "derived.metadata()))", announcedType())
            .endControlFlow()
            .nextControlFlow("catch (final $T exception)", RuntimeException.class)
            .addCode(DerivedFileWrites.undoAll())
            .addStatement("throw exception")
            // The files on disk go however recording ended: a failure to delete one is logged, never fatal.
            .nextControlFlow("finally")
            .addStatement("$T.releaseQuietly(files)", SpringFileClassNames.DERIVED_FILES)
            .endControlFlow()
            // A newer upload may have become current while this one was derived, and its replacement removed
            // this upload's rows before these existed: they would be files no reader ever sees.
            .beginControlFlow(IF_NOT_CURRENT, IS_CURRENT, id, sourceId)
            .addStatement("$N.undoSteps().forEach($T::run)", writes, Runnable.class)
            .nextControlFlow("else")
            .addStatement("$N.publishEvent(new $T($S, $S, $N, $N, announced))", EVENTS_FIELD,
                SpringFileClassNames.DERIVED_FILES_STORED, config.ownerName(), derived.name(), id, sourceId)
            .endControlFlow()
            .build();
    }

    // The queue calls these once the transition is recorded, so what is announced has happened: a retry when
    // another attempt follows, the end when none does (a refusal, the last attempt, the deadline, a crash).
    private MethodSpec lifecycleCallback(final String name, final String factory, final boolean withRetryAt) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(SpringFileClassNames.JOB, JOB_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String.class, REASON_PARAM).addModifiers(Modifier.FINAL).build());

        if (withRetryAt) {

            method.addParameter(ParameterSpec.builder(Instant.class, "retryAt").addModifiers(Modifier.FINAL).build());
        }

        return method.addCode(readKeyAndPayload(config.ownerIdType()))
            .addStatement("announce($T.$N($S, $S, $N, $N, $N.attempts(), $N))",
                SpringFileClassNames.DERIVATION_LIFECYCLE, factory, config.ownerName(), derived.name(),
                DerivedFileWrites.ID_PARAM, DerivedFileWrites.SOURCE_PARAM, JOB_PARAM, REASON_PARAM)
            .build();
    }

    // A listener that fails must never fail the derivation or the queue's own bookkeeping.
    private MethodSpec announceMethod() {

        return MethodSpec.methodBuilder("announce")
            .addModifiers(Modifier.PRIVATE)
            .addParameter(ParameterSpec.builder(SpringFileClassNames.DERIVATION_LIFECYCLE, "event")
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("$T.publishQuietly($N::publishEvent, event)", SpringFileClassNames.DERIVATION_LIFECYCLE,
                EVENTS_FIELD)
            .build();
    }

    private static ClassName announcedType() {

        return SpringFileClassNames.DERIVED_FILES_STORED.nestedClass("Stored");
    }

    private MethodSpec currentCheckMethod() {

        return MethodSpec.methodBuilder(IS_CURRENT)
            .addModifiers(Modifier.PRIVATE)
            .returns(TypeName.BOOLEAN)
            .addParameters(ownerAndUpload())
            .addStatement("return $N.$N($N).filter($N::equals).isPresent()", REPO_FIELD,
                CurrentUploadQueries.CURRENT_SOURCE, DerivedFileWrites.ID_PARAM, DerivedFileWrites.SOURCE_PARAM)
            .build();
    }

    // Rows first, then objects, as every removal of derived files: a failure between the two leaves objects no
    // row points at, never a row whose download fails.
    private MethodSpec removeDerivedMethod() {

        return MethodSpec.methodBuilder(REMOVE_DERIVED)
            .addModifiers(Modifier.PRIVATE)
            .addParameters(ownerAndUpload())
            .addStatement(DerivedFileWrites.ABANDONED_LIST, List.class, SpringFileClassNames.FILE_REF, ArrayList.class)
            .addCode(DerivedFileWrites.removalLoop(derived.fileEntityType(), derived.repositoryField(),
                derived.bucketConstant(), CodeBlock.of("$N", DerivedFileWrites.SOURCE_PARAM)))
            .addStatement(DerivedFileWrites.DELETE_ABANDONED, DerivedFileWrites.PORT_FIELD)
            .build();
    }

    // The source is opened lazily, once per read, so a derivation reading it as a stream never holds it whole;
    // one reading every byte is bounded by the source's declared maximum size. A refusal is final: the stored
    // bytes are the same on every attempt, so retrying could only fail the same way.
    private MethodSpec deriveMethod() {

        return MethodSpec.methodBuilder(DERIVE)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.DERIVED_FILE))
            .addParameter(
                ParameterSpec.builder(config.fileEntityType(), SOURCE_ROW).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T object = new $T($N, $N.getStorageKey())", SpringFileClassNames.FILE_REF,
                SpringFileClassNames.FILE_REF, BUCKET_FIELD, SOURCE_ROW)
            .addStatement(
                "final $T upload = new $T($N.getFilename(), $N.getContentType(), $N.getSize(),\n"
                    + "    () -> $N.retrieve(object).content())",
                SpringFileClassNames.UPLOADED_FILE, SpringFileClassNames.UPLOADED_FILE, SOURCE_ROW, SOURCE_ROW,
                SOURCE_ROW, DerivedFileWrites.PORT_FIELD)
            .beginControlFlow("try")
            .addStatement("return $T.distinctOrRelease($N.derive(upload))", SpringFileClassNames.DERIVED_FILES,
                derived.derivationField())
            .nextControlFlow("catch (final $T | $T refused)", SpringFileClassNames.UNSUPPORTED_FILE_TYPE,
                IllegalArgumentException.class)
            .addStatement("throw new $T($S + $N.getFilename() + $S + $T.describe(refused), refused)",
                SpringFileClassNames.NON_RETRYABLE_JOB, REFUSED_MESSAGE, SOURCE_ROW, REASON_SEPARATOR,
                SpringFileClassNames.JOB_FAILURES)
            .endControlFlow()
            .build();
    }

    private List<ParameterSpec> ownerAndUpload() {

        return List.of(
            ParameterSpec.builder(config.ownerIdType(), DerivedFileWrites.ID_PARAM)
                .addModifiers(Modifier.FINAL)
                .build(),
            ParameterSpec.builder(UUID.class, DerivedFileWrites.SOURCE_PARAM).addModifiers(Modifier.FINAL).build());
    }
}
