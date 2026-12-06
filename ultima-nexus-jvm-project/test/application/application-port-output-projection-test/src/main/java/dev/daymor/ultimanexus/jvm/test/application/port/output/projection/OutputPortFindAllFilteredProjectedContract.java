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

package dev.daymor.ultimanexus.jvm.test.application.port.output.projection;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortFindAllFilteredProjected} implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, a {@link FilterRequest} matching a known
 * subset of fixture rows, and the expected match and total
 * counts. The default test methods verify that the port returns
 * a filtered page of projection records and that an empty filter
 * returns every row.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryOutputPortFindAllFilteredProjectedTest
 *     implements OutputPortFindAllFilteredProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final OutputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> port = ...;
 *
 *     @Override
 *     public OutputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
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
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned by the port.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllFilteredProjected
 * @since      0.9.0
 */
public interface OutputPortFindAllFilteredProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link OutputPortFindAllFilteredProjected}
     * instance under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortFindAllFilteredProjected<I, M, P> portUnderTest();

    /**
     * Returns the {@link FilterRequest} matching a known subset
     * of fixture rows.
     *
     * @return A filter expected to match {@link
     *         #expectedMatchCount()} rows.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the number of rows {@link #matchingFilter()} is
     * expected to match.
     *
     * @return The expected match count.
     */
    int expectedMatchCount();

    /**
     * Returns the total number of rows the fixture has staged.
     *
     * @return The total row count.
     */
    int expectedTotalRowCount();

    @Test
    @DisplayName("Should return filtered page of projections matching the filter")
    default void shouldReturnFilteredPageOfProjections() {

        // Arrange
        final FindAllQuery<M> query
            = FindAllQuery.of(PageRequest.ofSize(Math.max(expectedMatchCount(), 1)), Order.unsorted());

        // Act
        final Page<P> page = portUnderTest().findAllProjected(matchingFilter(), query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.totalElements()).isEqualTo(expectedMatchCount());
    }

    @Test
    @DisplayName("Should return every projection when filter is empty")
    default void shouldReturnAllProjectionsWhenFilterIsEmpty() {

        // Arrange
        final FindAllQuery<M> query
            = FindAllQuery.of(PageRequest.ofSize(Math.max(expectedTotalRowCount(), 1)), Order.unsorted());

        // Act
        final Page<P> page = portUnderTest().findAllProjected(FilterRequest.empty(), query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.totalElements()).isEqualTo(expectedTotalRowCount());
    }
}
