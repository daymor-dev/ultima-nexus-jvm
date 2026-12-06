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
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortFindAllFiltered} implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test plus a matching {@link FilterRequest} fixture
 * that selects a known number of rows. The default test methods
 * verify that the port respects the filter, paginates the result,
 * and treats an empty filter as "match every row".
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyOutputPortFindAllFilteredTest
 *     implements OutputPortFindAllFilteredContract<UUID, CompanyEntity> {
 *
 *     private final OutputPortFindAllFiltered<UUID, CompanyEntity> port = ...;
 *
 *     @Override
 *     public OutputPortFindAllFiltered<UUID, CompanyEntity> portUnderTest() {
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
 *     public int expectedMatchCount() {
 *
 *         return 2;
 *     }
 *
 *     @Override
 *     public int expectedTotalRowCount() {
 *
 *         return 5;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model type returned by the port.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllFiltered
 * @since      0.9.0
 */
public interface OutputPortFindAllFilteredContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortFindAllFiltered} instance under
     * test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortFindAllFiltered<I, M> portUnderTest();

    /**
     * Returns the {@link FilterRequest} that selects a known subset
     * of the fixture rows.
     *
     * @return A filter expected to match {@link
     *         #expectedMatchCount()} rows.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the number of rows the {@link #matchingFilter()} is
     * expected to match.
     *
     * @return The expected match count; never negative.
     */
    int expectedMatchCount();

    /**
     * Returns the total number of rows the fixture has staged.
     *
     * @return The total row count.
     */
    int expectedTotalRowCount();

    @Test
    @DisplayName("Should return filtered paginated entities matching the filter")
    default void shouldReturnFilteredPageWhenFilterProvided() {

        // Arrange
        final FindAllQuery<M> query
            = FindAllQuery.of(PageRequest.ofSize(Math.max(expectedMatchCount(), 1)), Order.unsorted());

        // Act
        final Page<M> page = portUnderTest().findAll(matchingFilter(), query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.totalElements()).isEqualTo(expectedMatchCount());
    }

    @Test
    @DisplayName("Should return every row when filter is empty")
    default void shouldReturnAllRowsWhenFilterIsEmpty() {

        // Arrange
        final FindAllQuery<M> query
            = FindAllQuery.of(PageRequest.ofSize(Math.max(expectedTotalRowCount(), 1)), Order.unsorted());

        // Act
        final Page<M> page = portUnderTest().findAll(FilterRequest.empty(), query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.totalElements()).isEqualTo(expectedTotalRowCount());
    }
}
