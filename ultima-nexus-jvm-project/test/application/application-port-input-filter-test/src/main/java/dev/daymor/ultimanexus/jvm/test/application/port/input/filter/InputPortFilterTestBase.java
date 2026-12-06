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

package dev.daymor.ultimanexus.jvm.test.application.port.input.filter;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Shared template-method parent for filter-aware input port test
 * contracts.
 *
 * <p>
 * Centralises the {@link FilterRequest}, {@link AggregateRequest},
 * and {@link BulkLimits} fixtures used across the read, count,
 * aggregate, and predicate-driven bulk-write contracts. A
 * concrete test class implementing several of those contracts
 * only needs to supply each fixture once — Java's interface
 * inheritance resolves the diamond unambiguously.
 * </p>
 *
 * {@snippet :
 * class CompanyServiceFilterIT
 *     implements InputPortFindAllFilteredContract<UUID, Company>, InputPortCountFilteredContract<UUID> {
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("name", "Acme"));
 *     }
 *
 *     @Override
 *     public FilterRequest emptyFilter() {
 *
 *         return FilterRequest.empty();
 *     }
 *
 *     @Override
 *     public BulkLimits sampleLimits() {
 *
 *         return BulkLimits.of(100, 100, Map.of(), BulkSafety.OFF);
 *     }
 *
 *     // ... portUnderTest() getters per contract
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FilterRequest
 * @see    AggregateRequest
 * @see    BulkLimits
 * @since  0.9.0
 */
public interface InputPortFilterTestBase {

    /**
     * Returns a {@link FilterRequest} the fixture data set is
     * known to satisfy with at least one matching row. Implement
     * with a non-empty filter such as
     * {@code FilterRequest.of(FilterCriterion.eq("field", value))}.
     *
     * @return A non-empty filter expected to match at least one
     *         persisted row; never {@code null}.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the empty {@link FilterRequest} (matches every
     * row). Default delegates to {@link FilterRequest#empty()}.
     *
     * @return The empty filter request.
     */
    default FilterRequest emptyFilter() {

        return FilterRequest.empty();
    }

    /**
     * Returns a sample {@link AggregateRequest} (projections plus
     * optional GROUP BY clauses) that the fixture data set
     * supports. Only needed by the aggregate contract.
     *
     * @return A sample aggregate request; never {@code null}.
     */
    AggregateRequest sampleAggregate();

    /**
     * Returns the {@link BulkLimits} envelope used by the
     * predicate-driven bulk-write contracts (delete, update,
     * patch).
     *
     * @return A bulk-limits envelope; never {@code null}.
     */
    BulkLimits sampleLimits();
}
