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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for retrieving a page of projected views
 * filtered by a structured {@link FilterRequest}.
 *
 * <p>
 * {@code InputPortFindAllFilteredProjected} extends
 * {@link InputPortFindAllProjected} with a filter-aware overload
 * that delegates to an
 * {@link OutputPortFindAllFilteredProjected}. Application services
 * only supply the output port; the unfiltered inherited overload
 * remains available and answers requests with no filter
 * parameters. Generated services for entities whose source carries
 * {@code @Queryable(filterable = true)} implement this port;
 * non-filterable projections implement {@link InputPortFindAllProjected}
 * directly.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanySummaryService
 *     implements InputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final CompanySummaryRepository repository;
 *
 *     @Override
 *     public
 *         OutputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary>
 *         getOutputPortFindAllFilteredProjected() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        InputPortFindAllProjected
 * @see        OutputPortFindAllFilteredProjected
 * @since      0.9.0
 */
public interface InputPortFindAllFilteredProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends InputPortFindAllProjected<I, M, P> {

    /**
     * Returns the filter-aware output port used to load pages of
     * projected entities.
     *
     * @return The output port.
     */
    OutputPortFindAllFilteredProjected<I, M, P> getOutputPortFindAllFilteredProjected();

    /**
     * Retrieves a page of projected views matching the given
     * filter request and query.
     *
     * @param  filter The filter request.
     * @param  query  The page request, ordering, and filter
     *                carrier.
     * @return        A page of projection records; never
     *                {@code null}. May be empty.
     */
    default Page<P> findAllProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        return getOutputPortFindAllFilteredProjected().findAllProjected(filter, query);
    }
}
