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

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Filter-aware aggregation contract: compute a list of named-value
 * rows given an {@link AggregateRequest} and a
 * {@link FilterRequest} that scopes the aggregation to matching
 * rows.
 *
 * <p>
 * Each row in the returned list is a {@link Map} keyed by the
 * group-by paths followed by the projection response keys, in the
 * order they appeared in the request. Values are persistence-
 * native ({@code Long} for {@code COUNT},
 * {@link java.math.BigDecimal} for numeric {@code SUM} /
 * {@code AVG}, the column's native type for {@code MIN} /
 * {@code MAX} and group-by columns). Backed by a
 * {@link java.util.LinkedHashMap} so JSON serializers preserve
 * key order.
 * </p>
 *
 * <p>
 * An empty {@link FilterRequest} (matches every row) is
 * equivalent to "aggregate over the entire table." Implementations
 * compose the filter with the aggregation in a single
 * {@code SELECT} so the aggregate is computed at the database
 * level — there is no row materialisation.
 * </p>
 *
 * {@snippet :
 * public interface SaleService extends AggregatableFiltered<UUID> {
 *
 *     @Override
 *     List<Map<String, Object>> aggregate(AggregateRequest aggregate, FilterRequest filter);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        AggregateRequest
 * @see        FilterRequest
 * @since      0.9.0
 */
public interface AggregatableFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Computes the aggregation defined by {@code aggregate} over
     * the rows matched by {@code filter}.
     *
     * @param  aggregate the aggregate request; must define at
     *                   least one projection.
     * @param  filter    the filter request scoping the rows; use
     *                   {@link FilterRequest#empty()} to aggregate
     *                   over every row.
     * @return           the resulting rows in the order produced by
     *                   the persistence backend; empty when no
     *                   rows match the filter.
     */
    List<Map<String, @Nullable Object>> aggregate(AggregateRequest aggregate, FilterRequest filter);

    /**
     * Convenience overload that aggregates over every row by
     * routing through {@link #aggregate(AggregateRequest, FilterRequest)}
     * with {@link FilterRequest#empty()}.
     *
     * @param  aggregate the aggregate request.
     * @return           the resulting rows.
     */
    default List<Map<String, @Nullable Object>> aggregate(final AggregateRequest aggregate) {

        return aggregate(aggregate, FilterRequest.empty());
    }
}
