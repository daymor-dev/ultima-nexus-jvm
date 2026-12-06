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

import java.util.LinkedHashSet;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link ApiMetaConfig} from the {@code @ApiMeta}
 * annotation on a CRUD-enabled type element.
 *
 * <p>
 * Returns {@link ApiMetaConfig#disabled()} when the annotation is
 * absent — the generator falls back to its auto-derived defaults
 * (entity-simple-name tag, operation-method summary, no
 * deprecation metadata). When present, every attribute is read
 * verbatim; cross-field validation (sunset-date ordering,
 * etc.) is the responsibility of
 * {@link ApiMetaValidator}.
 * </p>
 *
 * {@snippet :
 * ApiMetaConfig config = ApiMetaResolver.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // emit @Operation overrides on the generated controller
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig
 * @see    ApiMetaValidator
 * @see    dev.daymor.ultimanexus.jvm.annotation.ApiMeta
 * @since  0.9.0
 */
public final class ApiMetaResolver {

    /** The {@code @ApiMeta} annotation FQN. */
    public static final String API_META_FQN = "dev.daymor.ultimanexus.jvm.annotation.ApiMeta";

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

    private ApiMetaResolver() {

        // Not instantiable
    }

    /**
     * Resolves the {@link ApiMetaConfig} for the given type
     * element. Returns {@link ApiMetaConfig#disabled()} when the
     * type carries no {@code @ApiMeta}.
     *
     * @param  sourceType the declaration carrying (or not) the
     *                    {@code @ApiMeta} annotation.
     * @return            the resolved {@link ApiMetaConfig} —
     *                    never {@code null}.
     */
    public static ApiMetaConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> apiMeta = sourceType.annotation(API_META_FQN);

        if (apiMeta.isEmpty()) {

            return ApiMetaConfig.disabled();
        }
        final SourceAnnotation annotation = apiMeta.get();
        final ApiMetaConfig.Versioning versioning
            = new ApiMetaConfig.Versioning(annotation.intValue(VERSION_ATTR).orElse(1),
                annotation.booleanValue(IDEMPOTENT_ATTR).orElse(Boolean.FALSE));
        final ApiMetaConfig.Deprecation deprecation
            = new ApiMetaConfig.Deprecation(annotation.booleanValue(DEPRECATED_ATTR).orElse(Boolean.FALSE),
                annotation.stringValue(DEPRECATED_SINCE_ATTR).orElse(""),
                annotation.stringValue(SUNSET_AT_ATTR).orElse(""), annotation.stringValue(REPLACED_BY_ATTR).orElse(""));
        final ApiMetaConfig.ContentTypes contentTypes = new ApiMetaConfig.ContentTypes(
            annotation.stringArrayValue(PRODUCES_ATTR), annotation.stringArrayValue(CONSUMES_ATTR));
        return new ApiMetaConfig(true, annotation.stringValue(SUMMARY_ATTR).orElse(""),
            annotation.stringValue(DESCRIPTION_ATTR).orElse(""),
            new LinkedHashSet<>(annotation.stringArrayValue(TAGS_ATTR)), versioning, deprecation, contentTypes);
    }
}
