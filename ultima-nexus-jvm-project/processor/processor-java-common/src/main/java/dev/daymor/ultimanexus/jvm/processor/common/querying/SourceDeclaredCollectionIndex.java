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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Indexes, per entity, the collection-of-entity fields it declares, so the
 * inverse-relationship scan can prefer a user's explicit collection name over
 * an auto-derived one.
 *
 * <p>
 * Both map levels are keyed by <b>qualified name</b> rather than by the type
 * itself. A {@link SourceType} is a view created per call rather than a canonical
 * instance, so it carries no {@code equals}/{@code hashCode} — keying on it
 * would silently turn every lookup into a miss and quietly drop the declared
 * name in favour of the auto-derived fallback.
 * </p>
 *
 * {@snippet :
 *
 * SourceDeclaredCollectionIndex index = SourceDeclaredCollectionIndex.build(entities, extensions);
 *
 * String declared = index.findCollectionName(target, owner);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceDeclaredCollectionIndex {

    /** Two-level map: holder qualified name → (owner qualified name → declared field name on holder). */
    private final Map<String, Map<String, String>> byHolderAndOwner;

    private SourceDeclaredCollectionIndex(final Map<String, Map<String, String>> byHolderAndOwner) {

        this.byHolderAndOwner = byHolderAndOwner;
    }

    /**
     * Builds the index over the round's entity universe.
     *
     * @param  entities   the round's entity types
     * @param  extensions the SPI extension registry, used to classify a
     *                    collection's element type as a generated entity
     * @return            a populated index
     */
    static SourceDeclaredCollectionIndex build(
        final Iterable<? extends SourceType> entities, final EntityGenerationExtensions extensions) {

        final Map<String, Map<String, String>> map = new LinkedHashMap<>();

        for (final SourceType holder: entities) {

            map.put(holder.qualifiedName(), indexCollectionsOf(holder, extensions));
        }
        return new SourceDeclaredCollectionIndex(map);
    }

    /**
     * Looks up the collection field {@code holder} declares whose element type
     * is {@code owner}.
     *
     * @param  holder the entity that may hold the inverse-side collection
     * @param  owner  the entity the collection elements reference back at
     * @return        the declared field name, or {@code null} when absent
     */
    @Nullable
    String findCollectionName(final SourceType holder, final SourceType owner) {

        final Map<String, String> ownersOnHolder = byHolderAndOwner.get(holder.qualifiedName());

        if (ownersOnHolder == null) {

            return null;
        }
        return ownersOnHolder.get(owner.qualifiedName());
    }

    private static
        Map<String, String> indexCollectionsOf(final SourceType holder, final EntityGenerationExtensions extensions) {

        final Map<String, String> ownersOnHolder = new LinkedHashMap<>();

        for (final SourceProperty property: holder.properties()) {

            collectionElementEntity(property, extensions)
                .ifPresent(element -> ownersOnHolder.putIfAbsent(element.qualifiedName(), property.simpleName()));
        }
        return ownersOnHolder;
    }

    private static Optional<SourceType> collectionElementEntity(
        final SourceProperty property, final EntityGenerationExtensions extensions) {

        return SourceRelationshipTypes.collectionElement(property.type())
            .flatMap(element -> SourceEntityTypeDetector.resolveEntityType(element, extensions));
    }
}
