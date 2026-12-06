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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Maps a related entity's source type to the response record its own DTO
 * topology declares.
 *
 * <p>
 * A to-one relationship component in a response record must carry the related
 * entity's <em>response</em> type, not its source record. Carrying the source
 * record inlines the related entity's whole declared shape, which bypasses the
 * per-target shaping that entity's own DTO goes through — its
 * {@code @RestrictedField} gates and masked components are applied when that
 * entity's response record is written, and a domain record never passes through
 * that step. It also couples the wire to the domain: a component added to the
 * related record appears on the wire without anyone choosing to publish it.
 * </p>
 *
 * <p>
 * The response type cannot be derived from the related type's name, because the
 * DTO suffix and package are configurable per entity. So it is resolved from
 * what each entity actually declared, collected across the round in the same way
 * the inverse-relationship graph is. A related type that is not part of this
 * compilation is absent, and the component keeps the source type — the only
 * shape available.
 * </p>
 *
 * {@snippet :
 *
 * RelatedResponseTypes related = RelatedResponseTypes.of(responseTypesBySourceName);
 *
 * ClassName albumOnTheWire = related.responseFor(albumSourceType); // AlbumResponse, or null
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RelatedResponseTypes {

    /** Nothing known, so every component keeps its declared type. */
    private static final RelatedResponseTypes NOTHING_KNOWN = new RelatedResponseTypes(Map.of());

    /** The response record each source type declares, by qualified source name. */
    private final Map<String, ClassName> bySourceName;

    private RelatedResponseTypes(final Map<String, ClassName> bySourceName) {

        this.bySourceName = bySourceName;
    }

    /**
     * Returns the resolver that knows nothing, leaving every component as
     * declared.
     *
     * @return the empty resolver.
     */
    public static RelatedResponseTypes empty() {

        return NOTHING_KNOWN;
    }

    /**
     * Collects the response record each entity declares.
     *
     * @param  bySourceName the response type of each entity, keyed by the
     *                      qualified name of its source type.
     * @return              the resolver over those entities.
     */
    public static RelatedResponseTypes of(final Map<String, ClassName> bySourceName) {

        Objects.requireNonNull(bySourceName, "bySourceName");

        if (bySourceName.isEmpty()) {

            return NOTHING_KNOWN;
        }

        return new RelatedResponseTypes(Collections.unmodifiableMap(new LinkedHashMap<>(bySourceName)));
    }

    /**
     * Resolves the response record each of the given entities declares.
     *
     * <p>
     * Run before any record is written, because an entity's response component
     * may name an entity generated later in the same round.
     * </p>
     *
     * @param  entities the round's annotated source types.
     * @return          the resolver over those entities.
     */
    public static RelatedResponseTypes scan(final Iterable<? extends SourceType> entities) {

        Objects.requireNonNull(entities, "entities");

        final Map<String, ClassName> responses = new LinkedHashMap<>();

        for (final SourceType entity: entities) {

            final DtoTypology typology
                = DtoTypologyFactory.forSource(entity, entity.packageName(), entity.simpleName());

            // A collapsed topology publishes the source type itself, so there is nothing to swap to.
            if (!typology.responseMapperMethod().isEmpty()) {

                responses.put(entity.binaryName(), typology.responseTypeOr(entity.className()));
            }
        }

        return of(responses);
    }

    /**
     * Returns the response record the given source type declares.
     *
     * @param  sourceType the related entity's source type.
     * @return            the response record, or {@code null} when that entity declares no
     *                    distinct response shape or is not part of this compilation.
     */
    public @Nullable ClassName responseFor(final ClassName sourceType) {

        Objects.requireNonNull(sourceType, "sourceType");

        return bySourceName.get(sourceType.reflectionName());
    }

    /**
     * Whether any entity contributed a distinct response shape.
     *
     * @return {@code true} when at least one substitution is possible.
     */
    public boolean known() {

        return !bySourceName.isEmpty();
    }
}
