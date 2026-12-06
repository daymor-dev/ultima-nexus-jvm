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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Walks a round's entity universe and populates the inverse-relationship graph,
 * reading from a language-neutral source model.
 *
 * <p>
 * The scan runs in two passes: an index pass recording every declared
 * collection-of-entity field, then an owner-walk pass registering an inverse on
 * each relationship target. The declared collection name wins over the
 * auto-derived fallback, so the framework never fights the declared model.
 * </p>
 *
 * <p>
 * A component carrying {@code @Relationship(mappedBy = "...")} is the
 * non-owning side and registers no inverse of its own — but it still appears in
 * the declared-collection index, so its field name becomes the canonical
 * inverse path when the owning counterpart is walked.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceInverseRelationshipScanner {

    /** The {@code @Filter} annotation FQN. */
    private static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** The {@code @Relationship} annotation FQN. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The {@code @Filter#inverseRegister} attribute name. */
    private static final String INVERSE_REGISTER_ATTR = "inverseRegister";

    /** The {@code @Filter#inverseTraversable} attribute name. */
    private static final String INVERSE_TRAVERSABLE_ATTR = "inverseTraversable";

    /** The {@code @Relationship#mappedBy} attribute name. */
    private static final String MAPPED_BY_ATTR = "mappedBy";

    private SourceInverseRelationshipScanner() {

        // Not instantiable
    }

    /**
     * Walks the entity universe and returns the populated graph.
     *
     * @param  entities   the round's entity types
     * @param  extensions the SPI extension registry
     * @return            the populated graph and any discovered conflicts
     */
    static Result populate(final Iterable<? extends SourceType> entities, final EntityGenerationExtensions extensions) {

        final Map<String, Set<String>> declaredFieldsByEntity = new LinkedHashMap<>();

        for (final SourceType entity: entities) {

            declaredFieldsByEntity.put(entity.qualifiedName(), declaredFieldNames(entity));
        }
        final SourceDeclaredCollectionIndex index = SourceDeclaredCollectionIndex.build(entities, extensions);
        final Map<String, List<SourceInverseRelationship>> byTarget = new LinkedHashMap<>();
        final List<SourceInverseRelationshipResolver.Conflict> conflicts = new ArrayList<>();
        final Sink sink = new Sink(declaredFieldsByEntity, byTarget, conflicts);

        for (final SourceType owner: entities) {

            for (final SourceProperty property: owner.properties()) {

                registerInverseFor(owner, property, extensions, index, sink);
            }
        }
        return new Result(byTarget, conflicts);
    }

    private static Set<String> declaredFieldNames(final SourceType entity) {

        final Set<String> names = new LinkedHashSet<>();

        for (final SourceProperty property: entity.properties()) {

            names.add(property.simpleName());
        }
        return Collections.unmodifiableSet(names);
    }

    private static void registerInverseFor(
        final SourceType owner, final SourceProperty property, final EntityGenerationExtensions extensions,
        final SourceDeclaredCollectionIndex index, final Sink sink) {

        if (!readMappedBy(property).isEmpty()) {

            return;
        }
        final ResolvedRelationship resolved = resolveRelationshipTarget(property, extensions);

        if (resolved == null || !readBooleanFlag(property, INVERSE_REGISTER_ATTR, true)) {

            return;
        }
        registerResolvedInverse(owner, property, resolved, index, sink);
    }

    private static void registerResolvedInverse(
        final SourceType owner, final SourceProperty property, final ResolvedRelationship resolved,
        final SourceDeclaredCollectionIndex index, final Sink sink) {

        final SourceType target = resolved.target();
        final ResolvedInverseName resolvedName = resolveInversePathName(owner, target, index);

        if (resolvedName.fromAutoDerive()
            && sink.declaredFieldsByEntity()
                .getOrDefault(target.qualifiedName(), Set.of())
                .contains(resolvedName.name())) {

            return;
        }

        if (collidesWithExistingInverse(sink.byTarget(), target, resolvedName.name())) {

            sink.conflicts()
                .add(new SourceInverseRelationshipResolver.Conflict(target, resolvedName.name(), owner,
                    property.simpleName()));
            return;
        }
        sink.byTarget()
            .computeIfAbsent(target.qualifiedName(), key -> new ArrayList<>())
            .add(new SourceInverseRelationship(owner, property.simpleName(), resolvedName.name(),
                resolved.cardinality(), readBooleanFlag(property, INVERSE_TRAVERSABLE_ATTR, false), true));
    }

    private static ResolvedInverseName resolveInversePathName(
        final SourceType owner, final SourceType target, final SourceDeclaredCollectionIndex index) {

        final String declared = index.findCollectionName(target, owner);

        if (declared == null) {

            // Derived the same way the REST path is, so a two-word entity keeps its word boundary:
            // lowercasing the whole name and appending 's' produced "playlistentrys", a spelling
            // that appears nowhere else in the generated API and that a consumer has to guess.
            return new ResolvedInverseName(NamingConventions.toCollectionFieldName(owner.simpleName()), true);
        }
        return new ResolvedInverseName(declared, false);
    }

    private static @Nullable ResolvedRelationship resolveRelationshipTarget(
        final SourceProperty property, final EntityGenerationExtensions extensions) {

        final Optional<SourceType> direct = SourceEntityTypeDetector.resolveEntityType(property.type(), extensions);

        if (direct.isPresent()) {

            return new ResolvedRelationship(direct.get(), SourceInverseRelationship.Cardinality.MANY_TO_ONE);
        }
        return SourceRelationshipTypes.collectionElement(property.type())
            .flatMap(element -> SourceEntityTypeDetector.resolveEntityType(element, extensions))
            .map(entity -> new ResolvedRelationship(entity, SourceInverseRelationship.Cardinality.MANY_TO_MANY))
            .orElse(null);
    }

    private static boolean collidesWithExistingInverse(
        final Map<String, List<SourceInverseRelationship>> byTarget, final SourceType target, final String name) {

        return byTarget.getOrDefault(target.qualifiedName(), List.of())
            .stream()
            .anyMatch(inverse -> name.equals(inverse.inversePathName()));
    }

    private static String readMappedBy(final SourceProperty property) {

        return property.annotation(RELATIONSHIP_FQN)
            .flatMap(relationship -> relationship.stringValue(MAPPED_BY_ATTR))
            .orElse("");
    }

    private static
        boolean readBooleanFlag(final SourceProperty property, final String attributeName, final boolean defaultValue) {

        final Optional<SourceAnnotation> filter = property.annotation(FILTER_FQN);

        if (filter.isEmpty() || !filter.get().hasAttribute(attributeName)) {

            return defaultValue;
        }
        return filter.get().booleanValue(attributeName).orElse(defaultValue);
    }

    /**
     * The populated graph and the conflicts discovered while building it.
     *
     * @param  byTarget  inverses keyed by target qualified name
     * @param  conflicts the discovered path-name collisions
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record Result(
        Map<String, List<SourceInverseRelationship>> byTarget,
        List<SourceInverseRelationshipResolver.Conflict> conflicts) {

        // A carrier for the two scan outputs.
    }

    /**
     * The mutable state the owner-walk writes into.
     *
     * @param  declaredFieldsByEntity declared field names keyed by entity qualified name
     * @param  byTarget               inverses keyed by target qualified name
     * @param  conflicts              the collision sink
     * @author                        Malcolm Rozé
     * @since                         0.9.0
     */
    private record Sink(
        Map<String, Set<String>> declaredFieldsByEntity, Map<String, List<SourceInverseRelationship>> byTarget,
        List<SourceInverseRelationshipResolver.Conflict> conflicts) {

        // A carrier bundling the three accumulators the walk fills.
    }

    /**
     * The resolved relationship target and its cardinality.
     *
     * @param  target      the target entity
     * @param  cardinality the resolved cardinality
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    private record ResolvedRelationship(SourceType target, SourceInverseRelationship.Cardinality cardinality) {

        // A carrier for the resolved pair.
    }

    /**
     * The resolved inverse path name and whether it was auto-derived.
     *
     * @param  name           the resolved path name
     * @param  fromAutoDerive whether it came from the owner's simple name
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    private record ResolvedInverseName(String name, boolean fromAutoDerive) {

        // A carrier for the resolved pair.
    }
}
