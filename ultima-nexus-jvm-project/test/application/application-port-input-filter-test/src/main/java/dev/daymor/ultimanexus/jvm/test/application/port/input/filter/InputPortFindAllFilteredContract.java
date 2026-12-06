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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortFindAllFiltered} implementations.
 *
 * <p>
 * Verifies that the port returns the page of entities matching a
 * non-empty {@link FilterRequest}, and that an empty filter is
 * treated as "match every row".
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServiceFindAllFilteredTest implements InputPortFindAllFilteredContract<UUID, Company> {
 *
 *     @Override
 *     public InputPortFindAllFiltered<UUID, Company> portUnderTest() {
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
 *     public FindAllQuery<Company> sampleQuery() {
 *
 *         return FindAllQuery.of(PageRequest.ofSize(10), Order.unsorted());
 *     }
 *
 *     @Override
 *     public List<Company> expectedFilteredContent() {
 *
 *         return List.of(acme);
 *     }
 *
 *     @Override
 *     public List<Company> expectedUnfilteredContent() {
 *
 *         return List.of(acme, beta);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model returned by the port.
 * @author     Malcolm Rozé
 * @see        InputPortFindAllFiltered
 * @since      0.9.0
 */
public interface InputPortFindAllFilteredContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortFindAllFiltered} instance under
     * test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindAllFiltered<I, M> portUnderTest();

    /**
     * Returns the {@link FindAllQuery} (page request and order)
     * used to exercise the port. The fixture data set is expected
     * to satisfy this query.
     *
     * @return A query suitable for exercising the port.
     */
    FindAllQuery<M> sampleQuery();

    /**
     * Returns the entities expected for {@link #matchingFilter()}
     * combined with {@link #sampleQuery()}, in the order the port
     * is expected to emit them.
     *
     * @return The expected filtered page content.
     */
    List<M> expectedFilteredContent();

    /**
     * Returns the entities expected for {@link #emptyFilter()}
     * combined with {@link #sampleQuery()}, in the order the port
     * is expected to emit them.
     *
     * @return The expected unfiltered page content.
     */
    List<M> expectedUnfilteredContent();

    @Test
    @DisplayName("Should return matching rows when filter is non-empty")
    default void shouldReturnFilteredPageWhenFilterIsNonEmpty() {

        // Arrange
        final FilterRequest filter = matchingFilter();
        final FindAllQuery<M> query = sampleQuery();

        // Act
        final Page<M> page = portUnderTest().findAll(filter, query);

        // Assert
        assertThat(page).containsExactlyElementsOf(expectedFilteredContent());
    }

    @Test
    @DisplayName("Should return every row when filter is empty")
    default void shouldReturnAllRowsWhenFilterIsEmpty() {

        // Arrange
        final FilterRequest filter = emptyFilter();
        final FindAllQuery<M> query = sampleQuery();

        // Act
        final Page<M> page = portUnderTest().findAll(filter, query);

        // Assert
        assertThat(page).containsExactlyElementsOf(expectedUnfilteredContent());
    }
}
