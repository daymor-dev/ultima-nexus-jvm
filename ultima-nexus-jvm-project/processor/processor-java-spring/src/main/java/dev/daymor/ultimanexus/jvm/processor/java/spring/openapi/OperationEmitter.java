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

import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;

/**
 * Builds the Swagger {@code @Operation} annotation for a single
 * generated controller method from the resolved
 * {@link ApiMetaConfig}.
 *
 * <p>
 * Returns {@code null} when {@link ApiMetaConfig#enabled()} is
 * {@code false} and the operation has no per-operation default
 * summary — in that case the framework lets {@code springdoc-openapi}
 * derive the metadata from the method name. When the config is
 * enabled, the emitter writes {@code summary}, {@code description},
 * {@code tags}, and the {@code deprecated} flag, omitting any
 * attribute whose source value is empty / {@code false}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig
 * @since  0.9.0
 */
@Internal
public final class OperationEmitter {

    /** {@code @Operation.summary} attribute name. */
    private static final String SUMMARY = "summary";

    /** {@code @Operation.description} attribute name. */
    private static final String DESCRIPTION = "description";

    /** {@code @Operation.tags} attribute name. */
    private static final String TAGS = "tags";

    /** {@code @Operation.deprecated} attribute name. */
    private static final String DEPRECATED = "deprecated";

    private OperationEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @Operation} annotation for the supplied
     * config; returns {@code null} when no per-operation metadata
     * is set and the operation should fall through to springdoc's
     * defaults.
     *
     * @param  config the resolved API metadata.
     * @return        the annotation spec, or {@code null}.
     */
    public static @Nullable AnnotationSpec build(final ApiMetaConfig config) {

        if (!config.enabled() || !hasAnyAttribute(config)) {

            return null;
        }
        final AnnotationSpec.Builder operationBuilder = AnnotationSpec.builder(SpringOpenApiClassNames.OPERATION);

        if (!config.summary().isEmpty()) {

            operationBuilder.addMember(SUMMARY, "$S", config.summary());
        }

        if (!config.description().isEmpty()) {

            operationBuilder.addMember(DESCRIPTION, "$S", config.description());
        }

        if (!config.tags().isEmpty()) {

            operationBuilder.addMember(TAGS, "$L", tagsArray(config.tags()));
        }

        if (config.deprecation().deprecated()) {

            operationBuilder.addMember(DEPRECATED, "$L", true);
        }
        return operationBuilder.build();
    }

    private static boolean hasAnyAttribute(final ApiMetaConfig config) {

        return !config.summary().isEmpty()
            || !config.description().isEmpty()
            || !config.tags().isEmpty()
            || config.deprecation().deprecated();
    }

    private static CodeBlock tagsArray(final Set<String> tags) {

        final CodeBlock.Builder array = CodeBlock.builder().add("{");
        boolean first = true;

        for (final String tag: tags) {

            if (!first) {

                array.add(", ");
            }
            array.add("$S", tag);
            first = false;
        }
        array.add("}");
        return array.build();
    }
}
