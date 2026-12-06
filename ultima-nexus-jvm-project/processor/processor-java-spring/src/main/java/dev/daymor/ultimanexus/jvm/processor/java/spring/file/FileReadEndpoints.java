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
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

/**
 * Adds the read endpoints of a blocking attachment controller: a file by its id, the one file of an
 * attachment holding one, and a derived file by its name.
 *
 * <p>
 * Every read resolves its address to one stored file, then serves it the same way: an {@code ETag}
 * naming that file, {@code 304 Not Modified} when the caller already holds it, and byte ranges for a
 * partial read. The reads addressed by purpose — {@code /current}, {@code /variants/{variant}} — are what
 * a screen asks for without listing the attachment first; their tag changes whenever the attachment is
 * replaced, so a cached copy is revalidated with a request carrying no body when nothing changed.
 * </p>
 *
 * {@snippet :
 *
 * new FileReadEndpoints(config, shape).appendTo(controller);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileSubResourceControllerGenerator
 * @since  0.9.0
 */
final class FileReadEndpoints {

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The {@code required} annotation member of an optional header. */
    private static final String REQUIRED = "required";

    /** The try clause of a generated try/catch. */
    private static final String TRY_CLAUSE = "try";

    /** The catch clause of a generated try/catch. */
    private static final String CATCH_CLAUSE = "catch (final $T exception)";

    /** The port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The repository field name. */
    private static final String REPO_FIELD = "fileRepository";

    /** The bucket-constant field name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The parent id path variable name. */
    private static final String ID_PARAM = "id";

    /** The file id path variable name. */
    private static final String FILE_ID_PARAM = "fileId";

    /** The variant path variable name. */
    private static final String VARIANT_PARAM = "variant";

    /** The Range-header parameter name. */
    private static final String RANGE_PARAM = "rangeHeader";

    /** The If-None-Match-header parameter name. */
    private static final String IF_NONE_MATCH_PARAM = "ifNoneMatch";

    /** The shared serving helper's name. */
    private static final String SERVE_METHOD = "serve";

    /** The file-metadata parameter name of the shared helpers. */
    private static final String METADATA_PARAM = "metadata";

    /** The helper building the common headers of a whole-object download. */
    private static final String WHOLE_HEADERS_METHOD = "downloadHeaders";

    /** The helper building the common headers of a partial download. */
    private static final String PARTIAL_HEADERS_METHOD = "partialDownloadHeaders";

    /** The not-found supplier every lookup ends on. */
    private static final String NOT_FOUND = ".orElseThrow(() -> new $T($T.NOT_FOUND))";

    /** The lookup of a read by purpose that finds no file: absent, not null, so it can answer 204. */
    private static final String ABSENT = ".orElse(null)";

