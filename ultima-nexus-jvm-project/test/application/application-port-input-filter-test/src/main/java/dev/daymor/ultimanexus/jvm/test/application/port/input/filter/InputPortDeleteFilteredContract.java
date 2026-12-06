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
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortDeleteFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortDeleteFiltered} implementations.
 *
 * <p>
 * Verifies that the predicate-driven bulk delete removes every
 * row matching the supplied filter, returns a non-null
 * {@link BulkResult}, and reports {@code affectedRows} equal to
 * the number of removed rows.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServiceDeleteFilteredTest implements InputPortDeleteFilteredContract<UUID> {
 *
 *     @Override
 *     public InputPortDeleteFiltered<UUID> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("archived", true));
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
 *     public int expectedAffectedRowsForMatchingFilter() {
 *
 *         return 1;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        InputPortDeleteFiltered
 * @since      0.9.0
 */
public interface InputPortDeleteFilteredContract<I extends Comparable<? super I> & Serializable>
    extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortDeleteFiltered} instance under
     * test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortDeleteFiltered<I> portUnderTest();

    /**
     * Returns the number of rows expected to be affected when
     * {@link #matchingFilter()} is applied.
     *
     * @return The expected {@code affectedRows} count.
     */
    int expectedAffectedRowsForMatchingFilter();

    @Test
    @DisplayName("Should delete rows matching filter and report affectedRows")
    default void shouldDeleteRowsMatchingFilterWhenInvoked() {

        // Act
        final BulkResult<I> result = portUnderTest().deleteAllFiltered(matchingFilter(), sampleLimits());

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.affectedRows()).isEqualTo(expectedAffectedRowsForMatchingFilter());
    }
}
