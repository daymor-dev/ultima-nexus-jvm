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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortDeleteFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortDeleteFiltered}
 * implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, a {@link FilterRequest} matching a known
 * subset of fixture rows, and the {@link BulkLimits} the test
 * should run with. The default test methods verify that the set-
 * based delete reports the correct affected-row count and is
 * tolerant of unknown ids.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyOutputPortDeleteFilteredTest implements OutputPortDeleteFilteredContract<UUID> {
 *
 *     private final OutputPortDeleteFiltered<UUID> port = ...;
 *
 *     @Override
 *     public OutputPortDeleteFiltered<UUID> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.eq("active", false));
 *     }
 *
 *     @Override
 *     public BulkLimits bulkLimits() {
 *
 *         return BulkLimits.of(100, 10_000, Map.of(), BulkSafety.OFF);
 *     }
 *
 *     @Override
 *     public int expectedAffectedRows() {
 *
 *         return 2;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @author     Malcolm Rozé
 * @see        OutputPortDeleteFiltered
 * @since      0.9.0
 */
public interface OutputPortDeleteFilteredContract<I extends Comparable<? super I> & Serializable> {

    /**
     * Returns the {@link OutputPortDeleteFiltered} instance under
     * test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortDeleteFiltered<I> portUnderTest();

    /**
     * Returns the {@link FilterRequest} that matches the fixture
     * rows expected to be deleted.
     *
     * @return The matching filter; never {@code null}.
     */
    FilterRequest matchingFilter();

    /**
     * Returns the {@link BulkLimits} the port should execute under.
     *
     * @return The bulk limits; never {@code null}.
     */
    BulkLimits bulkLimits();

    /**
     * Returns the number of rows the delete is expected to affect
     * for the {@link #matchingFilter()}.
     *
     * @return The expected affected row count.
     */
    int expectedAffectedRows();

    @Test
    @DisplayName("Should delete entities matching filter and report affected rows")
    default void shouldDeleteEntitiesMatchingFilter() {

        // Act
        final BulkResult<I> result = portUnderTest().deleteAllFiltered(matchingFilter(), bulkLimits());

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.affectedRows()).isEqualTo(expectedAffectedRows());
    }
}
