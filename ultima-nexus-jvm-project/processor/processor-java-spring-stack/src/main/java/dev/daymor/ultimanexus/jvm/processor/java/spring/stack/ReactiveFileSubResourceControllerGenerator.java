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

import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicLong;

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
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileOwnershipGate;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.UploadLimitsField;

/**
 * Generates the reactive {@code {Entity}FileSubResourceController} exposing one
 * of an entity's {@code @StoreFile} attachments over non-blocking WebFlux
 * endpoints.
 *
 * <p>
 * The reactive twin of {@code FileSubResourceControllerGenerator}: the
 * generated controller translates HTTP only. An upload is checked against the
 * declared content types and size, then handed to the generated
 * {@code {Entity}FileAttachments} service — streamed chunk by chunk when
 * nothing reads it before it is stored, held whole (bounded by the declared
 * size) when an inspector or a derivation has to read it. Reads stream straight
 * back off the {@code ReactiveFileStoragePort} as a {@code Flux<DataBuffer>}.
 * Every endpoint returns a publisher, so no thread blocks on I/O. The endpoints
 * mirror the servlet contract exactly:
 * </p>
 * <ul>
 * <li>{@code POST /{id}/<name>} — upload a multipart file (uploaded attachments only).</li>
 * <li>{@code GET /{id}/<name>} — list what is already attached.</li>
 * <li>{@code GET /{id}/<name>/{fileId}} — stream a file back.</li>
 * <li>{@code GET /{id}/<name>/current} — stream the one file of an attachment holding one.</li>
 * <li>{@code GET /{id}/<name>/variants/{variant}} — stream a derived file by its name.</li>
 * <li>{@code GET /{id}/<name>/derivation} — where the newest background derivation stands (attachments
 * derived in the background only).</li>
 * <li>{@code DELETE /{id}/<name>/{fileId}} — delete a file (uploaded attachments only).</li>
 * </ul>
 *
 * <p>
 * For an entity declaring an owner, every one of these routes first reads the row narrowed to the caller, through
 * {@link ReactiveFileOwnershipGate}, and does its own work only once the row was found: a row the caller cannot read,
 * or may not change for a write, answers as a missing row does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveFileSubResourceControllerGenerator(config, shape).generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveFileSubResourceControllerGenerator {

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The template field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The attachment service field name. */
    private static final String ATTACHMENTS_FIELD = "attachments";

    /** The bucket-constant field name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The owner-id path variable name. */
    private static final String ID_PARAM = "id";

    /** The file-id path variable name. */
    private static final String FILE_ID_PARAM = "fileId";

    /** The multipart part parameter name. */
    private static final String FILE_PARAM = "file";

    /** The buffer parameter of the copying helpers. */
    private static final String BUFFER_PARAM = "buffer";

    /** Returns a copied buffer to its pool. */
    private static final String RELEASE_BUFFER = "$T.release(buffer)";

    /** The download / delete path suffix. */
    private static final String FILE_ID_PATH = "/{" + FILE_ID_PARAM + "}";

    /** The {@code publisherToFlowPublisher} adapter method name. */
    private static final String TO_FLOW = "toFlow";

    /** The generated controller class-name suffix. */
    private static final String CONTROLLER_SUFFIX = "FileSubResourceController";

    /** Answers a stored upload with its identifier. */
    private static final String CREATED = "    .map(row -> $T.status($T.CREATED).body(row.getId()))";

    /**
     * The owner-id metadata column name.
     *
     * <p>
     * Spelled as the column rather than the property because {@code Criteria}
     * resolves a name as a property path first and only falls back to the raw
     * text — and {@code owner_id} resolves as neither a property nor a path, so
     * the fallback is what reaches the query. It matches the column the metadata
     * entity maps.
     * </p>
     */
    private static final String OWNER_ID_COLUMN = "owner_id";

    /**
     * The filename property the listing sorts on.
     *
     * <p>
     * A property name, not a column name: {@code Sort} is mapped through the
     * entity's persistent properties, unlike {@code Criteria}, whose unresolved
     * names fall through to the column verbatim. The two happen to coincide here
     * because the property is a single lowercase word, so keep them distinct in
     * name to stop a future rename from silently targeting the wrong one.
     * </p>
     */
    private static final String FILENAME_PROPERTY = "filename";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates a reactive file sub-resource controller generator.
     *
     * @param generatorConfig the generator configuration.
     * @param attachmentShape the attachment's shape.
     */
    ReactiveFileSubResourceControllerGenerator(
        final FileControllerGeneratorConfig generatorConfig, final AttachmentShape attachmentShape) {

        this.config = generatorConfig;
        this.shape = attachmentShape;
    }

    /**
     * Generates the reactive file sub-resource controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final String className = config.entitySimpleName() + CONTROLLER_SUFFIX;
        final String basePath = config.parentRestPath() + "/{" + ID_PARAM + "}/" + config.pathSegment();
        final ParameterizedTypeName responseMono = ReactiveAttachmentTypes.monoOf(ParameterizedTypeName
            .get(ReactiveFileClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class)));

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ReactiveFileClassNames.REST_CONTROLLER)
            .addAnnotation(
                AnnotationSpec.builder(ReactiveFileClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", basePath).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build())
            .addField(AttachmentFields.constant(BUCKET_FIELD, config.bucket()));

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.REACTIVE_FILE_STORAGE_PORT, PORT_FIELD);
        AttachmentFields.inject(builder, constructor, ReactiveFileClassNames.R2DBC_ENTITY_TEMPLATE, TEMPLATE_FIELD);

        if (!shape.derived()) {

            AttachmentFields.inject(builder, constructor, shape.attachmentsType(), ATTACHMENTS_FIELD);
            builder
                .addField(UploadLimitsField.of(ReactiveFileClassNames.FILE_UPLOAD_LIMITS, config.contentTypes(),
                    config.maximumBytes()))
                .addMethod(uploadEndpoint(responseMono))
                .addMethod(deleteEndpoint(responseMono))
                .addMethod(bufferHelper());
        }

        if (shape.derivedInBackground()) {

            ReactiveDerivationStatusEndpoint.appendTo(builder, constructor, config);
        }
        final ReactiveFileOwnershipGate gate = new ReactiveFileOwnershipGate(config.rows());
        gate.inject(builder, constructor);

        if (config.rows().probe() != null && (shape.single() || shape.derived())) {

            AttachmentFields.inject(builder, constructor, config.rows().probe().service(),
                FileOwnershipGate.SERVICE_FIELD);
        }
        builder.addMethod(constructor.build()).addMethod(listEndpoint());
        new ReactiveFileReadEndpoints(config, shape).appendTo(builder);
        gate.scopeRoutes(builder);

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec uploadEndpoint(final ParameterizedTypeName responseMono) {

        return MethodSpec.methodBuilder("upload")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ReactiveFileClassNames.POST_MAPPING)
            .returns(responseMono)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(ReactiveFileClassNames.FILE_PART, FILE_PARAM)
                .addAnnotation(ReactiveFileClassNames.REQUEST_PART)
                .build())
            .addCode(uploadBody())
            .build();
    }

    private CodeBlock uploadBody() {

        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T contentType = file.headers().getContentType() == null ? $S : "
            + "file.headers().getContentType().toString()", String.class, "application/octet-stream");
        // Refused before a byte is streamed: the type is known from the part's headers, so an
        // unacceptable upload never reaches the store.
        code.addStatement("$N.rejectUnsupportedType(contentType)", UploadLimitsField.NAME);
        // Refused from the declared length before a byte is read, so the refusal happens while the
        // response status can still be set. The streaming guard below is what actually enforces the
        // ceiling — a client may declare nothing, or lie — but it fails mid-body, where the status
        // is already committed, so it cannot be the only check.
        code.addStatement("$N.rejectOversized($T.max(0L, file.headers().getContentLength()))", UploadLimitsField.NAME,
            Math.class);
        // Counted as the buffers pass, so an oversized body fails while it streams instead of after
        // the store — or the buffer an inspector reads — has taken all of it.
        code.addStatement("final $T uploaded = new $T()", AtomicLong.class, AtomicLong.class);

        if (shape.examined()) {

            // Held whole because an inspector or a derivation reads every byte before anything is
            // stored; the declared ceiling, which such an attachment must declare, bounds what is held.
            return code.addStatement("return $T.join(file.content()\n"
                + "        .doOnNext(buffer -> $N.rejectOversized(uploaded.addAndGet(buffer.readableByteCount()))))\n"
                + "    .map($N::bytesOf)\n"
                + "    .switchIfEmpty($T.fromSupplier(() -> new byte[0]))\n"
                + "    .flatMap(bytes -> $N.attach($N, $T.ofBytes(file.filename(), contentType, bytes)))\n"
                + CREATED, ReactiveFileClassNames.DATA_BUFFER_UTILS, UploadLimitsField.NAME, controllerName(),
                ReactorClassNames.MONO, ATTACHMENTS_FIELD, ID_PARAM, ReactiveFileClassNames.UPLOADED_FILE,
                ReactiveFileClassNames.RESPONSE_ENTITY, ReactiveFileClassNames.HTTP_STATUS).build();
        }
        code.addStatement(
            "final $T<$T> bytes = $T.$N(file.content().map($N::toByteBuffer)"
                + ".doOnNext(buffer -> $N.rejectOversized(uploaded.addAndGet(buffer.remaining()))))",
            ClassName.get(Flow.Publisher.class), ByteBuffer.class, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
            controllerName(), UploadLimitsField.NAME);

        return code
            .addStatement("return $N.attach($N, file.filename(), contentType, bytes, uploaded::get)\n" + CREATED,
                ATTACHMENTS_FIELD, ID_PARAM, ReactiveFileClassNames.RESPONSE_ENTITY, ReactiveFileClassNames.HTTP_STATUS)
            .build();
    }

    // A Flux rather than a Mono<List>: the rows stream out as the driver produces them, so the
    // whole listing never has to be assembled in memory first. An empty result is a successful
    // empty stream — a record with no attachments is ordinary, never a 404.
    private MethodSpec listEndpoint() {

        return MethodSpec.methodBuilder("list")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ReactiveFileClassNames.GET_MAPPING)
            .returns(ParameterizedTypeName.get(ReactorClassNames.FLUX, ReactiveFileClassNames.STORED_FILE))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addStatement(
                "return $L\n"
                    + "    .map(row -> new $T(row.getId(), row.getFilename(), row.getContentType(), row.getSize()$L))",
                listing(), ReactiveFileClassNames.STORED_FILE, checksumArgument())
            .build();
    }

    // A deduplicating attachment lists the checksum that names each file's content.
    private String checksumArgument() {

        if (shape.deduplicated()) {

            return ", row.getContentHash()";
        }
        return "";
    }

    // An attachment following the owner's current upload lists that upload's files; any other lists every file.
    private CodeBlock listing() {

        if (shape.readsCurrent()) {

            return CodeBlock.of("$N($N)", ReactiveFileReadEndpoints.CURRENT_ROWS, ID_PARAM);
        }
        return CodeBlock.of("$N.select($T.query($T.where($S).is($N)).sort($T.by($S)), $T.class)", TEMPLATE_FIELD,
            ReactiveFileClassNames.QUERY, ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN, ID_PARAM,
            ReactiveFileClassNames.SORT, FILENAME_PROPERTY, config.fileEntityType());
    }

    private MethodSpec deleteEndpoint(final ParameterizedTypeName responseMono) {

        return MethodSpec.methodBuilder("delete")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(ReactiveFileClassNames.DELETE_MAPPING)
                .addMember(VALUE, "$S", FILE_ID_PATH)
                .build())
            .returns(responseMono)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(TypeName.get(UUID.class), FILE_ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addStatement(
                "return $N.detach($N, $N)\n    .filter($T::booleanValue)\n"
                    + "    .switchIfEmpty($T.error(new $T($T.NOT_FOUND)))\n    .thenReturn($T.noContent().build())",
                ATTACHMENTS_FIELD, ID_PARAM, FILE_ID_PARAM, Boolean.class, ReactorClassNames.MONO,
                ReactiveFileClassNames.RESPONSE_STATUS_EXCEPTION, ReactiveFileClassNames.HTTP_STATUS,
                ReactiveFileClassNames.RESPONSE_ENTITY)
            .build();
    }

    // The streamed path copies each buffer out and releases it; the held path copies the joined one.
    private MethodSpec bufferHelper() {

        if (shape.examined()) {

            return MethodSpec.methodBuilder("bytesOf")
                .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
                .returns(byte[].class)
                .addParameter(ParameterSpec.builder(ReactiveFileClassNames.DATA_BUFFER, BUFFER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("final byte[] bytes = new byte[buffer.readableByteCount()]")
                .addStatement("buffer.read(bytes)")
                .addStatement(RELEASE_BUFFER, ReactiveFileClassNames.DATA_BUFFER_UTILS)
                .addStatement("return bytes")
                .build();
        }

        return MethodSpec.methodBuilder("toByteBuffer")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(ByteBuffer.class)
            .addParameter(ParameterSpec.builder(ReactiveFileClassNames.DATA_BUFFER, BUFFER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("final byte[] chunk = new byte[buffer.readableByteCount()]")
            .addStatement("buffer.read(chunk)")
            .addStatement(RELEASE_BUFFER, ReactiveFileClassNames.DATA_BUFFER_UTILS)
            .addStatement("return $T.wrap(chunk)", ByteBuffer.class)
            .build();
    }

    private String controllerName() {

        return config.entitySimpleName() + CONTROLLER_SUFFIX;
    }
}
