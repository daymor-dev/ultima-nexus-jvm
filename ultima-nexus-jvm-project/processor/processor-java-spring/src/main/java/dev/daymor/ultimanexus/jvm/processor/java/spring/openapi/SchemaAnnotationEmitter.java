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

/**
 * Builds {@link SpringOpenApiClassNames#SCHEMA} annotation specs
 * the framework emits on generated DTO record components and on
 * the request-body parameter of generated controller handlers, so
 * springdoc renders human-readable {@code description} and
 * {@code example} fields in the OpenAPI 3.1 spec.
 *
 * <p>
 * The {@code description} flows from the first sentence of the
 * source element's Javadoc; the {@code example} flows from the
 * framework-introduced {@code &#64;example} tag.
 * </p>
 *
 * <p>
 * Returns {@code null} when both inputs are blank, so callers can
 * skip annotation emission entirely (springdoc falls back to its
 * record-introspection defaults).
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec schema = SchemaAnnotationEmitter.build("Free-form label.", "marketing");
 *
 * if (schema != null) {
 *
 *     componentAnnotations.add(schema);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringOpenApiClassNames#SCHEMA
 * @since  0.9.0
 */
@Internal
public final class SchemaAnnotationEmitter {

    /** {@code @Schema.description} member name. */
    private static final String DESCRIPTION = "description";

    /** {@code @Schema.example} member name. */
    private static final String EXAMPLE = "example";

    /** String-literal format specifier for JavaPoet annotation members. */
    private static final String STRING_LITERAL = "$S";

    private SchemaAnnotationEmitter() {

        // Not instantiable
    }

    /**
     * Builds a {@code @Schema} annotation populated from the given
     * description and example payloads, or returns {@code null}
     * when both are absent.
     *
     * @param  description the schema description text (first
     *                     sentence of the source Javadoc); may be
     *                     {@code null} or blank
     * @param  example     the {@code @Schema.example} payload
     *                     (from the {@code &#64;example} Javadoc
     *                     tag); may be {@code null} or blank
     * @return             the populated annotation spec, or
     *                     {@code null} when nothing was provided
     */
    @Nullable
    public static AnnotationSpec build(@Nullable final String description, @Nullable final String example) {

        final boolean hasDescription = description != null && !description.isBlank();
        final boolean hasExample = example != null && !example.isBlank();

        if (!hasDescription && !hasExample) {

            return null;
        }
        final AnnotationSpec.Builder builder = AnnotationSpec.builder(SpringOpenApiClassNames.SCHEMA);

        if (hasDescription) {

            builder.addMember(DESCRIPTION, STRING_LITERAL, description);
        }

        if (hasExample) {

            builder.addMember(EXAMPLE, STRING_LITERAL, example);
        }
        return builder.build();
    }
}
