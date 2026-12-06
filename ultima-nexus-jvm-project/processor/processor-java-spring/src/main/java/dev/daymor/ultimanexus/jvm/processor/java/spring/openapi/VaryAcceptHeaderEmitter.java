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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.OperationKind;

/**
 * Emits a Swagger {@code @Header(name="Vary")} entry that documents
 * the {@code Vary: Accept} response header required when an
 * operation negotiates its representation by media type (RFC 9110
 * §12.5.5).
 *
 * <p>
 * When the application uses
 * {@link ApiInfoConfig.Metadata#STRATEGY_MEDIA_TYPE MEDIA_TYPE}
 * versioning, the API version travels as a parameter on the
 * {@code Accept} header (for example
 * {@code application/vnd.<vendor>+json;version=2}). Without
 * {@code Vary: Accept} on the response, downstream caches (CDNs,
 * browser caches, reverse-proxies) cache the first version they
 * observe and serve it to clients asking for a different version —
 * silent cache-poisoning at the API edge.
 * </p>
 *
 * <p>
 * Only emitted on read operations (GET / count / aggregate) of an
 * entity that opts in to a non-baseline version. Write operations
 * are not cacheable in the conventional sense and the framework
 * already emits {@code Cache-Control: no-store} on every write
 * response.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiInfoConfig.Metadata#STRATEGY_MEDIA_TYPE
 * @since  0.9.0
 */
@Internal
public final class VaryAcceptHeaderEmitter {

    /** RFC 9110 §12.5.5 response header name. */
    public static final String VARY_HEADER = "Vary";

    /** Value the framework asserts in the {@code Vary} header. */
    public static final String ACCEPT_TOKEN = "Accept";

    /** {@code @Header.name} attribute. */
    private static final String NAME = "name";

    /** {@code @Header.description} attribute. */
    private static final String DESCRIPTION = "description";

    /** {@code @Header.schema} attribute. */
    private static final String SCHEMA = "schema";

    /** {@code @Schema.type} attribute. */
    private static final String TYPE = "type";

    /** {@code @Schema.example} attribute. */
    private static final String EXAMPLE = "example";

    /** Description text for the {@code Vary} header entry. */
    private static final String VARY_DESCRIPTION = "RFC 9110 §12.5.5. The application's MEDIA_TYPE versioning "
        + "strategy negotiates the response representation by Accept header; downstream caches MUST key on Accept "
        + "to avoid serving a version different from what the client requested.";

    private VaryAcceptHeaderEmitter() {

        // Not instantiable
    }

    /**
     * Returns the {@code @Header(name="Vary", ...)} annotation
     * spec for the given operation when the application uses
     * {@code MEDIA_TYPE} versioning, the entity opts in to a
     * non-baseline version, and the operation is a read (cacheable)
     * operation; returns {@code null} otherwise.
     *
     * @param  apiMeta the resolved per-entity API metadata.
     * @param  apiInfo the resolved application-wide API info,
     *                 supplying the versioning strategy.
     * @param  kind    the operation kind.
     * @return         the {@code @Header} annotation, or
     *                 {@code null} when no {@code Vary} entry
     *                 applies.
     */
    public static @Nullable
        AnnotationSpec build(final ApiMetaConfig apiMeta, final ApiInfoConfig apiInfo, final OperationKind kind) {

        if (!shouldEmit(apiMeta, apiInfo, kind)) {

            return null;
        }
        final AnnotationSpec schema = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA)
            .addMember(TYPE, "$S", "string")
            .addMember(EXAMPLE, "$S", ACCEPT_TOKEN)
            .build();
        return AnnotationSpec.builder(SpringOpenApiClassNames.HEADER)
            .addMember(NAME, "$S", VARY_HEADER)
            .addMember(DESCRIPTION, "$S", VARY_DESCRIPTION)
            .addMember(SCHEMA, "$L", schema)
            .build();
    }

    private static
        boolean shouldEmit(final ApiMetaConfig apiMeta, final ApiInfoConfig apiInfo, final OperationKind kind) {

        if (!apiMeta.enabled() || !apiMeta.versioning().isVersioned() || kind.isWrite()) {

            return false;
        }
        return ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE.equals(apiInfo.metadata().versioningStrategy());
    }
}
