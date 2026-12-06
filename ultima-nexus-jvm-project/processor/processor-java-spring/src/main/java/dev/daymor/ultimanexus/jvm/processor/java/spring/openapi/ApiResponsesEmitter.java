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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Translates a {@link Set} of vendor-neutral
 * {@link ResponseCode}s into a Swagger
 * {@code @ApiResponses({ @ApiResponse(...), ... })}
 * {@link AnnotationSpec} ready to attach to a generated controller
 * method.
 *
 * <p>
 * Each {@link ResponseCode#schemaName()} is resolved to a JavaPoet
 * {@link ClassName} so the generated import lands in the controller
 * source. Bodyless responses (typically {@code 204 No Content}) are
 * emitted as {@code @ApiResponse(responseCode = "204",
 * description = "...")} with no nested {@code content} — Swagger
 * treats the missing attribute as "no body", which is correct.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ControllerOpenApiWeave
 * @since  0.9.0
 */
@Internal
public final class ApiResponsesEmitter {

    /** {@code @ApiResponse.responseCode} attribute name. */
    private static final String RESPONSE_CODE = "responseCode";

    /** {@code @ApiResponse.description} attribute name. */
    private static final String DESCRIPTION = "description";

    /** {@code @ApiResponse.content} attribute name. */
    private static final String CONTENT = "content";

    /** {@code @ApiResponse.headers} attribute name. */
    private static final String HEADERS = "headers";

    /** {@code @Schema.implementation} attribute name. */
    private static final String IMPLEMENTATION = "implementation";

    /** {@code @ApiResponses.value} attribute name. */
    private static final String VALUE = "value";

    private ApiResponsesEmitter() {

        // Not instantiable
    }

    /**
     * Builds a single {@code @ApiResponses({...})}
     * {@link AnnotationSpec} from the supplied response-code set.
     * Callers must guarantee the set is non-empty; the framework's
     * code-generator never asks the registry for an empty set.
     *
     * @param  codes the response-code set, in ascending HTTP-status
     *               order (typically the
     *               {@link java.util.LinkedHashSet} returned by
     *               {@code DefaultResponseCodeRegistry}).
     * @return       the assembled {@code @ApiResponses({...})}
     *               annotation spec.
     */
    public static AnnotationSpec build(final Set<ResponseCode> codes) {

        return build(codes, List.of());
    }

    /**
     * Builds a single {@code @ApiResponses({...})}
     * {@link AnnotationSpec} from the supplied response-code set,
     * attaching the supplied {@code @Header} entries to every
     * generated {@code @ApiResponse}. Useful when every response
     * must surface RFC 9745 {@code Deprecation} / RFC 8594
     * {@code Sunset} / RFC 8288 {@code Link} headers.
     *
     * @param  codes   the response-code set in ascending order.
     * @param  headers the {@code @Header} annotation specs to
     *                 stamp on every {@code @ApiResponse}; pass an
     *                 empty list when no headers apply.
     * @return         the assembled {@code @ApiResponses({...})}
     *                 annotation spec.
     */
    public static AnnotationSpec build(final Set<ResponseCode> codes, final List<AnnotationSpec> headers) {

        final CodeBlock.Builder valueArray = CodeBlock.builder().add("{");
        boolean first = true;

        for (final ResponseCode code: codes) {

            if (!first) {

                valueArray.add(", ");
            }
            valueArray.add("$L", buildOne(code, headers));
            first = false;
        }
        valueArray.add("}");
        return AnnotationSpec.builder(SpringOpenApiClassNames.API_RESPONSES)
            .addMember(VALUE, valueArray.build())
            .build();
    }

    private static AnnotationSpec buildOne(final ResponseCode code, final List<AnnotationSpec> headers) {

        final AnnotationSpec.Builder responseBuilder = AnnotationSpec.builder(SpringOpenApiClassNames.API_RESPONSE)
            .addMember(RESPONSE_CODE, "$S", String.valueOf(code.status()))
            .addMember(DESCRIPTION, "$S", code.description());

        if (!code.isBodyless()) {

            responseBuilder.addMember(CONTENT, "$L", buildContent(code.schemaName()));
        }

        if (!headers.isEmpty()) {

            responseBuilder.addMember(HEADERS, "$L", buildHeadersArray(headers));
        }
        return responseBuilder.build();
    }

    private static CodeBlock buildHeadersArray(final List<AnnotationSpec> headers) {

        final CodeBlock.Builder array = CodeBlock.builder().add("{");
        boolean first = true;

        for (final AnnotationSpec header: headers) {

            if (!first) {

                array.add(", ");
            }
            array.add("$L", header);
            first = false;
        }
        array.add("}");
        return array.build();
    }

    private static AnnotationSpec buildContent(final String schemaName) {

        final ClassName schemaType = resolveSchemaType(schemaName);
        final AnnotationSpec schemaAnnotation = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember(IMPLEMENTATION, "$T.class", schemaType)
            .build();
        return AnnotationSpec.builder(SpringOpenApiClassNames.CONTENT)
            .addMember("schema", "$L", schemaAnnotation)
            .build();
    }

    private static ClassName resolveSchemaType(final String schemaName) {

        if (ResponseCode.SCHEMA_PROBLEM_DETAIL.equals(schemaName)) {

            return SpringOpenApiClassNames.PROBLEM_DETAIL;
        }

        if (ResponseCode.SCHEMA_BULK_RESULT.equals(schemaName)) {

            return SpringClassNames.BULK_RESULT;
        }
        throw new IllegalArgumentException("unsupported schema token: " + schemaName);
    }
}
