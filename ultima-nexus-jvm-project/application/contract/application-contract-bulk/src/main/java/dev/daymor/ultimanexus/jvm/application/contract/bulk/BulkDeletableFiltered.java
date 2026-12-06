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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Predicate-driven bulk-delete capability: delete every row
 * matching a structured {@link FilterRequest}, in a single
 * set-based statement.
 *
 * <p>
 * {@code BulkDeletableFiltered} is one of the three filtered
 * write-side capabilities (alongside
 * {@link BulkUpdatableFiltered} and {@link BulkPatchableFiltered})
 * — a service implements exactly the ones whose endpoints it
 * exposes. The {@link BulkLimits} argument carries the resolved
 * safety caps (maximum affected rows, whether an explicit filter
 * is required for this operation) so the implementation can
 * short-circuit with a problem response before touching the
 * database; an {@link FilterRequest#empty() empty filter} means
 * "every row", which the limits' filter-required policy may
 * reject. Because the filtered variant is structurally required
 * by the generated controller signature, the "delete everything"
 * unfiltered verb is the one that needs the explicit
 * {@code confirmEmpty} escape hatch.
 * </p>
 *
 * <p>
 * The persistence adapter behind {@link #deleteAllFiltered}
 * compiles to one {@code CriteriaDelete} where possible, falling
 * back to a load-then-{@code deleteAll} loop only when the entity
 * carries cascading relationships, orphan removal, or lifecycle
 * callbacks. The {@link BulkResult#affectedRows()} count is
 * always populated; {@link BulkResult#outcomes()} is empty
 * because a single statement has no per-item granularity. The
 * element type {@code I} of the returned {@link BulkResult}
 * carries the deleted identifiers when the adapter can report
 * them.
 * </p>
 *
 * <p>
 * The convenience overload {@link #deleteAll(BulkLimits)}
 * delegates to {@link #deleteAllFiltered} with
 * {@link FilterRequest#empty()}; a service implementing the
 * primary method therefore answers the unfiltered "delete the
 * whole table" verb too — subject, as always, to the
 * {@link BulkLimits} policy.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends BulkDeletableFiltered<UUID> {
 *
 *     @Override
 *     BulkResult<UUID> deleteAllFiltered(FilterRequest filter, BulkLimits limits);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable; the
 *             element type of the result envelope's outcomes.
 * @author     Malcolm Rozé
 * @see        BulkUpdatableFiltered
 * @see        BulkPatchableFiltered
 * @see        FilterRequest
 * @see        BulkResult
 * @see        BulkLimits
 * @since      0.9.0
 */
public interface BulkDeletableFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes every row matching {@code filter}.
     *
     * @param  filter the structured predicate; use
     *                {@link FilterRequest#empty()} to target
     *                every row (subject to {@code limits}).
     * @param  limits the resolved safety caps.
     * @return        the result envelope with the affected-row
     *                count; {@link BulkResult#outcomes()} is
     *                empty.
     */
    BulkResult<I> deleteAllFiltered(FilterRequest filter, BulkLimits limits);

    /**
     * Convenience overload deleting every row in the table
     * (subject to {@code limits}).
     *
     * @param  limits the resolved safety caps.
     * @return        the result envelope.
     */
    default BulkResult<I> deleteAll(final BulkLimits limits) {

        return deleteAllFiltered(FilterRequest.empty(), limits);
    }
}