    /** Hands the resolved file to the shared serving helper. */
    private static final String SERVE_STATEMENT = "return $N(metadata, $N, $N)";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates the read-endpoint builder.
     *
     * @param config the attachment's storage and naming configuration.
     * @param shape  the attachment's shape.
     */
    FileReadEndpoints(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Adds the read endpoints and their helpers to the controller.
     *
     * @param builder the controller being generated.
     */
    void appendTo(final TypeSpec.Builder builder) {

        builder.addMethod(download());

        if (shape.single()) {

            builder.addMethod(current());
        }

        if (shape.derived()) {

            builder.addMethod(variant());
        }
        builder.addMethod(serve())
            .addMethod(
                headersMethod(WHOLE_HEADERS_METHOD, CodeBlock.of("$T.ok()", SpringFileClassNames.RESPONSE_ENTITY)))
            .addMethod(headersMethod(PARTIAL_HEADERS_METHOD, CodeBlock.of("$T.status($T.PARTIAL_CONTENT)",
                SpringFileClassNames.RESPONSE_ENTITY, SpringFileClassNames.HTTP_STATUS)));
    }

    private MethodSpec download() {

        return readEndpoint("download", "/{" + FILE_ID_PARAM + "}")
            .addParameter(ParameterSpec.builder(TypeName.get(UUID.class), FILE_ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .addParameters(conditionalHeaders())
            .addStatement("final $T metadata = $N.findByOwnerIdAndId($N, $N)" + NOT_FOUND, config.fileEntityType(),
                REPO_FIELD, ID_PARAM, FILE_ID_PARAM, SpringFileClassNames.RESPONSE_STATUS_EXCEPTION,
                SpringFileClassNames.HTTP_STATUS)
            .addStatement(SERVE_STATEMENT, SERVE_METHOD, RANGE_PARAM, IF_NONE_MATCH_PARAM)
            .build();
    }

    // The read goes through the owner's current upload, which names exactly one row of an attachment
    // holding one file: an upload still being written, or one being replaced, is never answered. A record that
    // holds no file answers 204 No Content (RFC 9110 15.3.5: the request succeeded and there is nothing to send),
    // so a client drawing a list of records, some without a picture, gets no failed request to log for each of
    // them; a file asked for by its own identifier is still a 404 when it is not there.
    private MethodSpec current() {

        return readEndpoint("current", "/current").addParameters(conditionalHeaders())
            .addStatement("final $T metadata = $N.$N($N).stream().findFirst()" + ABSENT, config.fileEntityType(),
                REPO_FIELD, shape.listingMethod(), ID_PARAM)
            .addCode(noContentWhenAbsent())
            .addStatement(SERVE_STATEMENT, SERVE_METHOD, RANGE_PARAM, IF_NONE_MATCH_PARAM)
            .build();
    }

    // 204 says the record exists and holds no file: an open entity's record is read once, only here, so an owner
    // that does not exist is the 404 of its own service and the common read costs nothing more.
    private CodeBlock noContentWhenAbsent() {

        final CodeBlock.Builder absent = CodeBlock.builder().beginControlFlow("if (metadata == null)");

        if (config.rows().probe() != null) {

            absent.addStatement("$N.findById($N)", FileOwnershipGate.SERVICE_FIELD, ID_PARAM);
        }
        return absent.addStatement("return $T.noContent().build()", SpringFileClassNames.RESPONSE_ENTITY)
            .endControlFlow()
            .build();
    }

    // A derived file's name is its variant. An owner holds a handful of derived files — those of its current
    // upload — so they are read through the listing rather than a query of their own.
    private MethodSpec variant() {

        return readEndpoint(VARIANT_PARAM, "/variants/{" + VARIANT_PARAM + "}")
            .addParameter(FileVariantParameter.of(SpringFileClassNames.PATH_VARIABLE, VARIANT_PARAM, shape.variants()))
            .addParameters(conditionalHeaders())
            // A name the entity does not declare is an unknown address: 404, never the 204 of a record without a file.
            .addCode(FileVariantParameter.refuseUndeclared(VARIANT_PARAM, shape.variants(),
                CodeBlock.of("throw new $T($T.NOT_FOUND)", SpringFileClassNames.RESPONSE_STATUS_EXCEPTION,
                    SpringFileClassNames.HTTP_STATUS)))
            .addStatement("final $T metadata = $N.$N($N).stream()\n"
                + "    .filter(row -> row.getFilename().equals($N))\n    .findFirst()"
                + ABSENT, config.fileEntityType(), REPO_FIELD, shape.listingMethod(), ID_PARAM, VARIANT_PARAM)
            .addCode(noContentWhenAbsent())
            .addStatement(SERVE_STATEMENT, SERVE_METHOD, RANGE_PARAM, IF_NONE_MATCH_PARAM)
            .build();
    }

    private MethodSpec.Builder readEndpoint(final String name, final String path) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringFileClassNames.GET_MAPPING).addMember(VALUE, "$S", path).build())
            .returns(responseType())
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build());
    }

    private static List<ParameterSpec> conditionalHeaders() {

        return List.of(optionalHeader(RANGE_PARAM, "Range"), optionalHeader(IF_NONE_MATCH_PARAM, "If-None-Match"));
    }

    private static ParameterSpec optionalHeader(final String name, final String header) {

        return ParameterSpec.builder(TypeName.get(String.class), name)
            .addAnnotation(AnnotationSpec.builder(SpringFileClassNames.REQUEST_HEADER)
                .addMember(VALUE, "$S", header)
                .addMember(REQUIRED, "false")
                .build())
            .build();
    }

    private MethodSpec serve() {

        return MethodSpec.methodBuilder(SERVE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(responseType())
            .addParameter(config.fileEntityType(), METADATA_PARAM)
            .addParameter(String.class, RANGE_PARAM)
            .addParameter(String.class, IF_NONE_MATCH_PARAM)
            .beginControlFlow("if ($T.matches($N, metadata.getId()))", SpringFileClassNames.FILE_ENTITY_TAGS,
                IF_NONE_MATCH_PARAM)
            .addStatement(
                "return $T.status($T.NOT_MODIFIED).eTag($T.of(metadata.getId()))"
                    + ".cacheControl($T.revalidated()).build()",
                SpringFileClassNames.RESPONSE_ENTITY, SpringFileClassNames.HTTP_STATUS,
                SpringFileClassNames.FILE_ENTITY_TAGS, SpringFileClassNames.FILE_ENTITY_TAGS)
            .endControlFlow()
            .addStatement("final $T ref = new $T($N, metadata.getStorageKey())", SpringFileClassNames.FILE_REF,
                SpringFileClassNames.FILE_REF, BUCKET_FIELD)
            .addCode(rangeBlock())
            .build();
    }

    private static CodeBlock rangeBlock() {

        return CodeBlock.builder()
            .addStatement("final $T range", SpringFileClassNames.BYTE_RANGE)
            .beginControlFlow(TRY_CLAUSE)
            .addStatement("range = $T.resolve($N, metadata.getSize())", SpringFileClassNames.RANGE_REQUEST_SUPPORT,
                RANGE_PARAM)
            .nextControlFlow(CATCH_CLAUSE, SpringFileClassNames.RANGE_UNSATISFIABLE)
            .addStatement(
                "return $T.status($T.REQUESTED_RANGE_NOT_SATISFIABLE)"
                    + ".header($T.CONTENT_RANGE, $T.unsatisfiedContentRange(exception.getTotalLength())).build()",
                SpringFileClassNames.RESPONSE_ENTITY, SpringFileClassNames.HTTP_STATUS,
                SpringFileClassNames.HTTP_HEADERS, SpringFileClassNames.RANGE_REQUEST_SUPPORT)
            .endControlFlow()
            .beginControlFlow("if (range == null)")
            .addStatement("final $T whole = $N.retrieve(ref)", SpringFileClassNames.FILE_CONTENT, PORT_FIELD)
            .addStatement(
                "return $N(metadata).header($T.CONTENT_LENGTH, $T.valueOf(metadata.getSize()))"
                    + ".body(new $T(whole.content()))",
                WHOLE_HEADERS_METHOD, SpringFileClassNames.HTTP_HEADERS, String.class,
                SpringFileClassNames.INPUT_STREAM_RESOURCE)
            .endControlFlow()
            .addStatement("final $T part = $N.retrieve(ref, range)", SpringFileClassNames.FILE_CONTENT, PORT_FIELD)
            .addStatement(
                "return $N(metadata).header($T.CONTENT_RANGE, $T.contentRange(range, metadata.getSize()))"
                    + ".header($T.CONTENT_LENGTH, $T.valueOf(range.length()))"
                    + ".body(new $T(part.content()))",
                PARTIAL_HEADERS_METHOD, SpringFileClassNames.HTTP_HEADERS, SpringFileClassNames.RANGE_REQUEST_SUPPORT,
                SpringFileClassNames.HTTP_HEADERS, String.class, SpringFileClassNames.INPUT_STREAM_RESOURCE)
            .build();
    }

    private CodeBlock dispositionArgument() {

        return switch (config.disposition()) {

            case INLINE
                -> CodeBlock.of("$T.inline(metadata.getFilename())", SpringFileClassNames.CONTENT_DISPOSITION_SUPPORT);
            case ATTACHMENT -> CodeBlock.of("$T.attachment(metadata.getFilename())",
                SpringFileClassNames.CONTENT_DISPOSITION_SUPPORT);
            case AUTO -> CodeBlock.of("$T.header(metadata.getContentType(), metadata.getFilename())",
                SpringFileClassNames.CONTENT_DISPOSITION_SUPPORT);
        };
    }

    // Every download names the stored file it serves, so a client can revalidate what it holds; the
    // file never changes, so the tag is its identifier.
    private MethodSpec headersMethod(final String name, final CodeBlock starter) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PRIVATE)
            .returns(SpringFileClassNames.RESPONSE_ENTITY_BODY_BUILDER)
            .addParameter(config.fileEntityType(), METADATA_PARAM)
            .addStatement(
                "return $L.header($T.CONTENT_DISPOSITION, $L)"
                    + ".header($T.ACCEPT_RANGES, $T.BYTES_UNIT)"
                    + ".eTag($T.of(metadata.getId()))"
                    + ".cacheControl($T.revalidated())"
                    + ".contentType($T.parseMediaType(metadata.getContentType()))",
                starter, SpringFileClassNames.HTTP_HEADERS, dispositionArgument(), SpringFileClassNames.HTTP_HEADERS,
                SpringFileClassNames.RANGE_REQUEST_SUPPORT, SpringFileClassNames.FILE_ENTITY_TAGS,
                SpringFileClassNames.FILE_ENTITY_TAGS, SpringFileClassNames.MEDIA_TYPE)
            .build();
    }

    private static ParameterizedTypeName responseType() {

        return ParameterizedTypeName.get(SpringFileClassNames.RESPONSE_ENTITY,
            WildcardTypeName.subtypeOf(Object.class));
    }
}
