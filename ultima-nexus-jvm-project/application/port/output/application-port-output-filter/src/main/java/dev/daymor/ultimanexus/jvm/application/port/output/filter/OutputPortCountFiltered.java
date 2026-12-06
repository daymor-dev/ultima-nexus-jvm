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

import dev.daymor.ultimanexus.jvm.application.contract.filter.CountableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Output port for counting entities matching a structured filter.
 *
 * <p>
 * {@code OutputPortCountFiltered} is the outbound contract that
 * the application layer uses to obtain the row count of entities
 * matching a {@link FilterRequest}. Infrastructure adapters
 * translate the request into their native predicate language
 * (Spring Data {@code Specification}, jOOQ predicates, JPA
 * Criteria, …) and execute the resulting {@code SELECT COUNT(*)}
 * query.
 * </p>
 *
 * <p>
 * The unfiltered {@code count()} verb inherited from
 * {@link CountableFiltered} (via its {@code Countable} parent) is
 * answered by the default method that delegates to
 * {@link #count(FilterRequest)} with {@link FilterRequest#empty()},
 * so a single adapter satisfies both
 * {@code GET /count} and {@code GET /count?...filter...} endpoints.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository extends OutputPortCountFiltered<UUID>, JpaSpecificationExecutor<CompanyEntity> {
 *     // Spring Data adapter translates FilterRequest to Specification.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        CountableFiltered
 * @see        FilterRequest
 * @since      0.9.0
 */
public interface OutputPortCountFiltered<I extends Comparable<? super I> & Serializable> extends CountableFiltered<I> {

    @Override
    default long count() {

        return count(FilterRequest.empty());
    }
}
