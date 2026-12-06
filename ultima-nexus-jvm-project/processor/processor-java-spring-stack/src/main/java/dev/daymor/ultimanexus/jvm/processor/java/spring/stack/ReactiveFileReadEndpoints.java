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

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileOwnershipGate;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileVariantParameter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;

/**
 * Adds the read endpoints of a non-blocking attachment controller: a file by its id, the one file of
 * an attachment holding one, and a derived file by its name.
 *
 * <p>
 * The reactive peer of the blocking read endpoints. Every read resolves its address to one stored file
 * and serves it the same way: an {@code ETag} naming that file, {@code 304 Not Modified} when the caller
 * already holds it — decided before the store is touched — and byte ranges for a partial read.
 * </p>
 *
 * {@snippet :
 *
 * new ReactiveFileReadEndpoints(config, shape).appendTo(controller);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileSubResourceControllerGenerator
 * @since  0.9.0
 */
final class ReactiveFileReadEndpoints {

    /** The generated helper reading the files of the owner's current upload. */
    static final String CURRENT_ROWS = "currentRows";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The {@code required} annotation member of an optional header. */
    private static final String REQUIRED = "required";

    /** The port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The template field name. */
    private static final String TEMPLATE_FIELD = "template";

    /** The bucket-constant field name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The owner-id path variable name. */
    private static final String ID_PARAM = "id";

    /** The file-id path variable name. */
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
    private static final String ROW_PARAM = "row";

    /** The helper building the common headers of a whole-object download. */
    private static final String WHOLE_HEADERS_METHOD = "downloadHeaders";

    /** The helper building the common headers of a partial download. */
    private static final String PARTIAL_HEADERS_METHOD = "partialDownloadHeaders";

    /** The owner-id metadata column name. */
    private static final String OWNER_ID_COLUMN = "owner_id";

    /** A criteria on the owner column and one more. */
    private static final String OWNER_AND = "$T.where($S).is($N).and($S).is($N)";

    /** Ends a lookup: a missing file is a 404, a found one is served. */
    private static final String SERVE_FOUND
        = "\n    .switchIfEmpty($T.error(new $T($T.NOT_FOUND)))\n" + "    .flatMap(row -> $N(row, $N, $N))";

    /** The start of the statement of every read. */
    private static final String RETURN_FOUND = "return $L";

    /** Ends a read by purpose: no file is a 204 No Content, a found one is served. */
    private static final String SERVE_OR_NO_CONTENT
        = "\n    .flatMap(row -> $N(row, $N, $N))\n    .switchIfEmpty($T.just($T.noContent().build()))";

    /**
     * Ends a read by purpose of an open entity: no file is a 204 only when the record exists, and the record is read
     * only then, so the common read costs nothing more; an owner that does not exist is the entity's not-found.
     */
    private static final String SERVE_OR_PROBE = "\n    .flatMap(row -> $N(row, $N, $N))\n"
        + "    .switchIfEmpty($T.defer(() -> $T.toFlux($N.findById($N)).next()\n"
        + "        .switchIfEmpty($T.error(() -> new $T($T.class, $N)))\n"
        + "        .thenReturn($T.noContent().build())))";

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
    ReactiveFileReadEndpoints(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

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

        if (shape.readsCurrent()) {

            builder.addMethod(currentRows());
        }

        if (shape.single()) {

            builder.addMethod(current());
        }

        if (shape.derived()) {

            builder.addMethod(variant());
        }
        builder.addMethod(serve())
            .addMethod(
                headersMethod(WHOLE_HEADERS_METHOD, CodeBlock.of("$T.ok()", ReactiveFileClassNames.RESPONSE_ENTITY)))
            .addMethod(headersMethod(PARTIAL_HEADERS_METHOD, CodeBlock.of("$T.status($T.PARTIAL_CONTENT)",
                ReactiveFileClassNames.RESPONSE_ENTITY, ReactiveFileClassNames.HTTP_STATUS)));
    }

