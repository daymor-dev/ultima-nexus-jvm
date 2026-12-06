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
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Predicate-driven partial-update bulk capability: apply a
 * {@link Patch} document to every row matching a structured
 * {@link FilterRequest}.
 *
 * <p>
 * {@code BulkPatchableFiltered} is one of the three filtered
 * write-side capabilities (alongside
 * {@link BulkUpdatableFiltered} and {@link BulkDeletableFiltered})
 * — a service implements exactly the ones whose endpoints it
 * exposes. The {@link BulkLimits} argument carries the resolved
 * safety caps (maximum affected rows, whether an explicit filter
 * is required for this operation) so the implementation can
 * short-circuit with a problem response before touching the
 * database; an {@link FilterRequest#empty() empty filter} means
 * "every row", which the limits' filter-required policy may
 * reject.
 * </p>
 *
 * <p>
 * The persistence adapter behind {@link #patchAllFiltered}
 * compiles to one {@code CriteriaUpdate} when the {@link Patch}
 * resolves to a flat scalar {@code SET} clause (see
 * {@link PatchApplier#asScalarAssignments(Patch)}), falling back
 * to a load-mutate-save loop when the patch touches collections,
 * nested objects, cascading relationships, or RFC-6902
 * structural operations. The {@link BulkResult#affectedRows()}
 * count is always populated; {@link BulkResult#outcomes()} is
 * empty because a single statement has no per-item granularity.
 * </p>
 *
 * <p>
 * The convenience overload {@link #patchAll(Patch, BulkLimits)}
 * delegates to {@link #patchAllFiltered} with
 * {@link FilterRequest#empty()}; a service implementing the
 * primary method therefore answers the unfiltered "apply to the
 * whole table" verb too — subject, as always, to the
 * {@link BulkLimits} policy.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends BulkPatchableFiltered<UUID, Company> {
 *
 *     @Override
 *     BulkResult<Company> patchAllFiltered(Patch patch, FilterRequest filter, BulkLimits limits);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The domain-model type the patch operates on, and
 *             the element type of the outcome.
 * @author     Malcolm Rozé
 * @see        BulkUpdatableFiltered
 * @see        BulkDeletableFiltered
 * @see        Patch
 * @see        PatchApplier#asScalarAssignments(Patch)
 * @see        FilterRequest
 * @see        BulkResult
 * @see        BulkLimits
 * @since      0.9.0
 */
public interface BulkPatchableFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Applies {@code patch} to every row matching {@code filter}.
     *
     * @param  patch  the partial-update document (any of the
     *                three {@link Patch} shapes).
     * @param  filter the structured predicate; use
     *                {@link FilterRequest#empty()} to target
     *                every row (subject to {@code limits}).
     * @param  limits the resolved safety caps.
     * @return        the result envelope with the affected-row
     *                count; {@link BulkResult#outcomes()} is
     *                empty.
     */
    BulkResult<M> patchAllFiltered(Patch patch, FilterRequest filter, BulkLimits limits);

    /**
     * Convenience overload applying {@code patch} to every row in
     * the table (subject to {@code limits}).
     *
     * @param  patch  the partial-update document.
     * @param  limits the resolved safety caps.
     * @return        the result envelope.
     */
    default BulkResult<M> patchAll(final Patch patch, final BulkLimits limits) {

        return patchAllFiltered(patch, FilterRequest.empty(), limits);
    }
}
