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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;

/**
 * Overlays the framework {@code @Relationship} annotation's attributes on an
 * inferred {@link RelationshipDescriptor}.
 *
 * <p>
 * Every attribute falls back to the inferred value when it was not written, so
 * the annotation only ever narrows what inference already decided.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipDescriptor configured = SourceRelationshipAttributeReader.overlay(detected, property);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceRelationshipAttributeReader {

    /** The FQN of the framework's {@code @Relationship} annotation. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The auto-detect sentinel that defers to the inferred type. */
    private static final String AUTO_SENTINEL = "AUTO";

    /** The {@code cascade} attribute name. */
    private static final String CASCADE_ATTR = "cascade";

    private SourceRelationshipAttributeReader() {

        // Not instantiable
    }

    /**
     * Reports whether the property carries {@code @Relationship}.
     *
     * @param  property the property to inspect
     * @return          {@code true} when the annotation is present
     */
    static boolean hasRelationshipAnnotation(final SourceProperty property) {

        return relationship(property).isPresent();
    }

    /**
     * Overlays the annotation's attributes on the inferred descriptor.
     *
     * @param  detected the inferred descriptor
     * @param  property the annotated property
     * @return          the descriptor with the written attributes applied
     */
    static RelationshipDescriptor overlay(final RelationshipDescriptor detected, final SourceProperty property) {

        final Optional<SourceAnnotation> annotation = relationship(property);

        if (annotation.isEmpty()) {

            return detected;
        }
        final SourceAnnotation configured = annotation.get();

        return new RelationshipDescriptor(detected.kind().withType(resolveType(configured, detected.type())),
            overlayMapping(detected, configured), overlayPersistence(detected, configured), overlayCodegen(configured));
    }

    private static
        RelationshipMapping overlayMapping(final RelationshipDescriptor detected, final SourceAnnotation configured) {

        final boolean bidirectional = configured.booleanValue("bidirectional").orElseGet(detected::bidirectional);
        final String mappedBy = configured.stringValue("mappedBy").orElseGet(detected::mappedBy);
        final String resolvedMappedBy;

        if (bidirectional && mappedBy.isEmpty()) {

            resolvedMappedBy = detected.inverseFieldName();
        } else {

            resolvedMappedBy = mappedBy;
        }
        return new RelationshipMapping(bidirectional, resolvedMappedBy, detected.inverseFieldName(),
            detected.targetSoftDelete(), detected.mapping().targetVersioned(), detected.mapping().versionedReach(),
            detected.mapping().targetFilterable());
    }

    private static RelationshipPersistence overlayPersistence(
        final RelationshipDescriptor detected, final SourceAnnotation configured) {

        final boolean orphanRemoval = configured.booleanValue("orphanRemoval").orElseGet(detected::orphanRemoval);
        final List<String> cascade;

        if (configured.hasAttribute(CASCADE_ATTR)) {

            cascade = configured.enumArrayValue(CASCADE_ATTR);
        } else {

            cascade = detected.cascade();
        }
        return new RelationshipPersistence(orphanRemoval, cascade,
            configured.stringValue("joinColumn").orElseGet(detected::joinColumn),
            configured.booleanValue("joinTable").orElseGet(detected::joinTable));
    }

    private static RelationshipCodegen overlayCodegen(final SourceAnnotation configured) {

        final Set<String> features = Set.copyOf(configured.enumArrayValue("generate"));

        return new RelationshipCodegen(features.contains("FIND"), features.contains("COUNT"),
            features.contains("EXISTS"), features.contains("LINK"), features.contains("SUB_RESOURCE"),
            configured.booleanValue("patchable").orElse(false), configured.booleanValue("hateoasLink").orElse(true),
            features.contains("CHILDREN_EDITOR"));
    }

    private static RelationshipDescriptor.Type resolveType(
        final SourceAnnotation configured, final RelationshipDescriptor.Type fallback) {

        final Optional<String> written = configured.enumValue("type");

        if (written.isEmpty() || AUTO_SENTINEL.equals(written.get())) {

            return fallback;
        }

        try {

            return RelationshipDescriptor.Type.valueOf(written.get());
        } catch (final IllegalArgumentException ignored) {

            return fallback;
        }
    }

    /**
     * Returns the property's {@code @Relationship}, when it carries one.
     *
     * @param  property the property to inspect
     * @return          the annotation, or empty
     */
    static Optional<SourceAnnotation> relationship(final SourceProperty property) {

        return property.annotations()
            .stream()
            .filter(annotation -> RELATIONSHIP_FQN.equals(annotation.qualifiedName()))
            .findFirst();
    }
}
