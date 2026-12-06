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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

/**
 * Builds the runtime
 * {@code @dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecatedApi}
 * annotation that the framework's {@code DeprecationHeaderInterceptor}
 * reads at request time to emit the RFC 9745 {@code Deprecation},
 * RFC 8594 {@code Sunset}, and RFC 8288
 * {@code Link; rel="successor-version"} response headers.
 *
 * <p>
 * Returns {@code null} when the resolved deprecation block is inert
 * — the framework's controller class then carries no runtime
 * marker and the interceptor skips it.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig.Deprecation
 * @since  0.9.0
 */
@Internal
public final class DeprecatedApiAnnotationEmitter {

    /** The simple name both stacks give their marker. */
    private static final String MARKER_NAME = "DeprecatedApi";

    /** The marker the servlet stack's {@code HandlerInterceptor} reads. */
    public static final ClassName SERVLET_MARKER
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation", MARKER_NAME);

    /**
     * The marker the reactive stack's {@code WebFilter} reads; the servlet marker cannot reach a reactive classpath.
     */
    public static final ClassName REACTIVE_MARKER
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation", MARKER_NAME);

    /** {@code @DeprecatedApi.deprecatedSince} attribute. */
    private static final String DEPRECATED_SINCE = "deprecatedSince";

    /** {@code @DeprecatedApi.sunsetAt} attribute. */
    private static final String SUNSET_AT = "sunsetAt";

    /** {@code @DeprecatedApi.replacedBy} attribute. */
    private static final String REPLACED_BY = "replacedBy";

    private DeprecatedApiAnnotationEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @DeprecatedApi} annotation when the
     * resolved deprecation block carries any non-empty content;
     * returns {@code null} otherwise.
     *
     * @param  deprecation the resolved deprecation block.
     * @return             the annotation, or {@code null} when the
     *                     block is inert.
     */
    public static @Nullable AnnotationSpec build(final ApiMetaConfig.Deprecation deprecation) {

        return build(deprecation, SERVLET_MARKER);
    }

    /**
     * Builds the marker annotation of the given stack.
     *
     * @param  deprecation the resolved deprecation block.
     * @param  marker      {@link #SERVLET_MARKER} or {@link #REACTIVE_MARKER}.
     * @return             the annotation, or {@code null} when the entity is not deprecated.
     */
    public static @Nullable AnnotationSpec build(final ApiMetaConfig.Deprecation deprecation, final ClassName marker) {

        if (!deprecation.deprecated()) {

            return null;
        }
        final AnnotationSpec.Builder builder = AnnotationSpec.builder(marker);

        if (!deprecation.deprecatedSince().isEmpty()) {

            builder.addMember(DEPRECATED_SINCE, "$S", deprecation.deprecatedSince());
        }

        if (!deprecation.sunsetAt().isEmpty()) {

            builder.addMember(SUNSET_AT, "$S", deprecation.sunsetAt());
        }

        if (!deprecation.replacedBy().isEmpty()) {

            builder.addMember(REPLACED_BY, "$S", deprecation.replacedBy());
        }
        return builder.build();
    }
}
