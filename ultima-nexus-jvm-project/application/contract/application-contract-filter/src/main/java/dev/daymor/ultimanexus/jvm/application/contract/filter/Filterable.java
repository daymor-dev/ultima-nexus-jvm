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

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Pageable;

/**
 * Contract for retrieving a page of entities matching a
 * structured {@link FilterRequest}.
 *
 * <p>
 * {@code Filterable} extends {@link Pageable} with an inbound
 * predicate. The filter is composed by logical conjunction with
 * the paging, ordering and fetch plan carried on
 * {@link FindAllQuery}; an empty {@link FilterRequest} is
 * equivalent to the unfiltered find-all behaviour, so a service
 * implementing {@code Filterable} answers the inherited
 * {@link Pageable#findAll(FindAllQuery)} overload via a default
 * method that delegates to
 * {@link #findAll(FilterRequest, FindAllQuery)} with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Filterable<UUID, Company> {
 *
 *     @Override
 *     Page<Company> findAll(FilterRequest filter, FindAllQuery<Company> query);
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <OUT> The page-element output type.
 * @author       Malcolm Rozé
 * @see          FilterRequest
 * @see          FindAllQuery
 * @see          Pageable
 * @since        0.9.0
 */
public interface Filterable<I extends Comparable<? super I> & Serializable, OUT> extends Pageable<I, OUT> {

    /**
     * Retrieves a page of entities matching the given filter,
     * paging, ordering, and fetch plan.
     *
     * @param  filter The structured predicate; use
     *                {@link FilterRequest#empty()} to match every
     *                row.
     * @param  query  The page request, ordering, and fetch plan.
     * @return        A page of matching results; never
     *                {@code null}.
     */
    Page<OUT> findAll(FilterRequest filter, FindAllQuery<OUT> query);

    /**
     * Routes the inherited paginated overload through the
     * filter-aware primary method using the empty filter, so a
     * {@code Filterable} service automatically answers
     * unfiltered page queries — including the
     * {@link FindAllQuery#fetchPlan()} — without overriding the
     * {@link Pageable} contract.
     */
    @Override
    default Page<OUT> findAll(final FindAllQuery<OUT> query) {

        return findAll(FilterRequest.empty(), query);
    }
}
