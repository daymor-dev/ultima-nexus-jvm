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
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link InputPortPatchFiltered} implementations.
 *
 * <p>
 * Verifies that the predicate-driven bulk patch applies the
 * supplied {@link Patch} document to every row matching the
 * filter, returns a non-null {@link BulkResult}, and reports an
 * {@code affectedRows} count consistent with the fixture data.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyServicePatchFilteredTest implements InputPortPatchFilteredContract<UUID, Company> {
 *
 *     @Override
 *     public InputPortPatchFiltered<UUID, Company> portUnderTest() {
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
 *     public Patch samplePatch() {
 *
 *         return Patch.merge(Map.of("archived", true));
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
 * @param  <M> The {@link Identifiable} model that the patch
 *             targets.
 * @author     Malcolm Rozé
 * @see        InputPortPatchFiltered
 * @see        Patch
 * @since      0.9.0
 */
public interface InputPortPatchFilteredContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends InputPortFilterTestBase {

    /**
     * Returns the {@link InputPortPatchFiltered} instance under
     * test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortPatchFiltered<I, M> portUnderTest();

    /**
     * Returns the {@link Patch} document to apply to every
     * matching row.
     *
     * @return A patch document; never {@code null}.
     */
    Patch samplePatch();

    /**
     * Returns the number of rows expected to be affected when
     * {@link #matchingFilter()} is applied.
     *
     * @return The expected {@code affectedRows} count.
     */
    int expectedAffectedRowsForMatchingFilter();

    @Test
    @DisplayName("Should patch rows matching filter and report affectedRows")
    default void shouldPatchRowsMatchingFilterWhenInvoked() {

        // Act
        final BulkResult<M> result = portUnderTest().patchAllFiltered(samplePatch(), matchingFilter(), sampleLimits());

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.affectedRows()).isEqualTo(expectedAffectedRowsForMatchingFilter());
    }
}
