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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;

/**
 * Resolves the filters a generated list offers from {@code @ListView(filterable)} and the filter surface the
 * entity's backend serves.
 *
 * <p>
 * A list filter is only as real as the parameter behind it: a chip that sends a parameter the server does not bind
 * narrows nothing, and the viewer is told the list is filtered when it is not. So every facet is matched against
 * the servable filter surface — the one the query request, the typed client and the GraphQL input are all built
 * from — and a declared filter without its parameter is a problem the build reports, never a control that silently
 * does nothing.
 * </p>
 *
 * {@snippet :
 *
 * ListFacets.Resolution resolution = ListFacets.resolve(view, BackendFilterShapes.servableOn(config, metadata));
 * resolution.problems().forEach(problem -> environment.error(problem, source));
 * }
 *
 * @author Malcolm Rozé
 * @see    ListFacet
 * @since  0.9.0
 */
public final class ListFacets {

    /** The operator every facet filters with: any of the chosen values. */
    private static final String IN = "IN";

    private ListFacets() {

        // Not instantiable
    }

    /**
     * Resolves the list's facets.
     *
     * @param  view     the entity's frontend view model.
     * @param  servable the filter surface the entity's backend serves.
     * @return          the facets in {@code @ListView(filterable)} order, and a problem for each declared filter
     *                  that cannot be offered.
     */
    public static Resolution resolve(final FrontendViewModel view, final QueryConfig servable) {

        final List<ListFacet> facets = new ArrayList<>();
        final List<String> problems = new ArrayList<>();
        final List<QueryRequestComponent> components = componentsOf(servable);

        for (final String name: view.shape().filterable()) {

            view.fields()
                .stream()
                .filter(field -> field.name().equals(name))
                .findFirst()
                .ifPresent(field -> resolveOne(field, components, facets, problems));
        }
        return new Resolution(facets, problems);
    }

    private static List<QueryRequestComponent> componentsOf(final QueryConfig servable) {

        if (servable.filterEnabled()) {

            return QueryRequestComponents.of(servable);
        }
        return List.of();
    }

    private static void resolveOne(
        final FrontendFieldModel field, final List<QueryRequestComponent> components, final List<ListFacet> facets,
        final List<String> problems) {

        final Optional<ListFacet.Kind> kind = kindOf(field);

        if (kind.isEmpty()) {

            problems.add(named(field)
                + "is neither an enum nor a relationship. A list filter offers a choice of values, so it takes an"
                + " enum field or a relationship; remove it from filterable.");
            return;
        }
        final String path = new ListFacet(field, kind.get(), "", field.type()).path();
        final Optional<QueryRequestComponent> parameter = components.stream()
            .filter(component -> IN.equals(component.operator()) && path.equals(component.dottedPath()))
            .findFirst();

        if (parameter.isEmpty()) {

            problems.add(named(field)
                + "needs an IN filter on "
                + path
                + ", which the entity does not serve. "
                + remedyFor(field, kind.get()));
            return;
        }
        facets.add(new ListFacet(field, kind.get(), parameter.get().name(), elementOf(parameter.get().type())));
    }

    private static Optional<ListFacet.Kind> kindOf(final FrontendFieldModel field) {

        ListFacet.Kind kind = null;

        if (field.link().toOne()) {

            kind = ListFacet.Kind.TO_ONE;
        } else if (field.link().toMany()) {

            kind = ListFacet.Kind.TO_MANY;
        } else if (field.isEnum()) {

            kind = ListFacet.Kind.ENUM;
        }
        return Optional.ofNullable(kind);
    }

    private static String remedyFor(final FrontendFieldModel field, final ListFacet.Kind kind) {

        return switch (kind) {

            case ENUM -> "Make it filterable with @Filter on "
                + field.name()
                + " or @Queryable(filterable = true) on the entity.";
            case TO_ONE
                -> "Add @Filter to " + field.name() + ", which exposes the relationship's identifier as a" + " filter.";
            case TO_MANY -> "Add @Filter(traversable = true) to "
                + field.name()
                + ". Only @PersistJpa can filter a"
                + " collection; the relational stores filter on the columns of the table they read.";
        };
    }

    private static String named(final FrontendFieldModel field) {

        return "@ListView(filterable) names \"" + field.name() + "\", which ";
    }

    private static TypeName elementOf(final TypeName listType) {

        if (listType instanceof final ParameterizedTypeName parameterized && !parameterized.typeArguments.isEmpty()) {

            return parameterized.typeArguments.getFirst();
        }
        return listType;
    }

    /**
     * The facets a list offers, and why any declared filter could not be offered.
     *
     * @param  facets   the facets, in declaration order.
     * @param  problems one sentence per declared filter that cannot be offered, naming the fix.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record Resolution(List<ListFacet> facets, List<String> problems) {

        /**
         * Canonical constructor copying both lists, so a resolution cannot change after it is made.
         *
         * @param facets   the facets.
         * @param problems the problems.
         */
        public Resolution {

            facets = List.copyOf(facets);
            problems = List.copyOf(problems);
        }
    }
}
