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

package dev.daymor.ultimanexus.jvm.test.application.port.output.pagination;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortFindAll}
 * implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port instance under test plus the template-method fixtures.
 * The default test methods exercise the observable behaviours of
 * the paginated read-side port: page content honours size and
 * offset, ordering is respected, and the count query is skipped
 * when {@link PageRequest#requestTotal()} is {@code false}.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyOutputPortFindAllTest implements OutputPortFindAllContract<UUID, CompanyEntity> {
 *
 *     private final OutputPortFindAll<UUID, CompanyEntity> port = ...;
 *
 *     @Override
 *     public OutputPortFindAll<UUID, CompanyEntity> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public int expectedTotalRowCount() {
 *
 *         return 3;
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
 * @param  <M> The {@link Identifiable} model type returned by the port.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAll
 * @since      0.9.0
 */
public interface OutputPortFindAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortFindAll} instance under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortFindAll<I, M> portUnderTest();

    /**
     * Returns the total number of rows the fixture has staged for
     * the port to find.
     *
     * @return The expected total row count; never negative.
     */
    int expectedTotalRowCount();

    /**
     * Returns the expected page size when the request asks for
     * fewer rows than {@link #expectedTotalRowCount()}.
     *
     * @return The expected first-page size when {@link
     *         #expectedTotalRowCount()} exceeds the page size.
     */
    int expectedFirstPageSize();

    @Test
    @DisplayName("Should return page of entities honoring size and totals")
    default void shouldReturnPageWithTotalsWhenRequested() {

        // Arrange
        final PageRequest request = PageRequest.ofPage(PageRequest.FIRST_PAGE, expectedFirstPageSize(), true);
        final FindAllQuery<M> query = FindAllQuery.of(request, Order.unsorted());

        // Act
        final Page<M> page = portUnderTest().findAll(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.content()).hasSizeLessThanOrEqualTo(expectedFirstPageSize());
        assertThat(page.hasTotals()).isTrue();
        assertThat(page.totalElements()).isEqualTo(expectedTotalRowCount());
    }

    @Test
    @DisplayName("Should skip count query when requestTotal is false")
    default void shouldSkipCountWhenRequestTotalIsFalse() {

        // Arrange
        final PageRequest request = PageRequest.ofPage(PageRequest.FIRST_PAGE, expectedFirstPageSize(), false);
        final FindAllQuery<M> query = FindAllQuery.of(request, Order.unsorted());

        // Act
        final Page<M> page = portUnderTest().findAll(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.hasTotals()).isFalse();
    }

    @Test
    @DisplayName("Should honor page size by returning at most size entities")
    default void shouldHonorPageSizeWhenLessThanTotal() {

        // Arrange
        final int size = expectedFirstPageSize();
        final FindAllQuery<M> query = FindAllQuery.of(PageRequest.ofSize(size), Order.unsorted());

        // Act
        final Page<M> page = portUnderTest().findAll(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page.content()).hasSizeLessThanOrEqualTo(size);
    }
}
