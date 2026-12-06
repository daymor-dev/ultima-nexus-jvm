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

import java.util.List;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the {@code {Entity}FileSubResourceController} exposing one of an
 * entity's {@code @StoreFile} attachments over REST.
 *
 * <p>
 * The generated controller translates HTTP only: an upload is checked against
 * the declared content types and size, then handed to the generated
 * {@code {Entity}FileAttachments} service, which inspects, derives, stores and
 * records it; downloads stream straight back off the {@code FileStoragePort}.
 * The endpoints are:
 * </p>
 * <ul>
 * <li>{@code POST /{id}/<name>} — upload a multipart file (uploaded attachments only).</li>
 * <li>{@code GET /{id}/<name>} — list what is already attached.</li>
 * <li>{@code GET /{id}/<name>/{fileId}} — stream a file back.</li>
 * <li>{@code GET /{id}/<name>/current} — stream the one file of an attachment holding one.</li>
 * <li>{@code GET /{id}/<name>/variants/{variant}} — stream a derived file by its name (derived
 * attachments only).</li>
 * <li>{@code GET /{id}/<name>/derivation} — where the newest background derivation stands (attachments
 * derived in the background only).</li>
 * <li>{@code DELETE /{id}/<name>/{fileId}} — delete a file (uploaded attachments only).</li>
 * </ul>
 *
 * <p>
 * For an entity declaring an owner or a tenant scope, every one of these routes first asks the entity's own service
 * whether the caller reaches the row, through {@link FileOwnershipGate}: a row the caller cannot read, may not change
 * for a write, or that belongs to another tenant, answers as a missing row does.
 * </p>
 *
 * {@snippet :
 *
 * var gen = new FileSubResourceControllerGenerator(fileConfig, shape);
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FileSubResourceControllerGenerator {

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The repository field name. */
    private static final String REPO_FIELD = "fileRepository";

    /** The attachment service field name. */
    private static final String ATTACHMENTS_FIELD = "attachments";

    /** The bucket-constant field name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The generated upload-limits constant name. */
    private static final String LIMITS_FIELD = UploadLimitsField.NAME;

    /** The parent id path variable name. */
    private static final String ID_PARAM = "id";

    /** The multipart part the upload reads, and the filename recorded when the part names none. */
    private static final String FILE_PARAM = "file";

    /** The file id path variable name. */
    private static final String FILE_ID_PARAM = "fileId";

    /** The download / delete path suffix. */
    private static final String FILE_ID_PATH = "/{" + FILE_ID_PARAM + "}";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates a new file sub-resource controller generator.
     *
     * @param config the generator configuration.
     * @param shape  the attachment's shape.
     */
    public FileSubResourceControllerGenerator(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Generates the file sub-resource controller as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final String className = config.entitySimpleName() + "FileSubResourceController";
        final String basePath = config.parentRestPath() + "/{" + ID_PARAM + "}/" + config.pathSegment();
        final ParameterizedTypeName responseWc
            = ParameterizedTypeName.get(SpringFileClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.REST_CONTROLLER)
            .addAnnotation(
                AnnotationSpec.builder(SpringFileClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", basePath).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build());

        builder
            .addField(FieldSpec.builder(String.class, BUCKET_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$S", config.bucket())
                .build());

        addFieldsAndConstructor(builder);

        if (!shape.derived()) {

            builder.addField(limitsField());
            addUploadEndpoint(builder, responseWc);
            addDeleteEndpoint(builder, responseWc);
        }
        addListEndpoint(builder);
        new FileReadEndpoints(config, shape).appendTo(builder);
        new FileOwnershipGate(config.rows()).scopeRoutes(builder);

        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void addFieldsAndConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
        AttachmentFields.inject(builder, constructor, SpringFileClassNames.FILE_STORAGE_PORT, PORT_FIELD);
        AttachmentFields.inject(builder, constructor, config.fileRepositoryType(), REPO_FIELD);

        if (!shape.derived()) {

            AttachmentFields.inject(builder, constructor, shape.attachmentsType(), ATTACHMENTS_FIELD);
        }

        if (shape.derivedInBackground()) {

            DerivationStatusEndpoint.appendTo(builder, constructor, config);
        }
        new FileOwnershipGate(config.rows()).inject(builder, constructor);

        if (config.rows().probe() != null && (shape.single() || shape.derived())) {

            AttachmentFields.inject(builder, constructor, config.rows().probe().service(),
                FileOwnershipGate.SERVICE_FIELD);
        }
        builder.addMethod(constructor.build());
    }

    private void addUploadEndpoint(final TypeSpec.Builder builder, final ParameterizedTypeName responseWc) {

        builder.addMethod(MethodSpec.methodBuilder("upload")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.POST_MAPPING)
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(SpringFileClassNames.MULTIPART_FILE, FILE_PARAM)
                .addAnnotation(SpringFileClassNames.REQUEST_PART)
                .build())
            .addStatement("final $T contentType = file.getContentType() == null ? $S : file.getContentType()",
                String.class, "application/octet-stream")
            .addStatement("final $T filename = file.getOriginalFilename() == null ? $S : file.getOriginalFilename()",
                String.class, FILE_PARAM)
            // Both gates run before anything is read: a multipart part already knows its length, so
            // nothing has to be read to find out it is too large.
            .addStatement("$N.rejectUnsupportedType(contentType)", LIMITS_FIELD)
            .addStatement("$N.rejectOversized(file.getSize())", LIMITS_FIELD)
            .addStatement("final $T upload = new $T(filename, contentType, file.getSize(), $N::getInputStream)",
                SpringFileClassNames.UPLOADED_FILE, SpringFileClassNames.UPLOADED_FILE, FILE_PARAM)
            .addStatement("final $T metadata = $N.attach($N, upload)", config.fileEntityType(), ATTACHMENTS_FIELD,
                ID_PARAM)
            .addStatement("return $T.status($T.CREATED).body(metadata.getId())", SpringFileClassNames.RESPONSE_ENTITY,
                SpringFileClassNames.HTTP_STATUS)
            .build());
    }

    private FieldSpec limitsField() {

        return UploadLimitsField.of(SpringFileClassNames.FILE_UPLOAD_LIMITS, config.contentTypes(),
            config.maximumBytes());
    }

    // Returns the listing directly rather than wrapped in a ResponseEntity: there is no status or
    // header to decide here, and an empty list is a successful answer — a record with no
    // attachments is ordinary, never a 404.
    private void addListEndpoint(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("list")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringFileClassNames.GET_MAPPING)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.STORED_FILE))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .addStatement(
                "return $N.$N($N).stream()\n"
                    + "    .map(row -> new $T(row.getId(), row.getFilename(), row.getContentType(), row.getSize()$L))\n"
                    + "    .toList()",
                REPO_FIELD, shape.listingMethod(), ID_PARAM, SpringFileClassNames.STORED_FILE, checksumArgument())
            .build());
    }

    // A deduplicating attachment lists each file's checksum, so a client can tell identical content apart from
    // same-named files without fetching a byte.
    private String checksumArgument() {

        if (shape.deduplicated()) {

            return ", row.getContentHash()";
        }
        return "";
    }

    private void addDeleteEndpoint(final TypeSpec.Builder builder, final ParameterizedTypeName responseWc) {

        builder.addMethod(MethodSpec.methodBuilder("delete")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(SpringFileClassNames.DELETE_MAPPING)
                .addMember(VALUE, "$S", FILE_ID_PATH)
                .build())
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(TypeName.get(UUID.class), FILE_ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .beginControlFlow("if (!$N.detach($N, $N))", ATTACHMENTS_FIELD, ID_PARAM, FILE_ID_PARAM)
            .addStatement("throw new $T($T.NOT_FOUND)", SpringFileClassNames.RESPONSE_STATUS_EXCEPTION,
                SpringFileClassNames.HTTP_STATUS)
            .endControlFlow()
            .addStatement("return $T.noContent().build()", SpringFileClassNames.RESPONSE_ENTITY)
            .build());
    }
}
