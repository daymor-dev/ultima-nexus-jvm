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

package dev.daymor.ultimanexus.jvm.test.application.port.input.projection;

import java.io.Serializable;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortFindAllFilteredProjected} implementations.
 *
 * <p>
 * Verifies that the port returns a page of projection records
 * matching a non-empty {@link FilterRequest}, and that an empty
 * filter returns every projection.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryFindAllFilteredTest
 *     implements InputPortFindAllFilteredProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     public InputPortFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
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
 *     public FindAllQuery<CompanyEntity> sampleQuery() {
 *
 *         return FindAllQuery.of(PageRequest.ofSize(10), Order.unsorted());
 *     }
 *
 *     @Override
 *     public List<CompanySummary> expectedFilteredProjections() {
 *
 *         return List.of(acmeSummary);
 *     }
 *
 *     @Override
 *     public List<CompanySummary> expectedUnfilteredProjections() {
 *
 *         return List.of(acmeSummary, betaSummary);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned by the port.
 * @author     Malcolm Rozé
 * @see        InputPortFindAllFilteredProjected
 * @since      0.9.0
 */
public interface InputPortFindAllFilteredProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link InputPortFindAllFilteredProjected}
     * instance under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindAllFilteredProjected<I, M, P> portUnderTest();

    /**
     * Returns a non-empty {@link FilterRequest} the fixture data
     * set satisfies with at least one matching projection.
     *
     * @return A non-empty filter.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the empty {@link FilterRequest} — matches every
     * row.
     *
     * @return The empty filter.
     */
    default FilterRequest emptyFilter() {

        return FilterRequest.empty();
    }

    /**
     * Returns the {@link FindAllQuery} used to exercise the port.
     *
     * @return A query suitable for exercising the port.
     */
    FindAllQuery<M> sampleQuery();

    /**
     * Returns the projection records expected for
     * {@link #matchingFilter()} combined with
     * {@link #sampleQuery()}.
     *
     * @return The expected filtered projections.
     */
    List<P> expectedFilteredProjections();

    /**
     * Returns the projection records expected for the empty
     * filter combined with {@link #sampleQuery()}.
     *
     * @return The expected unfiltered projections.
     */
    List<P> expectedUnfilteredProjections();

    @Test
    @DisplayName("Should return matching projections when filter is non-empty")
    default void shouldReturnFilteredProjectionsWhenFilterIsNonEmpty() {

        // Act
        final Page<P> page = portUnderTest().findAllProjected(matchingFilter(), sampleQuery());

        // Assert
        assertThat(page).containsExactlyElementsOf(expectedFilteredProjections());
    }

    @Test
    @DisplayName("Should return every projection when filter is empty")
    default void shouldReturnAllProjectionsWhenFilterIsEmpty() {

        // Act
        final Page<P> page = portUnderTest().findAllProjected(emptyFilter(), sampleQuery());

        // Assert
        assertThat(page).containsExactlyElementsOf(expectedUnfilteredProjections());
    }
}
