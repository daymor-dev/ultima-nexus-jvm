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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortCountFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortCountFiltered} implementations.
 *
 * <p>
 * Verifies that the port returns the number of rows matching a
 * non-empty filter, and that an empty filter counts every row.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServiceCountFilteredTest implements InputPortCountFilteredContract<UUID> {
 *
 *     @Override
 *     public InputPortCountFiltered<UUID> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("name", "Acme"));
 *     }
 *
 *     @Override
 *     public AggregateRequest sampleAggregate() {
 *
 *         return AggregateRequest.empty();
 *     }
 *
 *     @Override
 *     public BulkLimits sampleLimits() {
 *
 *         return BulkLimits.of(100, 100, Map.of(), BulkSafety.OFF);
 *     }
 *
 *     @Override
 *     public long expectedMatchingCount() {
 *
 *         return 1L;
 *     }
 *
 *     @Override
 *     public long expectedTotalCount() {
 *
 *         return 2L;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        InputPortCountFiltered
 * @since      0.9.0
 */
public interface InputPortCountFilteredContract<I extends Comparable<? super I> & Serializable>
    extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortCountFiltered} instance under
     * test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortCountFiltered<I> portUnderTest();

    /**
     * Returns the count expected for {@link #matchingFilter()}.
     *
     * @return The expected number of matching rows.
     */
    long expectedMatchingCount();

    /**
     * Returns the count expected when the filter is empty (the
     * total number of rows in the fixture data set).
     *
     * @return The expected total row count.
     */
    long expectedTotalCount();

    @Test
    @DisplayName("Should count matching rows when filter is non-empty")
    default void shouldCountMatchingRowsWhenFilterIsNonEmpty() {

        // Act
        final long actual = portUnderTest().count(matchingFilter());

        // Assert
        assertThat(actual).isEqualTo(expectedMatchingCount());
    }

    @Test
    @DisplayName("Should count every row when filter is empty")
    default void shouldCountAllRowsWhenFilterIsEmpty() {

        // Act
        final long actual = portUnderTest().count(emptyFilter());

        // Assert
        assertThat(actual).isEqualTo(expectedTotalCount());
    }
}
