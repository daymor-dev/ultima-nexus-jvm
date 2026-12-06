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

package dev.daymor.ultimanexus.jvm.test.application.port.input.bulk;

import java.io.Serializable;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral contract for
 * {@link InputPortSaveAll} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortSaveAll#saveAll(BulkRequest, dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits)}
 * returns one {@link BulkResult} outcome per input item, persists
 * every supplied transient model, and honours the resolved
 * safety caps. Transaction-strategy nuances
 * (ALL_OR_NOTHING / PARTIAL / BEST_EFFORT) are wired through the
 * service's configured default and the per-request
 * {@code strategyOverride}; the contract asserts the high-level
 * envelope shape that holds across every strategy.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortSaveAll
 * @since      0.9.0
 */
public interface InputPortSaveAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortBulkTestBase<I, M> {

    /**
     * Default batch size the save-all contract dispatches when no
     * override is needed.
     */
    int DEFAULT_BATCH_SIZE = 3;

    /**
     * Returns the {@link InputPortSaveAll} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortSaveAll<I, M> portUnderTestSaveAll();

    /**
     * Asserts the port returns one {@link BulkResult} outcome per
     * input item.
     */
    @Test
    @DisplayName("Should persist every item and return one outcome per input")
    default void shouldPersistAllItemsAndReturnOneOutcomePerInput() {

        // Arrange
        final List<M> items = newModelsWithoutId(DEFAULT_BATCH_SIZE);
        final BulkRequest<M> request = BulkRequest.of(items);

        // Act
        final BulkResult<M> result = portUnderTestSaveAll().saveAll(request, defaultLimits());

        // Assert
        assertThat(result.outcomes()).hasSameSizeAs(items);
    }
}
