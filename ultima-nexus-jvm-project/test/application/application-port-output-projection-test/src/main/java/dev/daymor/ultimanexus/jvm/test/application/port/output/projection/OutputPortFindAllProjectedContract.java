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

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortFindAllProjected} implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test and the total number of fixture rows. The
 * default test methods verify that the port returns a page of
 * projection records honouring the page size and totals flag.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryOutputPortFindAllProjectedTest
 *     implements OutputPortFindAllProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final OutputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> port = ...;
 *
 *     @Override
 *     public OutputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public int expectedTotalRowCount() {
 *
 *         return 5;
 *     }
 *
 *     @Override
 *     public int expectedFirstPageSize() {
 *
 *         return 2;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned by the port.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllProjected
 * @since      0.9.0
 */
public interface OutputPortFindAllProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link OutputPortFindAllProjected} instance
     * under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortFindAllProjected<I, M, P> portUnderTest();

    /**
     * Returns the total number of rows the fixture has staged.
     *
     * @return The total row count.
     */
    int expectedTotalRowCount();

    /**
     * Returns the expected page size when the request asks for
     * fewer rows than {@link #expectedTotalRowCount()}.
     *
     * @return The expected first-page size.
     */
    int expectedFirstPageSize();

    @Test
    @DisplayName("Should return page of projections honoring size and totals")
    default void shouldReturnPageOfProjectionsWithTotals() {

        // Arrange
        final PageRequest request = PageRequest.ofPage(PageRequest.FIRST_PAGE, expectedFirstPageSize(), true);
        final FindAllQuery<M> query = FindAllQuery.of(request, Order.unsorted());

        // Act
        final Page<P> page = portUnderTest().findAllProjected(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.content()).hasSizeLessThanOrEqualTo(expectedFirstPageSize());
        assertThat(page.hasTotals()).isTrue();
        assertThat(page.totalElements()).isEqualTo(expectedTotalRowCount());
    }

    @Test
    @DisplayName("Should honor page size by returning at most size projections")
    default void shouldHonorPageSizeOnProjections() {

        // Arrange
        final int size = expectedFirstPageSize();
        final FindAllQuery<M> query = FindAllQuery.of(PageRequest.ofSize(size), Order.unsorted());

        // Act
        final Page<P> page = portUnderTest().findAllProjected(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.content()).hasSizeLessThanOrEqualTo(size);
    }
}
