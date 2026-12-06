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
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Scans a source type's record components for "simple value
 * collections" ({@code Set<T>} / {@code List<T>} /
 * {@code Collection<T>} of JDK scalar / wrapper / enum element
 * types) and resolves a
 * {@code Map<fieldName, ElementCollectionDescriptor>}.
 *
 * <p>
 * A component is skipped (descriptor omitted) when:
 * </p>
 * <ul>
 * <li>it carries any JPA relationship, conversion, or mapping
 * annotation that already pins its persistence shape (see
 * {@link #EXCLUSION_ANNOTATIONS}),</li>
 * <li>its element type is itself an entity or an
 * {@code @Embeddable}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * Map<String, ElementCollectionDescriptor> descriptors = ElementCollectionResolver.resolve(typeElement);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ElementCollectionResolver {

    /**
     * JPA annotation FQNs whose presence disables auto-emission.
     * Vendor-specific exclusions (Hibernate markers) are
     * contributed by SPI extensions via
     * {@code EntityGenerationExtension.suppressesAutoDetection}.
     */
    private static final Set<String> EXCLUSION_ANNOTATIONS = Set.of("jakarta.persistence.ElementCollection",
        "jakarta.persistence.OneToMany", "jakarta.persistence.ManyToMany", "jakarta.persistence.OneToOne",
        "jakarta.persistence.ManyToOne", "jakarta.persistence.Embedded", "jakarta.persistence.EmbeddedId",
        "jakarta.persistence.Convert", "jakarta.persistence.Transient");

    /** Mapping from supported collection FQNs to kind enums. */
    private static final Map<String, ElementCollectionDescriptor.CollectionKind> COLLECTION_KIND_BY_FQN
        = Map.of("java.util.Set", ElementCollectionDescriptor.CollectionKind.SET, "java.util.List",
            ElementCollectionDescriptor.CollectionKind.LIST, "java.util.Collection",
            ElementCollectionDescriptor.CollectionKind.COLLECTION);

    /** JDK package prefixes that identify simple element types. */
    private static final Set<String> SIMPLE_ELEMENT_PACKAGES
        = Set.of("java.lang", "java.util", "java.time", "java.math", "java.net");

    /** Entity-type marker annotation FQNs. */
    private static final Set<String> ENTITY_MARKERS = Set.of("jakarta.persistence.Entity",
        "jakarta.persistence.Embeddable", "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity",
        "dev.daymor.ultimanexus.jvm.annotation.GenerateStack",
        "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication");

    private ElementCollectionResolver() {}

    /**
     * Resolves element-collection descriptors from a language-neutral type,
     * so the scan runs under either compiler front end.
     *
     * @param  type       the source type
     * @param  extensions the SPI extension registry
     * @return            a map keyed by property name
     */
    public static Map<String, ElementCollectionDescriptor> resolve(
        final SourceType type, final EntityGenerationExtensions extensions) {

        final Map<String, ElementCollectionDescriptor> result = new LinkedHashMap<>();

        for (final SourceProperty property: type.properties()) {

            final ElementCollectionDescriptor descriptor = detect(property, extensions);

            if (descriptor != null) {

                result.put(property.simpleName(), descriptor);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static
        ElementCollectionDescriptor detect(final SourceProperty property, final EntityGenerationExtensions extensions) {

        if (hasExclusionAnnotation(property, extensions)) {

            return null;
        }
        final SourceTypeRef declared = property.type();
        final ElementCollectionDescriptor.CollectionKind kind = mapKind(declared.qualifiedName());

        if (kind == null || declared.typeArguments().isEmpty()) {

            return null;
        }
        return classifyElement(declared.typeArguments().getFirst(), kind);
    }

    private static
        boolean hasExclusionAnnotation(final SourceProperty property, final EntityGenerationExtensions extensions) {

        return property.annotations()
            .stream()
            .anyMatch(annotation -> EXCLUSION_ANNOTATIONS.contains(annotation.qualifiedName())
                || extensions.anyMatch(ext -> ext.suppressesAutoDetection(annotation)));
    }

    private static ElementCollectionDescriptor classifyElement(
        final SourceTypeRef elementRef, final ElementCollectionDescriptor.CollectionKind kind) {

        final Optional<SourceType> elementType = elementRef.declaration();

        if (elementType.isEmpty() || isEntityOrEmbeddable(elementType.get())) {

            return null;
        }
        final boolean isEnum = elementType.get().shape() == SourceShape.ENUM;

        if (isEnum || isSimpleJdkType(elementRef.qualifiedName())) {

            return new ElementCollectionDescriptor(kind, elementRef.typeName(), isEnum);
        }
        return null;
    }

    private static boolean isEntityOrEmbeddable(final SourceType element) {

        for (final SourceAnnotation annotation: element.annotations()) {

            if (ENTITY_MARKERS.contains(annotation.qualifiedName())) {

                return true;
            }
        }
        return false;
    }

    private static ElementCollectionDescriptor.CollectionKind mapKind(final String collectionFqn) {

        return COLLECTION_KIND_BY_FQN.get(collectionFqn);
    }

    private static boolean isSimpleJdkType(final String fqn) {

        for (final String pkg: SIMPLE_ELEMENT_PACKAGES) {

            if (fqn.startsWith(pkg + ".")) {

                return true;
            }
        }
        return false;
    }
}
