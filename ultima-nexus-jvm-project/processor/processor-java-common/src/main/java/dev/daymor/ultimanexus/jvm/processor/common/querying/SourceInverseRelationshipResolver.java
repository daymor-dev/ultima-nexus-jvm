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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Builds the inverse-relationship graph for a round of entity types, reading
 * from a language-neutral source model.
 *
 * <p>
 * The resolver runs once per processor round: the caller collects the round's
 * entity universe and passes it to
 * {@link #scan(Iterable, EntityGenerationExtensions)}. The returned resolver
 * answers {@link #inversesOf(SourceType)} per target so the query config can
 * register the corresponding filter paths on each entity's filter request.
 * </p>
 *
 * <p>
 * <b>Path-name resolution</b> keeps the user's explicit collection field name
 * as the source of truth: a declared collection on the target side names the
 * inverse path, and only when the target declares none is the path auto-derived
 * from the owner's simple name in lower case with an {@code "s"} suffix.
 * </p>
 *
 * <p>
 * The graph is keyed by <b>qualified name</b>. A {@link SourceType} is a view
 * created per call rather than a canonical instance, so it defines no
 * {@code equals}/{@code hashCode}; keying the map on the type itself would fall
 * back to identity and silently answer "no inverses" for every lookup.
 * </p>
 *
 * {@snippet :
 *
 * SourceInverseRelationshipResolver resolver = SourceInverseRelationshipResolver.scan(roundEntities, extensions);
 *
 * List<SourceInverseRelationship> inverses = resolver.inversesOf(entity);
 * }
 *
 * @author Malcolm Rozé
 * @see    SourceInverseRelationship
 * @since  0.9.0
 */
public final class SourceInverseRelationshipResolver {

    /** Map of target qualified name → inverse relationships pointing at it, in scan order. */
    private final Map<String, List<SourceInverseRelationship>> byTarget;

    /** Conflicts discovered during the scan — the caller surfaces them as compile errors. */
    private final List<Conflict> resolvedConflicts;

    private SourceInverseRelationshipResolver(
        final Map<String, List<SourceInverseRelationship>> byTarget, final List<Conflict> resolvedConflicts) {

        this.byTarget = byTarget;
        this.resolvedConflicts = resolvedConflicts;
    }

    /**
     * Returns an empty resolver, for call sites that have not wired the
     * inverse-relationship pre-pass.
     *
     * @return an empty resolver
     */
    public static SourceInverseRelationshipResolver empty() {

        return new SourceInverseRelationshipResolver(Map.of(), List.of());
    }

    /**
     * Scans the supplied entity universe and builds the inverse graph.
     *
     * @param  entities   the round's entity types; iteration order determines
     *                    the inverse-list order on each target
     * @param  extensions the SPI extension registry, used to classify
     *                    entity-typed properties
     * @return            the resolved inverse graph; conflicts are available
     *                    via {@link #conflicts()}
     */
    public static SourceInverseRelationshipResolver scan(
        final Iterable<? extends SourceType> entities, final EntityGenerationExtensions extensions) {

        Objects.requireNonNull(entities, "entities");
        Objects.requireNonNull(extensions, "extensions");

        final SourceInverseRelationshipScanner.Result result
            = SourceInverseRelationshipScanner.populate(entities, extensions);

        return new SourceInverseRelationshipResolver(freeze(result.byTarget()), List.copyOf(result.conflicts()));
    }

    /**
     * Returns the inverses pointing at the given target entity, in scan order.
     *
     * @param  target the target entity
     * @return        the inverses, or an empty list
     */
    public List<SourceInverseRelationship> inversesOf(final SourceType target) {

        return List.copyOf(byTarget.getOrDefault(target.qualifiedName(), List.of()));
    }

    /**
     * Returns the conflicts discovered during the scan. The caller surfaces
     * each as a compile error and aborts generation.
     *
     * @return the conflict list
     */
    public List<Conflict> conflicts() {

        return List.copyOf(resolvedConflicts);
    }

    private static Map<String, List<SourceInverseRelationship>> freeze(
        final Map<String, List<SourceInverseRelationship>> byTarget) {

        final Map<String, List<SourceInverseRelationship>> frozen = new LinkedHashMap<>(byTarget.size());

        for (final Map.Entry<String, List<SourceInverseRelationship>> entry: byTarget.entrySet()) {

            frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Collections.unmodifiableMap(frozen);
    }

    /**
     * A path-name collision discovered during the scan.
     *
     * @param  target          the target entity whose filter request would
     *                         receive a colliding path
     * @param  conflictingPath the path name that collides
     * @param  ownerSource     the type declaring the relationship that
     *                         produced the collision
     * @param  ownerFieldName  the owner-side field name
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    public record Conflict(SourceType target, String conflictingPath, SourceType ownerSource, String ownerFieldName) {

        // A carrier for one diagnostic; the caller turns it into a compile error.
    }
}
