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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads {@code @ApiMeta} off a language-neutral type.
 *
 * <p>
 * Tags keep the order they were written in, because they reach the generated
 * OpenAPI document in that order and a reordered document is a spurious diff.
 * </p>
 *
 * {@snippet :
 *
 * ApiMetaConfig config = SourceApiMetaReader.read(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig
 * @since  0.9.0
 */
public final class SourceApiMetaReader {

    /** The {@code @ApiMeta.summary} attribute name. */
    private static final String SUMMARY_ATTR = "summary";

    /** The {@code @ApiMeta.description} attribute name. */
    private static final String DESCRIPTION_ATTR = "description";

    /** The {@code @ApiMeta.tags} attribute name. */
    private static final String TAGS_ATTR = "tags";

    /** The {@code @ApiMeta.version} attribute name. */
    private static final String VERSION_ATTR = "version";

    /** The {@code @ApiMeta.deprecated} attribute name. */
    private static final String DEPRECATED_ATTR = "deprecated";

    /** The {@code @ApiMeta.deprecatedSince} attribute name. */
    private static final String DEPRECATED_SINCE_ATTR = "deprecatedSince";

    /** The {@code @ApiMeta.sunsetAt} attribute name. */
    private static final String SUNSET_AT_ATTR = "sunsetAt";

    /** The {@code @ApiMeta.replacedBy} attribute name. */
    private static final String REPLACED_BY_ATTR = "replacedBy";

    /** The {@code @ApiMeta.idempotent} attribute name. */
    private static final String IDEMPOTENT_ATTR = "idempotent";

    /** The {@code @ApiMeta.produces} attribute name. */
    private static final String PRODUCES_ATTR = "produces";

    /** The {@code @ApiMeta.consumes} attribute name. */
    private static final String CONSUMES_ATTR = "consumes";

    /** The API version assumed when the attribute is not written. */
    private static final int DEFAULT_VERSION = 1;

    private SourceApiMetaReader() {

        // Not instantiable
    }

    /**
     * Reads the API metadata declared on the type.
     *
     * @param  type the annotated type
     * @return      the resolved config, or {@link ApiMetaConfig#disabled()} when
     *              the annotation is absent
     */
    public static ApiMetaConfig read(final SourceType type) {

        final Optional<SourceAnnotation> annotation = type.annotation(ApiMetaResolver.API_META_FQN);

        if (annotation.isEmpty()) {

            return ApiMetaConfig.disabled();
        }
        final SourceAnnotation apiMeta = annotation.get();
        final ApiMetaConfig.Versioning versioning
            = new ApiMetaConfig.Versioning(apiMeta.intValue(VERSION_ATTR).orElse(DEFAULT_VERSION),
                apiMeta.booleanValue(IDEMPOTENT_ATTR).orElse(false));
        final ApiMetaConfig.Deprecation deprecation = new ApiMetaConfig.Deprecation(
            apiMeta.booleanValue(DEPRECATED_ATTR).orElse(false), string(apiMeta, DEPRECATED_SINCE_ATTR),
            string(apiMeta, SUNSET_AT_ATTR), string(apiMeta, REPLACED_BY_ATTR));
        final ApiMetaConfig.ContentTypes contentTypes = new ApiMetaConfig.ContentTypes(
            apiMeta.stringArrayValue(PRODUCES_ATTR), apiMeta.stringArrayValue(CONSUMES_ATTR));

        return new ApiMetaConfig(true, string(apiMeta, SUMMARY_ATTR), string(apiMeta, DESCRIPTION_ATTR), tags(apiMeta),
            versioning, deprecation, contentTypes);
    }

    private static Set<String> tags(final SourceAnnotation apiMeta) {

        return Collections.unmodifiableSet(new LinkedHashSet<>(apiMeta.stringArrayValue(TAGS_ATTR)));
    }

    private static String string(final SourceAnnotation apiMeta, final String attribute) {

        return apiMeta.stringValue(attribute).orElse("");
    }
}
