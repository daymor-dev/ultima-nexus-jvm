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

package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for the predicate-driven partial-update bulk
 * write against the persistence layer.
 *
 * <p>
 * {@code OutputAdapterPatchFiltered} implements
 * {@link OutputPortPatchFiltered} and delegates to a
 * data-source-specific filtered patch via
 * {@link #patchSourceFiltered(Patch, FilterRequest, BulkLimits)}.
 * The {@link Patch} carrier, {@link FilterRequest}, and
 * {@link BulkLimits} are all framework-neutral and pass through
 * unchanged, and the returned {@link BulkResult} of a filtered
 * write carries only the affected-row count, so no
 * representation-translation pipeline is needed — the adapter
 * re-types the source-side result as a model-side one.
 * </p>
 *
 * {@snippet :
 * public class MyAdapter implements OutputAdapterPatchFiltered<UUID, Long, CompanyEntity, Company> {
 *
 *     @Override
 *     public BulkResult<CompanyEntity> patchSourceFiltered(Patch patch, FilterRequest filter, BulkLimits limits) {
 *
 *         return repository.patchAllFiltered(patch, filter, limits);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortPatchFiltered
 * @since              0.9.0
 */
public interface OutputAdapterPatchFiltered<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortPatchFiltered<I, M> {

    /**
     * Applies the patch document to every source row matching the
     * filter.
     *
     * @param  patch  The parsed patch document.
     * @param  filter The structured predicate.
     * @param  limits The resolved per-request safety caps.
     * @return        The outcome envelope (affected-row count).
     */
    BulkResult<S> patchSourceFiltered(Patch patch, FilterRequest filter, BulkLimits limits);

    @Override
    default BulkResult<M> patchAllFiltered(final Patch patch, final FilterRequest filter, final BulkLimits limits) {

        final BulkResult<S> sourceResult = patchSourceFiltered(patch, filter, limits);
        return BulkResult.filtered(sourceResult.affectedRows(), sourceResult.idempotencyKey());
    }
}
