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

package dev.daymor.ultimanexus.jvm.application.port.output.pagination;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for retrieving a page of entities from the
 * persistence layer.
 *
 * <p>
 * {@code OutputPortFindAll} is the outbound contract that the
 * application layer uses to load a page of entities from the
 * persistence backend. The returned {@link Page} carries the
 * rows, the originating {@link PageRequest}, and the
 * totals-on-demand count described by
 * {@link PageRequest#requestTotal()}.
 * </p>
 *
 * <p>
 * Infrastructure adapters implement this interface by translating
 * the {@link FindAllQuery} carrier into their native pagination,
 * ordering, and fetch-graph types and translating the result back
 * into {@link Page}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository extends OutputPortFindAll<UUID, Company>, Repository<Company, UUID> {
 *     // Default method provided by the Spring Data adapter
 *     // translates FindAllQuery into Pageable / Sort /
 *     // EntityGraph and returns a Page<Company>.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        FindAllQuery
 * @see        Page
 * @see        PageRequest
 * @see        Order
 * @see        FetchPlan
 * @since      0.9.0
 */
public interface OutputPortFindAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Retrieves a page of entities matching the given query.
     *
     * <p>
     * The {@link FindAllQuery} carrier wraps the page request,
     * ordering, and {@link FetchPlan} (relationship paths to
     * eagerly fetch). Implementations honour
     * {@link PageRequest#requestTotal()} by skipping the count
     * query when {@code false} and translate
     * {@link FetchPlan#paths()} into the native fetch-graph hint
     * supported by the persistence backend (Spring Data JPA
     * applies it via the fluent-query
     * {@code project(Collection<String>)} call). When
     * {@link FindAllQuery#order()} is {@link Order#unsorted()},
     * the backend chooses a default order (typically by primary
     * key). When {@link FindAllQuery#fetchPlan()} is empty, no
     * eager fetches are applied.
     * </p>
     *
     * @param  query The page request, ordering, and fetch plan.
     * @return       A page of results; never {@code null}. May be
     *               empty when the query produces no rows.
     */
    Page<M> findAll(FindAllQuery<M> query);
}
