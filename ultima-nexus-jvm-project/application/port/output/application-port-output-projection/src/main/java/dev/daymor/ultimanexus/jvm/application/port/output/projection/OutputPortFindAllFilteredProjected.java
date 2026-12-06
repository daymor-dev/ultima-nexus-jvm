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

package dev.daymor.ultimanexus.jvm.application.port.output.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for retrieving a page of projected views filtered by
 * a {@link FilterRequest}.
 *
 * <p>
 * {@code OutputPortFindAllFilteredProjected} extends
 * {@link OutputPortFindAllProjected} with a filter-aware overload
 * that translates a framework filter request into a JPA
 * {@code org.springframework.data.jpa.domain.Specification} and
 * applies it to the projection's Criteria query — preserving the
 * exact operator coverage, embeddable-leaf traversal,
 * inverse-side {@code EXISTS} subqueries, and custom-spec layering
 * the entity's regular filtered read uses, so the projection's
 * {@code GET /<entity>/<collection-segment>} endpoint accepts the
 * same {@code ?<field>_<operator>=<value>} query parameters as the
 * full read.
 * </p>
 *
 * <p>
 * The unfiltered overload inherited from
 * {@link OutputPortFindAllProjected} remains available and is what
 * the generated input port and adapter call when the inbound
 * request carries no filter parameters; generated repositories of
 * filterable entities implement both methods. Implementations of
 * non-filterable entities implement {@link OutputPortFindAllProjected}
 * directly.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanySummaryRepository
 *     extends OutputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary>,
 *     Repository<CompanyEntity, UUID> {
 *     // Default method provided by the Spring Data adapter
 *     // composes the filter Specification with any custom spec
 *     // and runs the projection's Criteria query.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllProjected
 * @see        FilterRequest
 * @since      0.9.0
 */
public interface OutputPortFindAllFilteredProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends OutputPortFindAllProjected<I, M, P> {

    /**
     * Retrieves a page of projected views matching the given
     * filter request and query.
     *
     * @param  filter The filter request to translate into a JPA
     *                {@code org.springframework.data.jpa.domain.Specification}.
     * @param  query  The page request, ordering, and filter
     *                carrier.
     * @return        A page of projection records; never
     *                {@code null}. May be empty.
     */
    Page<P> findAllProjected(FilterRequest filter, FindAllQuery<M> query);
}
