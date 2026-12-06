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

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortFindAllProjected} implementations.
 *
 * <p>
 * Verifies that the port returns a page of projection records
 * honouring {@link FindAllQuery} paging and ordering, with
 * narrowed (projection-only) columns.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryFindAllTest implements InputPortFindAllProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     public InputPortFindAllProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public FindAllQuery<CompanyEntity> sampleQuery() {
 *
 *         return FindAllQuery.of(PageRequest.ofSize(10), Order.unsorted());
 *     }
 *
 *     @Override
 *     public List<CompanySummary> expectedProjections() {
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
 * @see        InputPortFindAllProjected
 * @since      0.9.0
 */
public interface InputPortFindAllProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link InputPortFindAllProjected} instance
     * under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindAllProjected<I, M, P> portUnderTest();

    /**
     * Returns the {@link FindAllQuery} (page request and order)
     * used to exercise the port.
     *
     * @return A query suitable for exercising the port.
     */
    FindAllQuery<M> sampleQuery();

    /**
     * Returns the projection records expected on the page
     * returned by {@link #portUnderTest()} for
     * {@link #sampleQuery()}, in the order the port is expected
     * to emit them.
     *
     * @return The expected page content.
     */
    List<P> expectedProjections();

    @Test
    @DisplayName("Should return page of projection records honouring query")
    default void shouldReturnPageOfProjectionsWhenQuerySupplied() {

        // Act
        final Page<P> page = portUnderTest().findAllProjected(sampleQuery());

        // Assert
        assertThat(page).isNotNull();
        assertThat(page).containsExactlyElementsOf(expectedProjections());
    }
}
