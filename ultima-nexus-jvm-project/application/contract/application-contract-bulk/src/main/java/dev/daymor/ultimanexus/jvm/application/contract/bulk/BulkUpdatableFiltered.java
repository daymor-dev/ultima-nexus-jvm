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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Predicate-driven full-replacement bulk-update capability: apply
 * a template's values to every row matching a structured
 * {@link FilterRequest}, in a single set-based statement.
 *
 * <p>
 * {@code BulkUpdatableFiltered} is one of the three filtered
 * write-side capabilities (alongside
 * {@link BulkPatchableFiltered} and {@link BulkDeletableFiltered})
 * — a service implements exactly the ones whose endpoints it
 * exposes. It is to the write side what
 * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.CountableFiltered}
 * is to the read side: scoped by the same typed filter the read
 * endpoints use. The {@link BulkLimits} argument carries the
 * resolved safety caps (maximum affected rows, whether an
 * explicit filter is required for this operation) so the
 * implementation can short-circuit with a problem response before
 * touching the database; an {@link FilterRequest#empty() empty
 * filter} means "every row", which the limits' filter-required
 * policy may reject.
 * </p>
 *
 * <p>
 * The persistence adapter behind {@link #updateAllFiltered}
 * compiles to one {@code CriteriaUpdate} where possible, falling
 * back to a load-mutate-save loop only when the entity carries
 * cascading relationships, orphan removal, or lifecycle
 * callbacks. The {@link BulkResult#affectedRows()} count is
 * always populated; {@link BulkResult#outcomes()} is empty
 * because a single statement has no per-item granularity.
 * </p>
 *
 * <p>
 * The convenience overload {@link #updateAll(Identifiable, BulkLimits)}
 * delegates to {@link #updateAllFiltered} with
 * {@link FilterRequest#empty()}; a service implementing the
 * primary method therefore answers the unfiltered "apply to the
 * whole table" verb too — subject, as always, to the
 * {@link BulkLimits} policy.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends BulkUpdatableFiltered<UUID, Company> {
 *
 *     @Override
 *     BulkResult<Company> updateAllFiltered(Company template, FilterRequest filter, BulkLimits limits);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The domain-model type whose values the update
 *             applies, and the element type of the outcome.
 * @author     Malcolm Rozé
 * @see        BulkPatchableFiltered
 * @see        BulkDeletableFiltered
 * @see        FilterRequest
 * @see        BulkResult
 * @see        BulkLimits
 * @since      0.9.0
 */
public interface BulkUpdatableFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Applies the values carried by {@code template} to every row
     * matching {@code filter}.
     *
     * @param  template the model carrying the values to set; the
     *                  fields it leaves at their default are not
     *                  written (the adapter may also honour a
     *                  "use the database default" preference for
     *                  absent columns).
     * @param  filter   the structured predicate; use
     *                  {@link FilterRequest#empty()} to target
     *                  every row (subject to {@code limits}).
     * @param  limits   the resolved safety caps.
     * @return          the result envelope with the affected-row
     *                  count; {@link BulkResult#outcomes()} is
     *                  empty.
     */
    BulkResult<M> updateAllFiltered(M template, FilterRequest filter, BulkLimits limits);

    /**
     * Convenience overload applying {@code template} to every row
     * in the table (subject to {@code limits}).
     *
     * @param  template the model carrying the values to set.
     * @param  limits   the resolved safety caps.
     * @return          the result envelope.
     */
    default BulkResult<M> updateAll(final M template, final BulkLimits limits) {

        return updateAllFiltered(template, FilterRequest.empty(), limits);
    }
}
