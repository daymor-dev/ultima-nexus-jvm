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
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortPatchFiltered}
 * implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, the {@link Patch} to apply, the
 * {@link FilterRequest} scoping the patch, and the
 * {@link BulkLimits} the test should run with. The default test
 * methods verify that the set-based patch affects the right
 * number of rows when the patch is scalar.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyOutputPortPatchFilteredTest
 *     implements OutputPortPatchFilteredContract<UUID, CompanyEntity> {
 *
 *     private final OutputPortPatchFiltered<UUID, CompanyEntity> port = ...;
 *
 *     @Override
 *     public OutputPortPatchFiltered<UUID, CompanyEntity> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public Patch scalarPatch() {
 *
 *         return MergePatch.of(Map.of("archived", true));
 *     }
 *
 *     @Override
 *     public FilterRequest matchingFilter() {
 *
 *         return FilterRequest.of(FilterCriterion.lt("createdAt", LocalDate.now().minusYears(5)));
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
 *         return 3;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model type the patch operates on.
 * @author     Malcolm Rozé
 * @see        OutputPortPatchFiltered
 * @since      0.9.0
 */
public interface OutputPortPatchFilteredContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortPatchFiltered} instance under
     * test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortPatchFiltered<I, M> portUnderTest();

    /**
     * Returns a scalar {@link Patch} that can be expressed as a
     * flat {@code SET} clause.
     *
     * @return The scalar patch; never {@code null}.
     */
    Patch scalarPatch();

    /**
     * Returns the {@link FilterRequest} scoping the patch.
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
     * Returns the number of rows the patch is expected to affect.
     *
     * @return The expected affected row count.
     */
    int expectedAffectedRows();

    @Test
    @DisplayName("Should patch entities matching filter when patch is scalar")
    default void shouldPatchEntitiesMatchingFilterWhenScalar() {

        // Act
        final BulkResult<M> result = portUnderTest().patchAllFiltered(scalarPatch(), matchingFilter(), bulkLimits());

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.affectedRows()).isEqualTo(expectedAffectedRows());
    }
}
