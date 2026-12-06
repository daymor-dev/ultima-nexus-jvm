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

package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for retrieving a page of entities matching a
 * structured filter from the persistence layer.
 *
 * <p>
 * {@code OutputPortFindAllFiltered} is the outbound contract
 * that the application layer uses to load a filtered, paginated,
 * ordered slice of entities from the persistence backend. The
 * returned {@link Page} carries the rows, the originating
 * {@link FindAllQuery}, and the totals-on-demand count described
 * by the underlying {@code PageRequest.requestTotal()}.
 * </p>
 *
 * <p>
 * {@code OutputPortFindAllFiltered} extends
 * {@link OutputPortFindAll} so any implementation also satisfies
 * the unfiltered output-port contract — the inherited
 * {@link OutputPortFindAll#findAll(FindAllQuery)} verb is
 * answered by the default method below that delegates to
 * {@link #findAll(FilterRequest, FindAllQuery)} with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * <p>
 * Infrastructure adapters implement this interface by
 * translating {@link FilterRequest} + {@link FindAllQuery} into
 * their native query language (Spring Data
 * {@code Specification<E>}, jOOQ predicates, JPA Criteria, …)
 * and translating the result back into a framework-agnostic
 * {@link Page}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository
 *     extends OutputPortFindAllFiltered<UUID, Company>, JpaSpecificationExecutor<Company> {
 *     // Default method provided by the Spring Data adapter
 *     // translates FilterRequest into Specification<Company>
 *     // and returns a framework Page<Company>.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        FilterRequest
 * @see        FindAllQuery
 * @see        OutputPortFindAll
 * @see        Page
 * @since      0.9.0
 */
public interface OutputPortFindAllFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortFindAll<I, M> {

    /**
     * Retrieves a page of entities matching the given filter,
     * paging, and ordering.
     *
     * <p>
     * An empty {@link FilterRequest#empty()} is treated as
     * "match every row." Implementations are expected to honour
     * the totals flag carried on
     * {@link FindAllQuery#request()} by skipping the count
     * query when the flag is {@code false}.
     * </p>
     *
     * @param  filter The structured predicate; never
     *                {@code null}, but may be empty.
     * @param  query  The page request and ordering directives.
     * @return        A page of matching results; never
     *                {@code null}. May be empty when the query
     *                produces no rows.
     */
    Page<M> findAll(FilterRequest filter, FindAllQuery<M> query);

    /**
     * Routes the inherited unfiltered overload through the
     * filter-aware primary method using
     * {@link FilterRequest#empty()}, so an implementation of
     * {@link #findAll(FilterRequest, FindAllQuery)} automatically
     * answers {@link OutputPortFindAll#findAll(FindAllQuery)}.
     *
     * @param  query The page request, ordering, and fetch plan.
     * @return       A page of matching results; never
     *               {@code null}.
     */
    @Override
    default Page<M> findAll(final FindAllQuery<M> query) {

        return findAll(FilterRequest.empty(), query);
    }
}
