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

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortAggregateFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortAggregateFiltered} implementations.
 *
 * <p>
 * Verifies that the port produces aggregate rows ({@code GROUP BY}
 * grouping plus aggregate function values) for a non-empty filter
 * and that an empty filter aggregates every row.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class SaleServiceAggregateFilteredTest implements InputPortAggregateFilteredContract<UUID> {
 *
 *     @Override
 *     public InputPortAggregateFiltered<UUID> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("region", "EU"));
 *     }
 *
 *     @Override
 *     public AggregateRequest sampleAggregate() {
 *
 *         return AggregateRequest.of(List.of(AggregateProjection.sum("amount", "total")), List.of("region"));
 *     }
 *
 *     @Override
 *     public BulkLimits sampleLimits() {
 *
 *         return BulkLimits.of(100, 100, Map.of(), BulkSafety.OFF);
 *     }
 *
 *     @Override
 *     public List<Map<String, Object>> expectedFilteredAggregates() {
 *
 *         return List.of(Map.of("region", "EU", "total", 1500L));
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        InputPortAggregateFiltered
 * @since      0.9.0
 */
public interface InputPortAggregateFilteredContract<I extends Comparable<? super I> & Serializable>
    extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortAggregateFiltered} instance
     * under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortAggregateFiltered<I> portUnderTest();

    /**
     * Returns the aggregate rows expected for
     * {@link #sampleAggregate()} combined with
     * {@link #matchingFilter()}.
     *
     * @return The expected aggregate result set.
     */
    List<Map<String, @Nullable Object>> expectedFilteredAggregates();

    @Test
    @DisplayName("Should return aggregate rows matching filter")
    default void shouldReturnAggregatesWhenFilterIsNonEmpty() {

        // Arrange
        final AggregateRequest aggregate = sampleAggregate();
        final FilterRequest filter = matchingFilter();

        // Act
        final List<Map<String, @Nullable Object>> actual = portUnderTest().aggregate(aggregate, filter);

        // Assert
        assertThat(actual).containsExactlyElementsOf(expectedFilteredAggregates());
    }
}
