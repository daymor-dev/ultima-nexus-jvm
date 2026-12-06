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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

/**
 * The leaf names a projection record component may carry on a
 * given entity, each mapped to its dotted entity-graph path plus
 * the set of {@code *ToOne} relationship prefixes that path crosses
 * (so the runtime helper can emit one {@code LEFT JOIN} per
 * crossed relationship and preserve rows whose nullable
 * {@code *ToOne} target is {@code null}).
 *
 * <p>
 * Three resolution paths, tried in order:
 * </p>
 * <ol>
 * <li><b>Direct leaf</b>: the entity's {@code id}; every scalar
 * property; every embeddable leaf flattened to camelConcat
 * ({@code addressCity} → {@code address.city}, with arbitrary
 * embeddable nesting since {@code QueryConfig} already walks
 * embeddable trees recursively); the {@code id} of every singular
 * relationship ({@code companyId} → {@code company.id}, no join
 * needed — resolved through the foreign key column).</li>
 * <li><b>Multi-hop traversal</b>: when the source entity opts a
 * relationship into the filter surface via
 * {@code @Filter(traversable = true)}, every dotted scalar path
 * the filter exposes also becomes a valid projection leaf with the
 * same camelConcat name. {@code Department.company:
 * @Filter(traversable = true) Company} makes
 * {@code companyName} project to {@code company.name} (joining
 * {@code company}); chaining
 * {@code Company.headquarters: @Filter(traversable = true) Country}
 * makes {@code companyHeadquartersCity} project to
 * {@code company.headquarters.city} (joining {@code company} and
 * {@code company.headquarters}). The same opt-in governs both
 * filters and projections, so the surfaces stay in sync.</li>
 * <li><b>Convention guess</b>: a component whose name begins with
 * a singular relationship name plus an upper-case letter resolves
 * by convention — {@code companyName} (when {@code company} is
 * {@code *ToOne}) maps to {@code company.name} even when the user
 * has not opted into traversable filtering. A query that names a
 * non-existent target leaf fails at query-compile time. This path
 * is the historical one-hop fallback for entities whose owners do
 * not want to expose the relationship in the filter surface.</li>
 * </ol>
 *
 * <p>
 * A component naming a collection ({@code *ToMany}) relationship
 * is not projectable.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionLeafCatalogue catalogue = ProjectionLeafCatalogue.of(metadata, queryConfig);
 *
 * ResolvedLeaf leaf = catalogue.resolve("companyHeadquartersCity"); // selectExpression="company.headquarters.city",
 *                                                                   // joinPaths=[company, company.headquarters]
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.AvoidInstantiatingObjectsInLoops"
})
public final class ProjectionLeafCatalogue {

    /** Alias used as the head segment when a leaf resolves through the entity root (no join). */
    private static final String ROOT_ALIAS = "c";

    /** Path-segment separator used by every dotted path in this catalogue. */
    private static final char PATH_SEPARATOR = '.';

    /** Identity property name used by the {@code <rel>.id} foreign-key shortcut. */
    private static final String ID_PROPERTY = "id";

    /** Component name → resolved leaf for the directly projectable leaves, in declaration order. */
    private final Map<String, ResolvedLeaf> directLeavesByName;

    /** Names of singular ({@code *ToOne}) relationships on the entity. */
    private final Set<String> toOneRelationshipNames;

    /** Names of collection ({@code *ToMany}) relationships on the entity. */
    private final Set<String> toManyRelationshipNames;

    private ProjectionLeafCatalogue(
        final Map<String, ResolvedLeaf> directLeavesByName, final Set<String> toOneRelationshipNames,
        final Set<String> toManyRelationshipNames) {

        this.directLeavesByName = directLeavesByName;
        this.toOneRelationshipNames = toOneRelationshipNames;
        this.toManyRelationshipNames = toManyRelationshipNames;
    }

    /**
     * Builds the catalogue for the given entity using only its
     * {@link EntityMetadata} — no {@code @Filter(traversable = true)}
     * multi-hop paths are exposed.
     *
     * @param  metadata the entity metadata
     * @return          the leaf catalogue
     */
    public static ProjectionLeafCatalogue of(final EntityMetadata metadata) {

        return of(metadata, QueryConfig.disabled());
    }

    /**
     * Builds the catalogue for the given entity, additionally
     * registering every dotted scalar path the entity's
     * {@link QueryConfig} exposes via
     * {@code @Filter(traversable = true)} as a multi-hop projection
     * leaf with the camel-concatenated component name. The same
     * opt-in governs both the filter surface and the projection
     * surface so the two stay in sync.
     *
     * @param  metadata    the entity metadata
     * @param  queryConfig the resolved query config (use
     *                     {@link QueryConfig#disabled()} to skip
     *                     the multi-hop registrations)
     * @return             the leaf catalogue
     */
    public static ProjectionLeafCatalogue of(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final Map<String, ResolvedLeaf> direct = new LinkedHashMap<>();
        final Set<String> toOne = new LinkedHashSet<>();
        final Set<String> toMany = new LinkedHashSet<>();
        direct.put(ID_PROPERTY, new ResolvedLeaf(ROOT_ALIAS + PATH_SEPARATOR + ID_PROPERTY, Set.of()));
        addProperties(metadata.properties(), metadata, direct, toOne, toMany);
        addProperties(metadata.parentProperties(), metadata, direct, toOne, toMany);
        addQueryConfigMultiHopPaths(queryConfig, toOne, direct);
        return new ProjectionLeafCatalogue(Collections.unmodifiableMap(direct), Collections.unmodifiableSet(toOne),
            Collections.unmodifiableSet(toMany));
    }

    private static void addProperties(
        final List<PropertyDescriptor> properties, final EntityMetadata metadata,
        final Map<String, ResolvedLeaf> direct, final Set<String> toOne, final Set<String> toMany) {

        for (final PropertyDescriptor property: properties) {

            if (property.isRelationship()) {

                classifyRelationship(property, direct, toOne, toMany);
            } else if (property.isEmbeddable() || property.isAutoEmbeddable()) {

                addEmbeddableLeaves(property, metadata, direct);
            } else {

                final String name = property.fieldName();
                direct.put(name, new ResolvedLeaf(ROOT_ALIAS + PATH_SEPARATOR + name, Set.of()));
            }
        }
    }

    private static void classifyRelationship(
        final PropertyDescriptor property, final Map<String, ResolvedLeaf> direct, final Set<String> toOne,
        final Set<String> toMany) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship.isToOne()) {

            toOne.add(property.fieldName());
            final String component = camelConcat(property.fieldName(), ID_PROPERTY);
            direct.put(component, new ResolvedLeaf(
                ROOT_ALIAS + PATH_SEPARATOR + property.fieldName() + PATH_SEPARATOR + ID_PROPERTY, Set.of()));
        } else {

            toMany.add(property.fieldName());
        }
    }

    private static void addEmbeddableLeaves(
        final PropertyDescriptor property, final EntityMetadata metadata, final Map<String, ResolvedLeaf> direct) {

        final EmbeddableTypeInfo match = findEmbeddable(property, metadata);

        if (match == null) {

            return;
        }

        for (final PropertyDescriptor leaf: match.properties()) {

            final String component = camelConcat(property.fieldName(), leaf.fieldName());
            direct.put(component, new ResolvedLeaf(
                ROOT_ALIAS + PATH_SEPARATOR + property.fieldName() + PATH_SEPARATOR + leaf.fieldName(), Set.of()));
        }
    }

    private static @Nullable
        EmbeddableTypeInfo findEmbeddable(final PropertyDescriptor property, final EntityMetadata metadata) {

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            if (info.sourceTypeName().equals(property.type())) {

                return info;
            }
        }
        return null;
    }

    private static void addQueryConfigMultiHopPaths(
        final QueryConfig queryConfig, final Set<String> toOne, final Map<String, ResolvedLeaf> direct) {

        for (final QueryableProperty queryable: queryConfig.properties()) {

            if (queryable.shapeKind() != QueryableProperty.ShapeKind.SCALAR) {

                continue;
            }
            final String dottedPath = queryable.dottedPath();
            final int firstDot = dottedPath.indexOf(PATH_SEPARATOR);

            if (firstDot < 0) {

                continue;
            }
            final String head = dottedPath.substring(0, firstDot);

            if (!toOne.contains(head)) {

                continue;
            }
            final String component = componentNameFor(dottedPath);

            if (direct.containsKey(component)) {

                continue;
            }
            direct.put(component, new ResolvedLeaf(dottedPath, joinPathsFor(dottedPath)));
        }
    }

    private static String componentNameFor(final String dottedPath) {

        final String[] segments = dottedPath.split("\\.");
        final StringBuilder name = new StringBuilder(dottedPath.length());
        name.append(segments[0]);

        for (int idx = 1; idx < segments.length; idx++) {

            name.append(Character.toUpperCase(segments[idx].charAt(0)))
                .append(segments[idx], 1, segments[idx].length());
        }
        return name.toString();
    }

    private static Set<String> joinPathsFor(final String dottedPath) {

        final Set<String> joins = new LinkedHashSet<>();
        int separator = dottedPath.indexOf(PATH_SEPARATOR);

        while (separator > 0) {

            joins.add(dottedPath.substring(0, separator));
            final int next = dottedPath.indexOf(PATH_SEPARATOR, separator + 1);

            if (next < 0) {

                break;
            }
            separator = next;
        }
        return joins;
    }

    /**
     * Resolves a component name to its select expression and join
     * paths, trying — in order — direct leaves, the convention
     * one-hop fallback for {@code *ToOne} relationship prefixes,
     * and {@code null} when nothing matches.
     *
     * <p>
     * The convention fallback (a component name like
     * {@code companyName} when {@code company} is {@code *ToOne}
     * but no {@code @Filter(traversable = true)} opt-in registered
     * the deeper path) preserves the historical one-hop behaviour
     * for entities whose owners have not opted the relationship
     * into the filter surface; queries naming a non-existent target
     * leaf fail at query-compile time.
     * </p>
     *
     * @param  componentName the record component name
     * @return               the resolved leaf, or {@code null} when
     *                       the name does not project
     */
    public @Nullable ResolvedLeaf resolve(final String componentName) {

        final ResolvedLeaf direct = directLeavesByName.get(componentName);

        if (direct != null) {

            return direct;
        }
        final String relationship = toOneRelationshipPrefixOf(componentName);

        if (relationship == null) {

            return null;
        }
        final String targetLeaf = decapitalise(componentName.substring(relationship.length()));
        return new ResolvedLeaf(relationship + PATH_SEPARATOR + targetLeaf, Set.of(relationship));
    }

    /**
     * Returns whether {@code componentName} resolves to a
     * projection leaf. Equivalent to
     * {@code resolve(componentName) != null}.
     *
     * @param  componentName the record component name
     * @return               {@code true} when the catalogue can
     *                       resolve the name
     */
    public boolean canResolve(final String componentName) {

        return resolve(componentName) != null;
    }

    /**
     * Returns the longest singular ({@code *ToOne}) relationship
     * name that is a prefix of {@code componentName} followed by
     * an uppercase letter, or {@code null} when none is. Used by
     * the precondition's diagnostic for components that name a
     * relationship but no resolvable leaf.
     *
     * @param  componentName the record component name
     * @return               the matching relationship name, or
     *                       {@code null}
     */
    public @Nullable String toOneRelationshipPrefixOf(final String componentName) {

        return relationshipPrefixOf(componentName, toOneRelationshipNames);
    }

    /**
     * Returns the longest collection ({@code *ToMany})
     * relationship name that is a prefix of {@code componentName}
     * followed by an uppercase letter, or {@code null} when none
     * is.
     *
     * @param  componentName the record component name
     * @return               the matching relationship name, or
     *                       {@code null}
     */
    public @Nullable String toManyRelationshipPrefixOf(final String componentName) {

        return relationshipPrefixOf(componentName, toManyRelationshipNames);
    }

    private static @Nullable
        String relationshipPrefixOf(final String componentName, final Set<String> relationshipNames) {

        String best = null;

        for (final String relationshipName: relationshipNames) {

            if (componentName.length() > relationshipName.length()
                && componentName.startsWith(relationshipName)
                && Character.isUpperCase(componentName.charAt(relationshipName.length()))
                && (best == null || relationshipName.length() > best.length())) {

                best = relationshipName;
            }
        }
        return best;
    }

    /**
     * Returns the directly projectable leaves keyed by their
     * camelConcat component name, in declaration order.
     *
     * <p>
     * Iteration order matches the order leaves are discovered when
     * building the catalogue: the entity's id, then own properties,
     * then parent properties, then any multi-hop {@code QueryConfig}
     * paths. The convention one-hop fallback for {@code *ToOne}
     * relationship-prefixed component names is <i>not</i> included
     * here — only leaves the catalogue can resolve without inferring
     * a target attribute. Code generators that need the full
     * registry of accepted field names walk this map.
     * </p>
     *
     * @return the component-name → resolved-leaf map; immutable;
     *         iteration order preserved
     */
    public Map<String, ResolvedLeaf> directLeaves() {

        return Collections.unmodifiableMap(directLeavesByName);
    }

    /**
     * Returns the comma-joined list of directly projectable leaf
     * names plus the singular relationship names, for use in
     * diagnostics.
     *
     * @return the available names, comma-separated
     */
    public String availableNames() {

        final Set<String> all = new LinkedHashSet<>(directLeavesByName.keySet());
        all.addAll(toOneRelationshipNames);
        return String.join(", ", all);
    }

    private static String camelConcat(final String head, final String tail) {

        if (tail.isEmpty()) {

            return head;
        }
        return head + Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
    }

    private static String decapitalise(final String value) {

        if (value.isEmpty()) {

            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }

    /**
     * One projection-leaf resolution: the dotted JPQL-style path
     * (no {@code c.} prefix when the head segment is a join alias),
     * plus the set of {@code *ToOne} dotted prefixes the path
     * crosses (each prefix becomes one {@code LEFT JOIN} in the
     * runtime helper). Empty {@link #joinPaths()} means the path is
     * pure-scalar / pure-embeddable and the runtime helper resolves
     * it via {@code path.get(...)} chaining off the root with no
     * joins (and the {@link #selectExpression()} starts with the
     * root alias {@code c}).
     *
     * @param  selectExpression the JPQL-style dotted path
     * @param  joinPaths        the set of dotted {@code *ToOne}
     *                          prefixes the path crosses, in
     *                          declaration order; possibly empty
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record ResolvedLeaf(String selectExpression, Set<String> joinPaths) {

        /**
         * Canonical constructor performing null validation and
         * defensively copying {@code joinPaths}.
         *
         * @param selectExpression the JPQL-style dotted path
         * @param joinPaths        the set of dotted {@code *ToOne}
         *                         prefixes the path crosses
         */
        public ResolvedLeaf {

            Objects.requireNonNull(selectExpression, "selectExpression");
            Objects.requireNonNull(joinPaths, "joinPaths");
            joinPaths = Collections.unmodifiableSet(new LinkedHashSet<>(joinPaths));
        }
    }
}
