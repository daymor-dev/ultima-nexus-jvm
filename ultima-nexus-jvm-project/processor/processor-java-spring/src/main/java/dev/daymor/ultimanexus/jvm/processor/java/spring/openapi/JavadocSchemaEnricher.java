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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.javadoc.JavadocBlock;
import dev.daymor.ultimanexus.jvm.processor.common.javadoc.JavadocExtractor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Enriches each {@link PropertyDescriptor} with a Javadoc-derived
 * {@link SpringOpenApiClassNames#SCHEMA} annotation so the
 * framework's generated DTO records carry per-component
 * {@code @Schema(description = ..., example = ...)} metadata that
 * springdoc surfaces in the OpenAPI 3.1 spec.
 *
 * <p>
 * Per-property descriptions are resolved in the following order:
 * </p>
 * <ol>
 * <li>Javadoc directly attached to the property's own declaration —
 * a record component, a field, or the accessor the property was
 * read from. This is rare for records, whose authors more commonly
 * document components with a type-level {@code @param}.</li>
 * <li>The {@code @param &lt;name&gt;} body extracted from the
 * enclosing type's Javadoc — the canonical home for record
 * component descriptions per Javadoc tool conventions.</li>
 * </ol>
 *
 * <p>
 * The framework {@code &#64;example} tag is read from the
 * type-level Javadoc as {@code @example.<propertyName>
 * &lt;value&gt;} (one entry per component); a bare top-level
 * {@code @example} on a field or getter Javadoc is also honoured.
 * </p>
 *
 * <p>
 * Returns the descriptors unchanged when the source carries no
 * Javadoc anywhere — which is also what a front end whose compiler
 * discards comments reports — so callers can invoke unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> enriched = JavadocSchemaEnricher.enrich(propertiesWithId, sourceType, environment);
 *
 * new DtoRecordGenerator(packageName, simpleName, enriched, membership, target, processorName, List.of())
 *     .write(environment, sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemaAnnotationEmitter
 * @see    JavadocExtractor
 * @since  0.9.0
 */
@Internal
public final class JavadocSchemaEnricher {

    /**
     * Prefix of the framework's per-component {@code &#64;example}
     * tag carried on the enclosing type's Javadoc, e.g.
     * {@code @example.label marketing}.
     */
    private static final String EXAMPLE_TAG_PREFIX = "@example.";

    private JavadocSchemaEnricher() {

        // Not instantiable
    }

    /**
     * Returns a new list of descriptors where each property has
     * been enriched with a Javadoc-sourced {@code @Schema}
     * annotation when the source element carried any. Properties
     * that already declare a {@code @Schema} annotation are left
     * untouched.
     *
     * @param  properties  the source-derived descriptors
     * @param  sourceType  the user-annotated source type
     * @param  environment the environment the documentation is read through
     * @return             a new list of descriptors carrying
     *                     the {@code @Schema} annotation where
     *                     Javadoc was available; identical to
     *                     the input when no source declaration
     *                     carried documentation
     */
    public static List<PropertyDescriptor> enrich(
        final List<PropertyDescriptor> properties, final SourceType sourceType, final SourceEnvironment environment) {

        final Map<String, SourceProperty> propertiesByName = indexByName(sourceType);
        final TypeJavadocContext typeContext = TypeJavadocContext.from(sourceType, environment);

        if (propertiesByName.isEmpty() && typeContext.isEmpty()) {

            return properties;
        }
        final List<PropertyDescriptor> enriched = new ArrayList<>(properties.size());
        boolean anyChange = false;

        for (final PropertyDescriptor property: properties) {

            final SourceProperty source = propertiesByName.get(property.fieldName());
            final AnnotationSpec schema = schemaFor(property.fieldName(), source, typeContext, environment);

            if (schema == null || hasExistingSchema(property)) {

                enriched.add(property);
                continue;
            }
            enriched.add(withSchemaAppended(property, schema));
            anyChange = true;
        }

        if (anyChange) {

            return List.copyOf(enriched);
        }
        return properties;
    }

    private static Map<String, SourceProperty> indexByName(final SourceType sourceType) {

        final Map<String, SourceProperty> index = new LinkedHashMap<>();

        for (final SourceProperty property: sourceType.properties()) {

            index.putIfAbsent(property.simpleName(), property);
        }
        return index;
    }

    @Nullable
    private static AnnotationSpec schemaFor(
        final String propertyName, @Nullable final SourceProperty source, final TypeJavadocContext typeContext,
        final SourceEnvironment environment) {

        final String description = resolveDescription(propertyName, source, typeContext, environment);
        final String example = resolveExample(propertyName, source, typeContext, environment);
        return SchemaAnnotationEmitter.build(description, example);
    }

    @Nullable
    private static String resolveDescription(
        final String propertyName, @Nullable final SourceProperty source, final TypeJavadocContext typeContext,
        final SourceEnvironment environment) {

        if (source != null) {

            final JavadocBlock sourceBlock = blockOf(source, environment);

            if (!sourceBlock.isEmpty() && !sourceBlock.plainSummary().isEmpty()) {

                return sourceBlock.plainSummary();
            }
        }
        return typeContext.paramDescriptions().get(propertyName);
    }

    @Nullable
    private static String resolveExample(
        final String propertyName, @Nullable final SourceProperty source, final TypeJavadocContext typeContext,
        final SourceEnvironment environment) {

        if (source != null) {

            final JavadocBlock sourceBlock = blockOf(source, environment);

            if (!sourceBlock.isEmpty() && sourceBlock.example() != null) {

                return sourceBlock.example();
            }
        }
        return typeContext.examplesByProperty().get(propertyName);
    }

    private static JavadocBlock blockOf(final SourceElement element, final SourceEnvironment environment) {

        return JavadocExtractor.parse(environment.docComment(element).orElse(null));
    }

    private static boolean hasExistingSchema(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (SpringOpenApiClassNames.SCHEMA.equals(annotation.type)) {

                return true;
            }
        }
        return false;
    }

    private static
        PropertyDescriptor withSchemaAppended(final PropertyDescriptor property, final AnnotationSpec schema) {

        final List<AnnotationSpec> merged = new ArrayList<>(property.annotations().size() + 1);
        merged.addAll(property.annotations());
        merged.add(schema);
        return new PropertyDescriptor(property.fieldName(), property.type(), merged, property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }

    /**
     * Bundle of the per-property doc text extracted once from the
     * enclosing type's Javadoc. {@code paramDescriptions} comes
     * from the standard {@code @param} tags; {@code examplesByProperty}
     * comes from the framework's per-property
     * {@code @example.&lt;name&gt;} convention.
     *
     * @param  paramDescriptions  per-property descriptions sourced
     *                            from {@code @param} tags
     * @param  examplesByProperty per-property example payloads
     *                            sourced from
     *                            {@code @example.&lt;name&gt;} tags
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    private record TypeJavadocContext(Map<String, String> paramDescriptions, Map<String, String> examplesByProperty) {

        static TypeJavadocContext from(final SourceType sourceType, final SourceEnvironment environment) {

            final String typeJavadoc = environment.docComment(sourceType).orElse(null);
            final Map<String, String> examples = extractPerPropertyExamples(typeJavadoc);
            final JavadocBlock block = JavadocExtractor.parse(typeJavadoc);
            return new TypeJavadocContext(block.params(), examples);
        }

        boolean isEmpty() {

            return paramDescriptions.isEmpty() && examplesByProperty.isEmpty();
        }

        private static Map<String, String> extractPerPropertyExamples(@Nullable final String typeJavadoc) {

            if (typeJavadoc == null || typeJavadoc.isBlank()) {

                return Map.of();
            }
            final Map<String, String> examples = new LinkedHashMap<>();

            for (final String rawLine: typeJavadoc.split("\n", -1)) {

                final String line = rawLine.strip();

                if (!line.startsWith(EXAMPLE_TAG_PREFIX)) {

                    continue;
                }
                final int separator = line.indexOf(' ');

                if (separator < 0) {

                    continue;
                }
                final String propertyName = line.substring(EXAMPLE_TAG_PREFIX.length(), separator);
                final String payload = line.substring(separator + 1).strip();

                if (!propertyName.isEmpty() && !payload.isEmpty()) {

                    examples.put(propertyName, payload);
                }
            }
            return examples;
        }
    }
}