    private MethodSpec download() {

        return readEndpoint("download", "/{" + FILE_ID_PARAM + "}")
            .addParameter(ParameterSpec.builder(TypeName.get(UUID.class), FILE_ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addParameters(conditionalHeaders())
            .addCode(lookup(CodeBlock.of(OWNER_AND, ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN, ID_PARAM, "id",
                FILE_ID_PARAM)))
            .build();
    }

    // The read goes through the owner's current upload, which names exactly one row of an attachment
    // holding one file: an upload still being written, or one being replaced, is never answered.
    private MethodSpec current() {

        return readEndpoint("current", "/current").addParameters(conditionalHeaders())
            .addCode(served(CodeBlock.of("$N($N).next()", CURRENT_ROWS, ID_PARAM), true))
            .build();
    }

    // One statement joins the current-upload table, so a read never pairs one upload's pointer with another
    // upload's rows. Mapped by the template's converter, as its own reads are.
    private MethodSpec currentRows() {

        return MethodSpec.methodBuilder(CURRENT_ROWS)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.FLUX, config.fileEntityType()))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(
                "return $N.getDatabaseClient().sql($S).bind($S, $N)\n"
                    + "    .map((row, metadata) -> $N.getConverter().read($T.class, row, metadata))\n    .all()",
                TEMPLATE_FIELD, CurrentUploadQueries.of(config, shape).currentRowsSql(), "ownerId", ID_PARAM,
                TEMPLATE_FIELD, config.fileEntityType())
            .build();
    }

    // A derived file's name is its variant.
    private MethodSpec variant() {

        return readEndpoint(VARIANT_PARAM, "/variants/{" + VARIANT_PARAM + "}")
            .addParameter(
                FileVariantParameter.of(ReactiveFileClassNames.PATH_VARIABLE, VARIANT_PARAM, shape.variants()))
            .addParameters(conditionalHeaders())
            // A name the entity does not declare is an unknown address: 404, never the 204 of a record without a file.
            .addCode(FileVariantParameter.refuseUndeclared(VARIANT_PARAM, shape.variants(),
                CodeBlock.of("return $T.error(new $T($T.NOT_FOUND))", ReactorClassNames.MONO,
                    ReactiveFileClassNames.RESPONSE_STATUS_EXCEPTION, ReactiveFileClassNames.HTTP_STATUS)))
            .addCode(served(CodeBlock.of("$N($N).filter(row -> row.getFilename().equals($N)).next()", CURRENT_ROWS,
                ID_PARAM, VARIANT_PARAM), true))
            .build();
    }

    // A read by purpose of a record that holds no file answers 204 No Content (RFC 9110 15.3.5), so a client drawing
    // a list of records, some without a picture, gets no failed request to log for each of them; a file asked for by
    // its own identifier stays a 404.
    private CodeBlock served(final CodeBlock found, final boolean noContentWhenAbsent) {

        if (noContentWhenAbsent && config.rows().probe() != null) {

            return CodeBlock.builder()
                .addStatement(RETURN_FOUND + SERVE_OR_PROBE, found, SERVE_METHOD, RANGE_PARAM, IF_NONE_MATCH_PARAM,
                    ReactorClassNames.MONO, ReactorClassNames.REACTOR_FLOW, FileOwnershipGate.SERVICE_FIELD, ID_PARAM,
                    ReactorClassNames.MONO, SpringFileClassNames.NOT_FOUND_EXCEPTION, config.rows().probe().model(),
                    ID_PARAM, ReactiveFileClassNames.RESPONSE_ENTITY)
                .build();
        }

        if (noContentWhenAbsent) {

            return CodeBlock.builder()
                .addStatement(RETURN_FOUND + SERVE_OR_NO_CONTENT, found, SERVE_METHOD, RANGE_PARAM, IF_NONE_MATCH_PARAM,
                    ReactorClassNames.MONO, ReactiveFileClassNames.RESPONSE_ENTITY)
                .build();
        }
        return CodeBlock.builder()
            .addStatement(RETURN_FOUND + SERVE_FOUND, found, ReactorClassNames.MONO,
                ReactiveFileClassNames.RESPONSE_STATUS_EXCEPTION, ReactiveFileClassNames.HTTP_STATUS, SERVE_METHOD,
                RANGE_PARAM, IF_NONE_MATCH_PARAM)
            .build();
    }

