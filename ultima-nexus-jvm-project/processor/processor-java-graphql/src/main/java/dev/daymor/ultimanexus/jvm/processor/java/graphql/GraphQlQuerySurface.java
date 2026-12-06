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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;

/**
 * The filter and count an entity's GraphQL surface publishes.
 *
 * <p>
 * The GraphQL filter is the same typed {@code {Entity}FilterRequest} the
 * REST transport binds, published as an input type whose fields are the
 * record's components one for one. The resolver binds the argument
 * straight into that record and folds it through
 * {@code toFilterRequest()}, so a criterion means exactly the same thing
 * whichever transport carried it, and the allowlist an entity curates
 * with {@code @Filter} holds on both.
 * </p>
 *
 * <p>
 * The gates mirror the REST surface: the filter exists when the entity's
 * stack runs its list reads through the filter chain, and the count when
 * the stack counts. Both are collection reads, so both also need the
 * GraphQL scope to carry {@link GraphQlOperation#FIND_ALL}: an entity
 * scoped to by-id reads publishes neither.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlQuerySurface query = GraphQlQuerySurface.of(new GraphQlSurface(metadata), queryConfig);
 *
 * boolean counted = query.counted();
 * }
 *
 * @param  filterable             whether the list query takes a filter
 *                                argument.
 * @param  counted                whether a count query is published.
 * @param  inputTypeName          the GraphQL input type the filter is
 *                                published as.
 * @param  countFieldName         the {@code Query} field name of the
 *                                count.
 * @param  filterRecordSimpleName the simple name of the typed filter
 *                                record the argument binds to.
 * @param  fields                 the filter's fields, in the typed
 *                                record's component order; empty when
 *                                the entity is not filterable.
 * @author                        Malcolm Rozé
 * @see                           GraphQlSchemaRenderer
 * @since                         0.9.0
 */
public record GraphQlQuerySurface(
    boolean filterable, boolean counted, String inputTypeName, String countFieldName, String filterRecordSimpleName,
    List<QueryRequestComponent> fields) {

    /** Suffix of the generated filter input type. */
    private static final String FILTER_SUFFIX = "Filter";

    /** Suffix of the generated count field. */
    private static final String COUNT_SUFFIX = "Count";

    /**
     * Validates the components and defensively copies the fields.
     */
    public GraphQlQuerySurface {

        Objects.requireNonNull(inputTypeName, "inputTypeName");
        Objects.requireNonNull(countFieldName, "countFieldName");
        Objects.requireNonNull(filterRecordSimpleName, "filterRecordSimpleName");
        fields = List.copyOf(fields);
    }

    /**
     * Resolves the filter and count the entity publishes over GraphQL.
     *
     * <p>
     * The fields are those of the typed filter record the stack
     * generates: the entity's effective query configuration, narrowed to
     * the row-local criteria when the store is R2DBC, exactly as the
     * record itself is narrowed.
     * </p>
     *
     * @param  surface     the entity's GraphQL surface.
     * @param  queryConfig the entity's resolved query configuration.
     * @return             the published filter and count.
     */
    public static GraphQlQuerySurface of(final GraphQlSurface surface, final QueryConfig queryConfig) {

        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(queryConfig, "queryConfig");
        final EntityMetadata metadata = surface.metadata();
        final QueryConfig effective = QuerySurfaces.effectiveConfig(metadata, queryConfig);
        final QuerySurfaces surfaces = QuerySurfaces.of(metadata, queryConfig);
        // The filter chain an owned page implies is not a declared query surface: it narrows the page and publishes
        // no argument.
        final boolean filterable = surface.carries(GraphQlOperation.FIND_ALL)
            && surfaces.filtered()
            && effective.enabled()
            && !effective.ownedReads();
        final String typeName = surface.typeName();
        List<QueryRequestComponent> fields = List.of();

        if (filterable) {

            fields = QueryRequestComponents.of(BackendFilterShapes.servableOn(effective, metadata));
        }
        return new GraphQlQuerySurface(filterable, filterable && surfaces.counted(), typeName + FILTER_SUFFIX,
            surface.queryFieldName() + COUNT_SUFFIX, effective.filterRequestSimpleName(), fields);
    }
}
