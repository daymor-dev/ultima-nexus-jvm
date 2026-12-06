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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

/**
 * Builds the Swagger {@code @Header} entries that surface the RFC
 * 9745 {@code Deprecation}, RFC 8594 {@code Sunset}, and RFC 8288
 * {@code Link} response headers in the generated OpenAPI spec
 * whenever the entity carries {@code @ApiMeta(deprecated = true)}.
 *
 * <p>
 * This class emits only the spec entries, which make the contract
 * visible to clients; the actual response headers are written at
 * runtime by the deprecation interceptor and filter. Spec and wire emissions both source from the same
 * {@link ApiMetaConfig.Deprecation} so they cannot drift.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig.Deprecation
 * @see    ApiResponsesEmitter
 * @since  0.9.0
 */
@Internal
public final class DeprecationHeadersEmitter {

    /** RFC 9745 {@code Deprecation} header name. */
    private static final String DEPRECATION_HEADER = "Deprecation";

    /** RFC 8594 {@code Sunset} header name. */
    private static final String SUNSET_HEADER = "Sunset";

    /** RFC 8288 {@code Link} header name. */
    private static final String LINK_HEADER = "Link";

    /** {@code @Header.name} attribute. */
    private static final String NAME = "name";

    /** {@code @Header.description} attribute. */
    private static final String DESCRIPTION = "description";

    private DeprecationHeadersEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @Header} annotation list for the supplied
     * deprecation block. Returns an empty list when the block is
     * {@link ApiMetaConfig.Deprecation#NONE} or has every field
     * empty / {@code false} — callers can safely skip header
     * emission in that case.
     *
     * @param  deprecation the resolved deprecation block.
     * @return             the header annotation specs (possibly
     *                     empty, never {@code null}).
     */
    public static List<AnnotationSpec> build(final ApiMetaConfig.Deprecation deprecation) {

        final List<AnnotationSpec> headers = new ArrayList<>(3);

        if (!deprecation.deprecated()) {

            return headers;
        }

        if (!deprecation.deprecatedSince().isEmpty()) {

            headers.add(headerAnnotation(DEPRECATION_HEADER,
                "RFC 9745 deprecation marker for this operation (value: " + deprecation.deprecatedSince() + ')'));
        }

        if (!deprecation.sunsetAt().isEmpty()) {

            headers.add(headerAnnotation(SUNSET_HEADER,
                "RFC 8594 sunset date for this operation (value: " + deprecation.sunsetAt() + ')'));
        }

        if (!deprecation.replacedBy().isEmpty()) {

            headers.add(headerAnnotation(LINK_HEADER,
                "RFC 8288 successor-version link (value: <"
                    + deprecation.replacedBy()
                    + ">; rel=\"successor-version\")"));
        }
        return headers;
    }

    private static AnnotationSpec headerAnnotation(final String name, final String description) {

        return AnnotationSpec.builder(SpringOpenApiClassNames.HEADER)
            .addMember(NAME, "$S", name)
            .addMember(DESCRIPTION, "$S", description)
            .build();
    }
}