    // Limited to one row, so an address that could match several never fails the read: selectOne
    // refuses a second row rather than picking one.
    private CodeBlock lookup(final CodeBlock criteria) {

        return served(CodeBlock.of("$N.selectOne($T.query($L).limit(1), $T.class)", TEMPLATE_FIELD,
            ReactiveFileClassNames.QUERY, criteria, config.fileEntityType()), false);
    }

    private MethodSpec.Builder readEndpoint(final String name, final String path) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(ReactiveFileClassNames.GET_MAPPING).addMember(VALUE, "$S", path).build())
            .returns(downloadType())
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build());
    }

    private static List<ParameterSpec> conditionalHeaders() {

        return List.of(optionalHeader(RANGE_PARAM, "Range"), optionalHeader(IF_NONE_MATCH_PARAM, "If-None-Match"));
    }

    private static ParameterSpec optionalHeader(final String name, final String header) {

        return ParameterSpec.builder(TypeName.get(String.class), name)
            .addAnnotation(AnnotationSpec.builder(ReactiveFileClassNames.REQUEST_HEADER)
                .addMember(VALUE, "$S", header)
                .addMember(REQUIRED, "false")
                .build())
            .build();
    }

    private MethodSpec serve() {

        return MethodSpec.methodBuilder(SERVE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(downloadType())
            .addParameter(config.fileEntityType(), ROW_PARAM)
            .addParameter(String.class, RANGE_PARAM)
            .addParameter(String.class, IF_NONE_MATCH_PARAM)
            .beginControlFlow("if ($T.matches($N, row.getId()))", ReactiveFileClassNames.FILE_ENTITY_TAGS,
                IF_NONE_MATCH_PARAM)
            .addStatement(
                "return $T.just($T.status($T.NOT_MODIFIED).eTag($T.of(row.getId())).cacheControl($T.revalidated())"
                    + ".build())",
                ReactorClassNames.MONO, ReactiveFileClassNames.RESPONSE_ENTITY, ReactiveFileClassNames.HTTP_STATUS,
                ReactiveFileClassNames.FILE_ENTITY_TAGS, ReactiveFileClassNames.FILE_ENTITY_TAGS)
            .endControlFlow()
            .addCode(serveBody())
            .build();
    }

    private static CodeBlock serveBody() {

        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T range", ReactiveFileClassNames.BYTE_RANGE);
        code.beginControlFlow("try")
            .addStatement("range = $T.resolve($N, row.getSize())", ReactiveFileClassNames.RANGE_REQUEST_SUPPORT,
                RANGE_PARAM)
            .nextControlFlow("catch (final $T exception)", ReactiveFileClassNames.RANGE_UNSATISFIABLE)
            .addStatement(
                "return $T.just($T.status($T.REQUESTED_RANGE_NOT_SATISFIABLE)"
                    + ".header($T.CONTENT_RANGE, $T.unsatisfiedContentRange(exception.getTotalLength())).build())",
                ReactorClassNames.MONO, ReactiveFileClassNames.RESPONSE_ENTITY, ReactiveFileClassNames.HTTP_STATUS,
                ReactiveFileClassNames.HTTP_HEADERS, ReactiveFileClassNames.RANGE_REQUEST_SUPPORT)
            .endControlFlow();
        code.addStatement(
            "final $T<$T> source = range == null ? $N.retrieve(new $T($N, row.getStorageKey())) "
                + ": $N.retrieve(new $T($N, row.getStorageKey()), range)",
            ReactiveFileClassNames.FLOW_PUBLISHER, ReactiveFileClassNames.REACTIVE_FILE_CONTENT, PORT_FIELD,
            ReactiveFileClassNames.FILE_REF, BUCKET_FIELD, PORT_FIELD, ReactiveFileClassNames.FILE_REF, BUCKET_FIELD);
        code.add("return $T.$N(source).next()\n", ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX);
        code.add("    .map(content -> {\n");
        code.addStatement("        final $T factory = new $T()", ReactiveFileClassNames.DEFAULT_DATA_BUFFER_FACTORY,
            ReactiveFileClassNames.DEFAULT_DATA_BUFFER_FACTORY);
        code.addStatement("        final $T<$T> body = $T.$N(content.content()).map(factory::wrap)",
            ReactorClassNames.FLUX, ReactiveFileClassNames.DATA_BUFFER, ReactorClassNames.REACTOR_FLOW,
            ReactorClassNames.TO_FLUX);
        code.add("        if (range == null) {\n");
        code.addStatement("            return $N(row).header($T.CONTENT_LENGTH, $T.valueOf(row.getSize())).body(body)",
            WHOLE_HEADERS_METHOD, ReactiveFileClassNames.HTTP_HEADERS, String.class);
        code.add("        }\n");
        code.addStatement(
            "        return $N(row).header($T.CONTENT_RANGE, $T.contentRange(range, row.getSize()))"
                + ".header($T.CONTENT_LENGTH, $T.valueOf(range.length())).body(body)",
            PARTIAL_HEADERS_METHOD, ReactiveFileClassNames.HTTP_HEADERS, ReactiveFileClassNames.RANGE_REQUEST_SUPPORT,
            ReactiveFileClassNames.HTTP_HEADERS, String.class);
        code.addStatement("    })");

        return code.build();
    }

    private CodeBlock dispositionArgument() {

        return switch (config.disposition()) {

            case INLINE
                -> CodeBlock.of("$T.inline(row.getFilename())", ReactiveFileClassNames.CONTENT_DISPOSITION_SUPPORT);
            case ATTACHMENT
                -> CodeBlock.of("$T.attachment(row.getFilename())", ReactiveFileClassNames.CONTENT_DISPOSITION_SUPPORT);
            case AUTO -> CodeBlock.of("$T.header(row.getContentType(), row.getFilename())",
                ReactiveFileClassNames.CONTENT_DISPOSITION_SUPPORT);
        };
    }

    // Every download names the stored file it serves, so a client can revalidate what it holds; the
    // file never changes, so the tag is its identifier.
    private MethodSpec headersMethod(final String name, final CodeBlock starter) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveFileClassNames.RESPONSE_ENTITY.nestedClass("BodyBuilder"))
            .addParameter(config.fileEntityType(), ROW_PARAM)
            .addStatement(
                "return $L.header($T.CONTENT_DISPOSITION, $L)"
                    + ".header($T.ACCEPT_RANGES, $T.BYTES_UNIT)"
                    + ".eTag($T.of(row.getId()))"
                    + ".cacheControl($T.revalidated())"
                    + ".contentType($T.parseMediaType(row.getContentType()))",
                starter, ReactiveFileClassNames.HTTP_HEADERS, dispositionArgument(),
                ReactiveFileClassNames.HTTP_HEADERS, ReactiveFileClassNames.RANGE_REQUEST_SUPPORT,
                ReactiveFileClassNames.FILE_ENTITY_TAGS, ReactiveFileClassNames.FILE_ENTITY_TAGS,
                ReactiveFileClassNames.MEDIA_TYPE)
            .build();
    }

    private static ParameterizedTypeName downloadType() {

        return ReactiveAttachmentTypes.monoOf(ParameterizedTypeName.get(ReactiveFileClassNames.RESPONSE_ENTITY,
            ParameterizedTypeName.get(ReactorClassNames.FLUX, ReactiveFileClassNames.DATA_BUFFER)));
    }
}
