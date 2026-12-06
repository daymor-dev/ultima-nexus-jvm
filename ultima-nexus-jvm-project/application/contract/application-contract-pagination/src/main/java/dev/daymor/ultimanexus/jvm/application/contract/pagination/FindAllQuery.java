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

import java.util.Objects;

/**
 * Combined page-query value pairing a {@link PageRequest}, an
 * {@link Order}, and a {@link FetchPlan}.
 *
 * <p>
 * Pipelines threading a paginated query from the web layer
 * through the adapter and port layers carry this single value so
 * they do not have to transport three parallel values. When the
 * query has no explicit ordering, use {@link Order#unsorted()};
 * when no relationships should be eagerly fetched, use
 * {@link FetchPlan#empty()}. The {@link #of(PageRequest, Order)}
 * factory provides a convenient default that pairs the request
 * and order with {@link FetchPlan#empty()}.
 * </p>
 *
 * {@snippet :
 *
 * FindAllQuery<Company> query
 *     = new FindAllQuery<>(PageRequest.ofSize(20), Order.by(Sort.asc("name")), FetchPlan.empty());
 *
 * FindAllQuery<Company> withFetch
 *     = new FindAllQuery<>(PageRequest.ofSize(20), Order.unsorted(), FetchPlan.of("address"));
 *
 * FindAllQuery<Company> simple = FindAllQuery.of(PageRequest.ofSize(20), Order.unsorted());
 * }
 *
 * @param  request   The page request describing page, size, mode,
 *                   and total-request flag.
 * @param  order     The ordering to apply.
 * @param  fetchPlan The relationship paths to eagerly fetch
 *                   alongside the result rows.
 * @param  <T>       The entity type the ordering is bound to.
 * @author           Malcolm Rozé
 * @see              PageRequest
 * @see              Order
 * @see              FetchPlan
 * @since            0.9.0
 */
public record FindAllQuery<T>(PageRequest request, Order<T> order, FetchPlan fetchPlan) {

    /**
     * Canonical constructor performing null validation.
     */
    public FindAllQuery {

        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(fetchPlan, "fetchPlan");
    }

    /**
     * Creates a query with the given request and order, defaulting
     * the fetch plan to {@link FetchPlan#empty()}.
     *
     * @param  request The page request.
     * @param  order   The ordering to apply.
     * @param  <T>     The entity type the ordering is bound to.
     * @return         A new {@code FindAllQuery} with no eager
     *                 fetches.
     */
    public static <T> FindAllQuery<T> of(final PageRequest request, final Order<T> order) {

        return new FindAllQuery<>(request, order, FetchPlan.empty());
    }

    /**
     * Reinterprets this query against a different ordering-target
     * type, preserving the page request, ordering directives, and
     * fetch plan.
     *
     * <p>
     * The type parameter is phantom — it constrains only the
     * {@link Order} directives, which carry property names rather
     * than values of the target type. A persistence adapter holding
     * a query bound to the application-layer domain type but
     * delegating to a repository method bound to the JPA entity
     * type uses this to bridge the two.
     * </p>
     *
     * {@snippet :
     *
     * FindAllQuery<Company> domainQuery = FindAllQuery.of(PageRequest.ofSize(20), Order.by(Sort.asc("name")));
     *
     * FindAllQuery<CompanyEntity> entityQuery = domainQuery.cast();
     * }
     *
     * @param  <R> the reinterpreted ordering-target type.
     * @return     this query viewed as a {@code FindAllQuery<R>}.
     */
    public <R> FindAllQuery<R> cast() {

        return new FindAllQuery<>(request, order.cast(), fetchPlan);
    }
}
