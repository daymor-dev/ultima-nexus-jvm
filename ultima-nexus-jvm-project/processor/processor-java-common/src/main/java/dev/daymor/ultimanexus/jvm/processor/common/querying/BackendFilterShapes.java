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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;

/**
 * Narrows a resolved filter surface to the criteria the entity's own backend can
 * render.
 *
 * <p>
 * A filter parameter the backend cannot express is worse than one that is
 * missing. It is documented in the OpenAPI schema, accepted by the binder, and
 * then either ignored — so a filtered read silently answers the whole table — or
 * turned into SQL naming a column that does not exist, and answers a 500.
 * </p>
 *
 * <p>
 * JPA resolves every shape through its criteria API. The relational stores —
 * R2DBC, Spring Data JDBC and jOOQ — render a criterion as a predicate on the
 * table being read, and resolve a criterion that reaches through a relationship
 * in two steps: the related rows are looked up first, and the criterion becomes
 * one on the row's own foreign key or identifier (see
 * {@code RelationshipFilters}). The lookup is a filtered read of the related
 * entity, so they serve the row's own properties and every path that starts at a
 * relationship whose related entity serves one — a leaf of a to-one
 * ({@code department.name}), of a collection element ({@code tags.label}) and
 * of an inverse side ({@code tasks.title}). A collection's cardinality, a basic
 * collection and a path into an embeddable need a join or a column naming rule
 * the relational stores do not apply, so they are removed.
 * </p>
 *
 * {@snippet :
 *
 * QueryConfig servable = BackendFilterShapes.servableOn(queryConfig, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    QueryableProperty.ShapeKind
 * @since  0.9.0
 */
public final class BackendFilterShapes {

    /** The separator of a nested filter path. */
    private static final char SEPARATOR = '.';

    private BackendFilterShapes() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's backend resolves a criterion against the row it reads, looking a related row up
     * in a first step instead of joining it.
     *
     * @param  plan the entity's adapter plan, which names its backend.
     * @return      {@code true} for the relational stores without a join-capable criteria API.
     */
    public static boolean rowLocal(final AdapterPlan plan) {

        return plan.hasR2dbcOutput() || plan.hasJdbcOutput() || plan.hasJooqOutput();
    }

    /**
     * Returns the part of the filter surface the entity's backend can serve.
     *
     * <p>
     * The one place the decision is made: the query request record, the typed
     * client's parameters and the GraphQL filter input all read it, since a
     * surface that disagrees with another offers a filter the server never binds.
     * </p>
     *
     * @param  config   the resolved filter surface.
     * @param  metadata the entity, which names its backend and its relationships.
     * @return          the servable surface.
     */
    public static QueryConfig servableOn(final QueryConfig config, final EntityMetadata metadata) {

        return servableOn(config, metadata.adapterPlan(), lookedUp(config, metadata));
    }

    /**
     * Returns the part of the filter surface a backend can serve for an entity with the given relationships.
     *
     * @param  config        the resolved filter surface.
     * @param  plan          the entity's adapter plan, which names its backend.
     * @param  relationships the property names of the entity's relationships.
     * @return               the servable surface.
     */
    public static
        QueryConfig servableOn(final QueryConfig config, final AdapterPlan plan, final Set<String> relationships) {

        if (rowLocal(plan)) {

            return rowLocalOnly(config, relationships);
        }
        return config;
    }

    /**
     * Returns the configuration with every criterion the relational stores cannot resolve removed.
     *
     * @param  config        the resolved filter surface.
     * @param  relationships the property names of the entity's relationships.
     * @return               the servable surface, or the argument unchanged when nothing had to be removed.
     */
    public static QueryConfig rowLocalOnly(final QueryConfig config, final Set<String> relationships) {

        if (!config.filterEnabled()) {

            return config;
        }
        final List<QueryableProperty> servable = new ArrayList<>(config.properties().size());

        for (final QueryableProperty property: config.properties()) {

            if (isServable(property, relationships)) {

                servable.add(property);
            }
        }

        if (servable.size() == config.properties().size()) {

            return config;
        }
        return config.withProperties(List.copyOf(servable));
    }

    /**
     * Returns the dotted paths {@link #rowLocalOnly} would remove,
     * so a caller can say which declarations are inert on this backend.
     *
     * @param  config   the resolved filter surface.
     * @param  metadata the entity, which names its relationships.
     * @return          the removed paths, in declaration order, without duplicates.
     */
    public static List<String> unservablePaths(final QueryConfig config, final EntityMetadata metadata) {

        final Set<String> relationships = lookedUp(config, metadata);
        final Set<String> removed = new LinkedHashSet<>();

        for (final QueryableProperty property: config.properties()) {

            if (!isServable(property, relationships)) {

                removed.add(property.dottedPath());
            }
        }
        return List.copyOf(removed);
    }

    // A path starts at a relationship only when the related entity serves the filtered read the lookup asks of it.
    private static Set<String> lookedUp(final QueryConfig config, final EntityMetadata metadata) {

        final Set<String> names = metadata.properties()
            .stream()
            .filter(PropertyDescriptor::isRelationship)
            .filter(property -> property.relationship().mapping().targetFilterable())
            .map(PropertyDescriptor::fieldName)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        config.inverses()
            .stream()
            .filter(SourceInverseRelationship::ownerFilterable)
            .map(SourceInverseRelationship::inversePathName)
            .forEach(names::add);
        return Set.copyOf(names);
    }

    private static String firstSegment(final String path) {

        final int dot = path.indexOf(SEPARATOR);

        if (dot < 0) {

            return path;
        }
        return path.substring(0, dot);
    }

    private static boolean isServable(final QueryableProperty property, final Set<String> relationships) {

        final String path = property.dottedPath();
        final int dot = path.indexOf(SEPARATOR);

        return switch (property.shapeKind()) {

            case SCALAR -> dot < 0 || relationships.contains(firstSegment(path));
            case COLLECTION_ELEMENT -> dot > 0 && relationships.contains(firstSegment(path));
            case INVERSE_RELATION -> relationships.contains(firstSegment(path));
            case COLLECTION_ATTRIBUTE -> false;
        };
    }
}
