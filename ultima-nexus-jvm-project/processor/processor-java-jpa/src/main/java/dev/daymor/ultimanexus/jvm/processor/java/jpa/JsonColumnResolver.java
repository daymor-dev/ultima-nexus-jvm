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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Scans a source type's record components for JSON-column
 * candidates and resolves a
 * {@code Map<fieldName, JsonColumnDescriptor>}.
 *
 * <p>
 * A component produces a descriptor when either:
 * </p>
 * <ul>
 * <li>it is annotated with
 * {@code dev.daymor.ultimanexus.jvm.annotation.JsonColumn} —
 * explicit opt-in, always wins; or</li>
 * <li>its type is auto-detected as JSON-shaped —
 * {@code java.util.Map} (any parameterization) or
 * {@code com.fasterxml.jackson.databind.JsonNode} — and no
 * user-placed annotation already pins a different persistence
 * shape (see {@link #EXCLUSION_ANNOTATIONS}).</li>
 * </ul>
 *
 * <p>
 * A user-placed {@code @Column(columnDefinition = "...")} also
 * suppresses auto-detection on the assumption that the user has
 * already chosen a specific SQL type. Explicit {@code @JsonColumn}
 * bypasses every exclusion except {@code @Transient}.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, JsonColumnDescriptor> descriptors = JsonColumnResolver.resolve(typeElement);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JsonColumnResolver {

    /** FQN of the {@code @JsonColumn} marker annotation. */
    private static final String JSON_COLUMN_FQN = "dev.daymor.ultimanexus.jvm.annotation.JsonColumn";

    /** FQN of the {@code @Transient} annotation. */
    private static final String TRANSIENT_FQN = "jakarta.persistence.Transient";

    /** FQN of the {@code @Column} annotation. */
    private static final String COLUMN_FQN = "jakarta.persistence.Column";

    /** Name of the {@code columnDefinition} {@code @Column} attribute. */
    private static final String COLUMN_DEFINITION_ATTR = "columnDefinition";

    /**
     * JPA annotation FQNs whose presence disables auto-detection.
     * Vendor-specific exclusions (Hibernate markers like
     * {@code @JdbcTypeCode}, {@code @Type}, {@code @Formula}) are
     * contributed by SPI extensions via
     * {@code EntityGenerationExtension.suppressesAutoDetection}.
     */
    private static final Set<String> EXCLUSION_ANNOTATIONS = Set.of("jakarta.persistence.JdbcTypeCode",
        "jakarta.persistence.Convert", TRANSIENT_FQN, "jakarta.persistence.ElementCollection",
        "jakarta.persistence.OneToMany", "jakarta.persistence.ManyToMany", "jakarta.persistence.OneToOne",
        "jakarta.persistence.ManyToOne", "jakarta.persistence.Embedded", "jakarta.persistence.EmbeddedId");

    /** JDK map FQN — auto-detected as JSON. */
    private static final String JAVA_UTIL_MAP = "java.util.Map";

    /** Jackson {@code JsonNode} FQN — auto-detected as JSON. */
    private static final String JACKSON_JSON_NODE = "com.fasterxml.jackson.databind.JsonNode";

    private JsonColumnResolver() {

        // Not instantiable
    }

    /**
     * Resolves the JSON-column descriptors with SPI-contributed
     * vendor suppressions (e.g., Hibernate's {@code @JdbcTypeCode} /
     * {@code @Type} markers short-circuit auto-detection).
     *
     * @param  typeElement the annotated type element
     * @param  extensions  the SPI extension registry
     * @return             a map keyed by record-component name
     */
    public static Map<String, JsonColumnDescriptor> resolve(
        final SourceType typeElement, final EntityGenerationExtensions extensions) {

        final Map<String, JsonColumnDescriptor> result = new LinkedHashMap<>();

        for (final SourceProperty component: typeElement.properties()) {

            final JsonColumnDescriptor descriptor = detect(component, extensions);

            if (descriptor != null) {

                result.put(component.simpleName(), descriptor);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static
        JsonColumnDescriptor detect(final SourceProperty component, final EntityGenerationExtensions extensions) {

        final JsonColumnDescriptor result;

        if (hasAnnotation(component, TRANSIENT_FQN)) {

            result = null;
        } else if (hasAnnotation(component, JSON_COLUMN_FQN)) {

            result = new JsonColumnDescriptor(true);
        } else if (hasExclusionAnnotation(component, extensions)
            || hasColumnDefinitionOverride(component)
            || !isAutoDetectedJsonType(component)) {

            result = null;
        } else {

            result = new JsonColumnDescriptor(false);
        }
        return result;
    }

    private static boolean hasAnnotation(final SourceProperty component, final String fqn) {

        return component.annotation(fqn).isPresent();
    }

    private static
        boolean hasExclusionAnnotation(final SourceProperty component, final EntityGenerationExtensions extensions) {

        return component.annotations()
            .stream()
            .anyMatch(mirror -> EXCLUSION_ANNOTATIONS.contains(mirror.qualifiedName())
                || extensions.anyMatch(ext -> ext.suppressesAutoDetection(mirror)));
    }

    private static boolean hasColumnDefinitionOverride(final SourceProperty component) {

        return component.annotation(COLUMN_FQN)
            .filter(mirror -> mirror.hasAttribute(COLUMN_DEFINITION_ATTR))
            .isPresent();
    }

    private static boolean isAutoDetectedJsonType(final SourceProperty component) {

        final String fqn = component.type().qualifiedName();
        return JAVA_UTIL_MAP.equals(fqn) || JACKSON_JSON_NODE.equals(fqn);
    }
}
