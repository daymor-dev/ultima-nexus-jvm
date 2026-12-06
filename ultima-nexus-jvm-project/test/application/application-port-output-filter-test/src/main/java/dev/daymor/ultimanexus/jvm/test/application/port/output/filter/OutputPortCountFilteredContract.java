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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortCountFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortCountFiltered}
 * implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test plus a {@link FilterRequest} matching a known
 * subset of fixture rows. The default test methods verify that the
 * port returns the right count for the filter and that an empty
 * filter counts every row.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyOutputPortCountFilteredTest implements OutputPortCountFilteredContract<UUID> {
 *
 *     private final OutputPortCountFiltered<UUID> port = ...;
 *
 *     @Override
 *     public OutputPortCountFiltered<UUID> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("active", true));
 *     }
 *
 *     @Override
 *     public long expectedMatchCount() {
 *
 *         return 2L;
 *     }
 *
 *     @Override
 *     public long expectedTotalRowCount() {
 *
 *         return 5L;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @author     Malcolm Rozé
 * @see        OutputPortCountFiltered
 * @since      0.9.0
 */
public interface OutputPortCountFilteredContract<I extends Comparable<? super I> & Serializable> {

    /**
     * Returns the {@link OutputPortCountFiltered} instance under
     * test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortCountFiltered<I> portUnderTest();

    /**
     * Returns the {@link FilterRequest} that matches a known
     * subset of the fixture rows.
     *
     * @return A filter expected to match {@link
     *         #expectedMatchCount()} rows.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the number of rows {@link #matchingFilter()} is
     * expected to match.
     *
     * @return The expected match count; never negative.
     */
    long expectedMatchCount();

    /**
     * Returns the total number of rows the fixture has staged.
     *
     * @return The total row count.
     */
    long expectedTotalRowCount();

    @Test
    @DisplayName("Should return count matching the filter")
    default void shouldReturnCountMatchingFilter() {

        // Act
        final long count = portUnderTest().count(matchingFilter());

        // Assert
        assertThat(count).isEqualTo(expectedMatchCount());
    }

    @Test
    @DisplayName("Should count every row when filter is empty")
    default void shouldCountAllRowsWhenFilterIsEmpty() {

        // Act
        final long count = portUnderTest().count(FilterRequest.empty());

        // Assert
        assertThat(count).isEqualTo(expectedTotalRowCount());
    }
}
