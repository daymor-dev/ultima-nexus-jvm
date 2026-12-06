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

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for the predicate-driven full-replacement bulk
 * update against the persistence layer.
 *
 * <p>
 * {@code OutputAdapterUpdateFiltered} implements
 * {@link OutputPortUpdateFiltered} and delegates to a
 * data-source-specific filtered update via
 * {@link #updateSourceFiltered(Identifiable, FilterRequest, BulkLimits)}.
 * An {@link Adaptable} pipeline converts the replacement template
 * from the model representation to the source representation
 * before the call. The {@link FilterRequest} and
 * {@link BulkLimits} are framework-neutral and pass through
 * unchanged, and the returned {@link BulkResult} of a filtered
 * write carries only the affected-row count, so no result-side
 * pipeline is needed.
 * </p>
 *
 * {@snippet :
 * public class MyAdapter implements OutputAdapterUpdateFiltered<UUID, Long, CompanyEntity, Company> {
 *
 *     @Override
 *     public BulkResult<CompanyEntity> updateSourceFiltered(
 *         CompanyEntity template, FilterRequest filter, BulkLimits limits) {
 *
 *         return repository.updateAllFiltered(template, filter, limits);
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
 * @see                OutputPortUpdateFiltered
 * @since              0.9.0
 */
public interface OutputAdapterUpdateFiltered<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortUpdateFiltered<I, M> {

    /**
     * Overwrites every source row matching the filter with the
     * source-side replacement template.
     *
     * @param  template The source-side replacement template.
     * @param  filter   The structured predicate.
     * @param  limits   The resolved per-request safety caps.
     * @return          The outcome envelope (affected-row count).
     */
    BulkResult<S> updateSourceFiltered(S template, FilterRequest filter, BulkLimits limits);

    /**
     * Returns the pipeline that maps the replacement template from
     * the model representation to the source representation.
     *
     * @return The template pipeline; never {@code null}.
     */
    Adaptable<M, S, BulkResult<M>> updateFilteredTemplateAdapters();

    @Override
    default BulkResult<M> updateAllFiltered(final M template, final FilterRequest filter, final BulkLimits limits) {

        return updateFilteredTemplateAdapters().adapt(template).fold(source -> {

            final BulkResult<S> sourceResult = updateSourceFiltered(source, filter, limits);
            return BulkResult.filtered(sourceResult.affectedRows(), sourceResult.idempotencyKey());
        }, result -> result);
    }
}
