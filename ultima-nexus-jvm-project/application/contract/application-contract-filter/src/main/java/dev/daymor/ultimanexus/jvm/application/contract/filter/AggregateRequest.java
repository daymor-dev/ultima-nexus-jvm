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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.List;
import java.util.Objects;

/**
 * Framework-neutral aggregate request: an ordered list of
 * {@link AggregateProjection} expressions to compute and an
 * ordered list of dotted property paths to {@code GROUP BY}.
 *
 * <p>
 * Persistence adapters translate the request into their native
 * aggregation language (JPA Criteria
 * {@code multiselect}/{@code groupBy}, jOOQ {@code GROUP BY},
 * raw SQL, ...). The order of {@link #projections()} drives the
 * order of response-row keys; the order
 * of {@link #groupBy()} drives the JPA Criteria
 * {@code groupBy(Expression...)} call site so backends can rely on
 * deterministic SQL for query plan caching.
 * </p>
 *
 * <p>
 * An empty {@link #projections()} is rejected at the
 * adapter boundary — there is no meaningful aggregation without at
 * least one projection. An empty {@link #groupBy()} returns a
 * single-row scalar aggregation (the SQL {@code GROUP BY ()}
 * shape).
 * </p>
 *
 * {@snippet :
 *
 * AggregateRequest request = AggregateRequest.of(
 *     List.of(AggregateProjection.parse("count()"), AggregateProjection.parse("total:revenue.sum()")),
 *     List.of("status", "country"));
 * }
 *
 * @param  projections the ordered aggregate projections.
 * @param  groupBy     the ordered dotted property paths to group on;
 *                     empty for scalar aggregation.
 * @author             Malcolm Rozé
 * @see                AggregateProjection
 * @see                AggregatableFiltered
 * @since              0.9.0
 */
public record AggregateRequest(List<AggregateProjection> projections, List<String> groupBy) {

    /** Shared empty-projection request used as a sentinel. */
    private static final AggregateRequest EMPTY = new AggregateRequest(List.of(), List.of());

    /**
     * Canonical constructor performing null validation and
     * defensively copying both lists.
     */
    public AggregateRequest {

        Objects.requireNonNull(projections, "projections");
        Objects.requireNonNull(groupBy, "groupBy");
        projections = List.copyOf(projections);
        groupBy = List.copyOf(groupBy);
    }

    /**
     * Returns the empty aggregate request — used by code paths
     * that need a non-null sentinel before parsing the wire input.
     *
     * @return the shared empty request.
     */
    public static AggregateRequest empty() {

        return EMPTY;
    }

    /**
     * Creates an aggregate request from its component lists.
     *
     * @param  projections the projections to compute.
     * @param  groupBy     the dotted paths to group on.
     * @return             a new request.
     */
    public static AggregateRequest of(final List<AggregateProjection> projections, final List<String> groupBy) {

        return new AggregateRequest(projections, groupBy);
    }

    /**
     * Returns whether the request defines any projection.
     *
     * @return {@code true} when {@link #projections()} is empty.
     */
    public boolean isEmpty() {

        return projections.isEmpty();
    }
}
