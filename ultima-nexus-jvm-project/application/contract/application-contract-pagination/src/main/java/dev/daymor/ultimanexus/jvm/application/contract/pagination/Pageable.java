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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.readable.ListReadable;

/**
 * Contract for retrieving a page of entities with configurable
 * paging, ordering, and eager-fetch directives.
 *
 * <p>
 * {@code Pageable} is the paginated read-many capability in the
 * Ultima Nexus hexagonal architecture. It refines
 * {@link ListReadable} by adding paging, ordering, and a
 * {@link FetchPlan} to the find-many verb; a service that
 * implements {@code Pageable} automatically satisfies
 * {@code ListReadable} via the {@link #findAll()} default
 * supplied here. The output type {@code OUT} may differ from the
 * domain model (for example, a projection record), allowing
 * future projection-aware ports to share the same contract by
 * substituting the page element type.
 * </p>
 *
 * <p>
 * The sole abstract verb is {@link #findAll(FindAllQuery)} — the
 * {@link FindAllQuery} carrier groups page request, ordering, and
 * fetch plan into a single value so all three travel together
 * through every layer. Programmatic callers that already hold the
 * pieces separately compose them via
 * {@link FindAllQuery#of(PageRequest, Order)} (empty fetch plan)
 * or the canonical {@code FindAllQuery} constructor. Both
 * offset-mode and cursor-mode requests are accepted because
 * {@link PageRequest} is a sealed interface permitting
 * {@link OffsetPageRequest} and {@link CursorPageRequest};
 * implementations choose how to handle each mode.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Pageable<UUID, Company> {
 *
 *     @Override
 *     Page<Company> findAll(FindAllQuery<Company> query);
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <OUT> The page-element output type.
 * @author       Malcolm Rozé
 * @see          ListReadable
 * @see          FindAllQuery
 * @see          PageRequest
 * @see          Order
 * @see          FetchPlan
 * @see          Page
 * @since        0.9.0
 */
public interface Pageable<I extends Comparable<? super I> & Serializable, OUT> extends ListReadable<I, OUT> {

    /**
     * Retrieves a page of entities matching the given query.
     *
     * <p>
     * The {@link FindAllQuery} carrier wraps the page request,
     * the ordering, and the {@link FetchPlan} (relationship paths
     * to eagerly fetch).
     * </p>
     *
     * @param  query The page request, ordering, and fetch plan.
     * @return       A page of results; never {@code null}.
     */
    Page<OUT> findAll(FindAllQuery<OUT> query);

    /**
     * Returns the first {@link ListReadable#DEFAULT_PAGE_CAP}
     * rows in the backend's default order with no eager fetches.
     */
    @Override
    default List<OUT> findAll() {

        return findAll(
            FindAllQuery.of(PageRequest.ofPage(PageRequest.FIRST_PAGE, DEFAULT_PAGE_CAP, false), Order.unsorted()))
            .content();
    }
}
