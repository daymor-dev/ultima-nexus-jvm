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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Builds a method-level Swagger
 * {@code io.swagger.v3.oas.annotations.parameters.RequestBody}
 * carrying a three-entry {@code @Content[]} matrix for the
 * generated {@code patchById} method.
 *
 * <p>
 * The framework's {@code patchById} accepts three distinct request
 * shapes selected by the {@code Content-Type} request header:
 * </p>
 * <ol>
 * <li>{@code application/json-patch+json} — RFC 6902 JSON Patch
 * (an array of {@code {op,path,value}} operations).</li>
 * <li>{@code application/merge-patch+json} — RFC 7396 JSON Merge
 * Patch (a partial object overlaid on the existing resource;
 * {@code null} members instruct the server to remove the matching
 * members on the target).</li>
 * <li>{@code application/json} — the framework's typed
 * {@code <Entity>PatchRequest} record (a partial object built from
 * the entity's writable fields).</li>
 * </ol>
 *
 * <p>
 * Without this emitter springdoc derives the body schema from the
 * underlying {@code byte[]} parameter and clients see
 * {@code "type": "string", "format": "binary"} — useless for code
 * generators and Swagger UI alike. The matrix makes the actual
 * negotiation contract visible.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ControllerOpenApiWeave
 * @since  0.9.0
 */
@Internal
public final class PatchRequestBodyEmitter {

    /** RFC 6902 JSON Patch media type. */
    public static final String JSON_PATCH_MEDIA_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    public static final String MERGE_PATCH_MEDIA_TYPE = "application/merge-patch+json";

    /** Framework typed {@code <Entity>PatchRequest} media type. */
    public static final String JSON_MEDIA_TYPE = "application/json";

    /** Fully-qualified class name of the Swagger {@code @RequestBody} parameters annotation. */
    private static final ClassName REQUEST_BODY
        = ClassName.get("io.swagger.v3.oas.annotations.parameters", "RequestBody");

    /** {@code @RequestBody.description} member name. */
    private static final String DESCRIPTION = "description";

    /** {@code @RequestBody.required} member name. */
    private static final String REQUIRED = "required";

    /** {@code @RequestBody.content} member name. */
    private static final String CONTENT = "content";

    /** {@code @Content.mediaType} member name. */
    private static final String MEDIA_TYPE = "mediaType";

    /** {@code @Content.schema} member name. */
    private static final String SCHEMA = "schema";

    /** {@code @Content.array} member name (RFC 6902 emits a top-level array of operations). */
    private static final String ARRAY = "array";

    /** {@code @Schema.type} member name. */
    private static final String TYPE = "type";

    /** {@code @Schema.implementation} member name. */
    private static final String IMPLEMENTATION = "implementation";

    /** Schema {@code type=object} value. */
    private static final String TYPE_OBJECT = "object";

    /** Description text for the JSON-Patch content entry (RFC 6902). */
    private static final String JSON_PATCH_DESCRIPTION = "RFC 6902 JSON Patch document — an array of "
        + "{op, path, value} operations applied in order. Use when the client needs explicit semantics for "
        + "add/remove/replace/move/copy/test on individual paths.";

    /** Description text for the JSON-Patch element schema. */
    private static final String JSON_PATCH_OP_DESCRIPTION = "RFC 6902 operation: {op, path, value | from} "
        + "where op is one of add, remove, replace, move, copy, test.";

    /** Description text for the Merge-Patch content entry (RFC 7396). */
    private static final String MERGE_PATCH_DESCRIPTION = "RFC 7396 JSON Merge Patch — a partial object "
        + "overlaid on the target resource. Null members in the patch instruct the server to remove the matching "
        + "members on the target.";

    /** Description text for the framework typed PatchRequest entry. */
    private static final String TYPED_PATCH_DESCRIPTION = "Framework typed PatchRequest record — a partial "
        + "object built from the entity's writable fields. Strongly typed; null members are treated as 'leave "
        + "unchanged' (use Merge Patch when null-means-remove semantics are needed).";

    /** Description text for the {@code @RequestBody} itself, above the content matrix. */
    private static final String BODY_DESCRIPTION = "Patch document. Select the shape via the Content-Type "
        + "request header: application/json-patch+json (RFC 6902), application/merge-patch+json (RFC 7396), "
        + "or application/json for the framework's typed PatchRequest.";

    private PatchRequestBodyEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @RequestBody} annotation carrying the three
     * content-type matrix entries.
     *
     * @param  patchRequestType the JavaPoet {@link ClassName} of the
     *                          generated typed
     *                          {@code <Entity>PatchRequest} record.
     * @return                  the assembled annotation spec.
     */
    public static AnnotationSpec build(final ClassName patchRequestType) {

        final CodeBlock matrix = CodeBlock.builder()
            .add("{$L, $L, $L}", jsonPatchContent(), mergePatchContent(), typedPatchContent(patchRequestType))
            .build();
        return AnnotationSpec.builder(REQUEST_BODY)
            .addMember(DESCRIPTION, "$S", BODY_DESCRIPTION)
            .addMember(REQUIRED, "$L", true)
            .addMember(CONTENT, "$L", matrix)
            .build();
    }

    private static AnnotationSpec jsonPatchContent() {

        final AnnotationSpec elementSchema = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember(TYPE, "$S", TYPE_OBJECT)
            .addMember(DESCRIPTION, "$S", JSON_PATCH_OP_DESCRIPTION)
            .build();
        final AnnotationSpec arraySchema = AnnotationSpec.builder(SpringOpenApiClassNames.ARRAY_SCHEMA)
            .addMember(SCHEMA, "$L", elementSchema)
            .build();
        return AnnotationSpec.builder(SpringOpenApiClassNames.CONTENT)
            .addMember(MEDIA_TYPE, "$S", JSON_PATCH_MEDIA_TYPE)
            .addMember(ARRAY, "$L", arraySchema)
            .build();
    }

    private static AnnotationSpec mergePatchContent() {

        final AnnotationSpec schema = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember(TYPE, "$S", TYPE_OBJECT)
            .addMember(DESCRIPTION, "$S", MERGE_PATCH_DESCRIPTION)
            .build();
        return AnnotationSpec.builder(SpringOpenApiClassNames.CONTENT)
            .addMember(MEDIA_TYPE, "$S", MERGE_PATCH_MEDIA_TYPE)
            .addMember(SCHEMA, "$L", schema)
            .build();
    }

    private static AnnotationSpec typedPatchContent(final ClassName patchRequestType) {

        final AnnotationSpec schema = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember(IMPLEMENTATION, "$T.class", patchRequestType)
            .addMember(DESCRIPTION, "$S", TYPED_PATCH_DESCRIPTION)
            .build();
        return AnnotationSpec.builder(SpringOpenApiClassNames.CONTENT)
            .addMember(MEDIA_TYPE, "$S", JSON_MEDIA_TYPE)
            .addMember(SCHEMA, "$L", schema)
            .build();
    }
}
