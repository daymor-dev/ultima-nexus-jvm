/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * The aggregate endpoint of an entity as a typed client sees it: whether the server serves it, which fields a request
 * may total and group by, and the filters it binds.
 *
 * <p>
 * Decided by the same rule the server's {@code {Entity}AggregateRequest} record and {@code GET /aggregate} route are
 * emitted by, so a client offers the operation exactly when the route exists and names exactly the fields its
 * allowlists accept: a field the client offered but the server refuses would only surface as a 400 at run time.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ClientAggregateSurface> surface = ClientAggregateSurface.of(metadata, queryConfig);
 * }
 *
 * @param  aggregable the fields a projection may name, sorted.
 * @param  groupable  the fields a request may group by, sorted.
 * @param  filters    the filter query parameters the route binds, the same ones the paged list binds.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
record ClientAggregateSurface(List<String> aggregable, List<String> groupable, List<ClientParameter> filters) {

    /**
     * Copies the lists.
     *
     * @param aggregable the fields a projection may name.
     * @param groupable  the fields a request may group by.
     * @param filters    the filter query parameters.
     */
    ClientAggregateSurface {

        aggregable = List.copyOf(Objects.requireNonNull(aggregable, "aggregable"));
        groupable = List.copyOf(Objects.requireNonNull(groupable, "groupable"));
        filters = List.copyOf(Objects.requireNonNull(filters, "filters"));
    }

    /**
     * Resolves the entity's aggregate endpoint.
     *
     * @param  metadata    the entity.
     * @param  queryConfig the entity's query configuration, as resolved from {@code @Queryable}.
     * @return             the endpoint, or empty when the server serves none.
     */
    static Optional<ClientAggregateSurface> of(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final QueryConfig servable = BackendFilterShapes.servableOn(queryConfig, metadata);
        final boolean declared = metadata.operations().hasAggregate();

        if (servable.enabled() && (servable.aggregateEnabled() || declared)) {

            return Optional.of(new ClientAggregateSurface(sorted(servable.aggregable()), sorted(servable.groupable()),
                ClientOperationPlanner.filterParameters(servable)));
        }

        if (declared) {

            return Optional.of(new ClientAggregateSurface(List.of(), List.of(), ClientOperationPlanner
                .filterParameters(QueryConfig.countOnly(metadata.packageName(), metadata.entitySimpleName()))));
        }
        return Optional.empty();
    }

    private static List<String> sorted(final Collection<String> fields) {

        return fields.stream().sorted().toList();
    }
}
