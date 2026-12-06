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

package dev.daymor.ultimanexus.jvm.test.application.port.output.filter;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortAggregateFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortAggregateFiltered} implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, the {@link AggregateRequest} to run, the
 * {@link FilterRequest} that scopes the aggregation, and the
 * expected number of result rows. The default test methods verify
 * that the port returns aggregated rows for the filtered subset
 * and that an empty filter aggregates every row.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class SaleOutputPortAggregateFilteredTest implements OutputPortAggregateFilteredContract<UUID> {
 *
 *     private final OutputPortAggregateFiltered<UUID> port = ...;
 *
 *     @Override
 *     public OutputPortAggregateFiltered<UUID> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public AggregateRequest aggregateRequest() {
 *
 *         return AggregateRequest.of(List.of(AggregateProjection.count("id", "total")), List.of("region"));
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("active", true));
 *     }
 *
 *     @Override
 *     public int expectedFilteredRowCount() {
 *
 *         return 2;
 *     }
 *
 *     @Override
 *     public int expectedUnfilteredRowCount() {
 *
 *         return 4;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @author     Malcolm Rozé
 * @see        OutputPortAggregateFiltered
 * @since      0.9.0
 */
public interface OutputPortAggregateFilteredContract<I extends Comparable<? super I> & Serializable> {

    /**
     * Returns the {@link OutputPortAggregateFiltered} instance
     * under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortAggregateFiltered<I> portUnderTest();

    /**
     * Returns the {@link AggregateRequest} the port should
     * execute. It must define at least one projection so the
     * default test methods receive non-empty rows.
     *
     * @return The aggregate request; never {@code null}.
     */
    AggregateRequest aggregateRequest();

    /**
     * Returns the {@link FilterRequest} that scopes the
     * aggregation to a known subset of fixture rows.
     *
     * @return A scoping filter; never {@code null}.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the number of result rows the aggregation is
     * expected to produce when {@link #matchingFilter()} is
     * applied.
     *
     * @return The expected filtered result row count.
     */
    int expectedFilteredRowCount();

    /**
     * Returns the number of result rows the aggregation is
     * expected to produce when {@link FilterRequest#empty()} is
     * applied.
     *
     * @return The expected unfiltered result row count.
     */
    int expectedUnfilteredRowCount();

    @Test
    @DisplayName("Should return aggregated rows for the matching filter")
    default void shouldReturnAggregatedRowsMatchingFilter() {

        // Act
        final List<Map<String, Object>> rows = portUnderTest().aggregate(aggregateRequest(), matchingFilter());

        // Assert
        assertThat(rows).isNotNull();
        assertThat(rows).hasSize(expectedFilteredRowCount());
    }

    @Test
    @DisplayName("Should aggregate every row when filter is empty")
    default void shouldAggregateAllRowsWhenFilterIsEmpty() {

        // Act
        final List<Map<String, Object>> rows = portUnderTest().aggregate(aggregateRequest(), FilterRequest.empty());

        // Assert
        assertThat(rows).isNotNull();
        assertThat(rows).hasSize(expectedUnfilteredRowCount());
    }
}
