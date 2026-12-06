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

package dev.daymor.ultimanexus.jvm.test.application.port.input.pagination;

import java.io.Serializable;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.pagination.InputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortFindAll} implementations.
 *
 * <p>
 * Implement this interface in your test class and supply the port
 * under test plus the supporting fixtures (a query that returns
 * known rows, the expected result page, and a counting/no-count
 * variant) to verify that the port honours the
 * {@link FindAllQuery} contract — paging, ordering, and the
 * "count on demand" toggle — without coupling the test to any
 * particular adapter or transport.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServiceFindAllTest implements InputPortFindAllContract<UUID, Company> {
 *
 *     @Override
 *     public InputPortFindAll<UUID, Company> portUnderTest() {
 *
 *         return new CompanyService(new InMemoryCompanyAdapter(List.of(acme, beta)));
 *     }
 *
 *     @Override
 *     public FindAllQuery<Company> sampleQuery() {
 *
 *         return FindAllQuery.of(PageRequest.ofSize(10), Order.unsorted());
 *     }
 *
 *     @Override
 *     public List<Company> expectedContent() {
 *
 *         return List.of(acme, beta);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model returned by the port.
 * @author     Malcolm Rozé
 * @see        InputPortFindAll
 * @since      0.9.0
 */
public interface InputPortFindAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the {@link InputPortFindAll} instance under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindAll<I, M> portUnderTest();

    /**
     * Returns a sample {@link FindAllQuery} (page request and
     * ordering) that the fixture data set is known to satisfy.
     *
     * @return A query suitable for exercising the port.
     */
    FindAllQuery<M> sampleQuery();

    /**
     * Returns the entities expected on the page returned by
     * {@link #portUnderTest()} for {@link #sampleQuery()}, in the
     * order the port is expected to emit them.
     *
     * @return The expected page content.
     */
    List<M> expectedContent();

    @Test
    @DisplayName("Should return page of entities honouring query")
    default void shouldReturnPageOfEntitiesWhenQuerySupplied() {

        // Arrange
        final FindAllQuery<M> query = sampleQuery();

        // Act
        final Page<M> page = portUnderTest().findAll(query);

        // Assert
        assertThat(page).isNotNull();
        assertThat(page).containsExactlyElementsOf(expectedContent());
    }
}
