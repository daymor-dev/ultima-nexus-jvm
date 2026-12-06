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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortUpdateFiltered} implementations.
 *
 * <p>
 * Verifies that the predicate-driven bulk update applies the
 * supplied template to every row matching the filter, returns a
 * non-null {@link BulkResult}, and reports an
 * {@code affectedRows} count consistent with the fixture data.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServiceUpdateFilteredTest implements InputPortUpdateFilteredContract<UUID, Company> {
 *
 *     @Override
 *     public InputPortUpdateFiltered<UUID, Company> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("region", "EU"));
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
 *     public Company updateTemplate() {
 *
 *         return Company.builder().archived(true).build();
 *     }
 *
 *     @Override
 *     public int expectedAffectedRowsForMatchingFilter() {
 *
 *         return 1;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model carried by the
 *             update template.
 * @author     Malcolm Rozé
 * @see        InputPortUpdateFiltered
 * @since      0.9.0
 */
public interface InputPortUpdateFilteredContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortUpdateFiltered} instance under
     * test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortUpdateFiltered<I, M> portUnderTest();

    /**
     * Returns the template model used as the update payload. The
     * template carries the fields to copy onto every matching
     * row.
     *
     * @return A template instance; never {@code null}.
     */
    M updateTemplate();

    /**
     * Returns the number of rows expected to be affected when
     * {@link #matchingFilter()} is applied.
     *
     * @return The expected {@code affectedRows} count.
     */
    int expectedAffectedRowsForMatchingFilter();

    @Test
    @DisplayName("Should update rows matching filter with template")
    default void shouldUpdateRowsMatchingFilterWhenInvoked() {

        // Act
        final BulkResult<M> result
            = portUnderTest().updateAllFiltered(updateTemplate(), matchingFilter(), sampleLimits());

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.affectedRows()).isEqualTo(expectedAffectedRowsForMatchingFilter());
    }
}
