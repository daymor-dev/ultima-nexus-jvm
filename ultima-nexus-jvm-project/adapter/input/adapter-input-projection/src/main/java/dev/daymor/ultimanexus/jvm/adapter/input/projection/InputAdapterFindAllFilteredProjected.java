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

package dev.daymor.ultimanexus.jvm.adapter.input.projection;

import java.io.Serializable;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving a page of projected views filtered
 * by a structured {@link FilterRequest}.
 *
 * <p>
 * {@code InputAdapterFindAllFilteredProjected} extends
 * {@link InputAdapterFindAllProjected} with a filter-aware
 * overload that delegates to an
 * {@link InputPortFindAllFilteredProjected}. The output pipeline
 * inherited from the parent contract translates the resulting
 * {@link Page} of {@link Projection} records into the outbound
 * wire shape.
 * </p>
 *
 * {@snippet :
 * public class CompanySummaryController
 *     implements InputAdapterFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<Page<CompanySummary>, ResponseEntity<?>, ResponseEntity<?>> findAllProjectedOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     projection views.
 * @param  <P>         The {@link Projection} record returned in
 *                     place of the entity.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputAdapterFindAllProjected
 * @see                InputPortFindAllFilteredProjected
 * @since              0.9.0
 */
public interface InputAdapterFindAllFilteredProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, P extends Projection<M>, OUT>
    extends InputAdapterFindAllProjected<I_ADAPTED, M, P, OUT> {

    /**
     * Returns the filter-aware input port used to load pages of
     * projected entities.
     *
     * @return The input port.
     */
    InputPortFindAllFilteredProjected<I_ADAPTED, M, P> getInputPortFindAllFilteredProjected();

    /**
     * Loads the filtered page of projected views by delegating
     * to the input port.
     *
     * @param  filter The structured filter request.
     * @param  query  The page request, ordering, and filter
     *                carrier.
     * @return        A page of projection records.
     */
    default Page<P> findModelPageFilteredProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        return getInputPortFindAllFilteredProjected().findAllProjected(filter, query);
    }

    /**
     * Retrieves a filtered page of projected views by routing the
     * resulting page through the inherited
     * {@link #findAllProjectedOutputAdapters() output adapter}.
     *
     * @param  filter The structured filter request.
     * @param  query  The page request, ordering, and filter
     *                carrier.
     * @return        The outbound response carrying the filtered
     *                page of projection records.
     */
    default OUT findAllProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        final Page<P> page = findModelPageFilteredProjected(filter, query);
        return findAllProjectedOutputAdapters().adapt(page).fold(Function.identity(), Function.identity());
    }
}
