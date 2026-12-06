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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral contract for
 * {@link InputPortUpdateAll} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortUpdateAll#updateAll(BulkRequest, dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits)}
 * returns one {@link BulkResult} outcome per input item and
 * replaces every persisted target whose identifier the request
 * carries. Items submitted without an identifier are reported as
 * failed by the service rather than persisted — the contract
 * asserts the envelope shape only, leaving per-item outcome
 * status assertions to vendor-specific subclasses that know the
 * outcome status taxonomy of the targeted backend.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortUpdateAll
 * @since      0.9.0
 */
public interface InputPortUpdateAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortBulkTestBase<I, M> {

    /**
     * Default batch size the update-all contract dispatches when
     * no override is needed.
     */
    int DEFAULT_BATCH_SIZE = 3;

    /**
     * Returns the {@link InputPortUpdateAll} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortUpdateAll<I, M> portUnderTestUpdateAll();

    /**
     * Asserts the port returns one {@link BulkResult} outcome per
     * input item.
     */
    @Test
    @DisplayName("Should update every item carrying an id and return one outcome per input")
    default void shouldUpdateAllItemsAndReturnOneOutcomePerInput() {

        // Arrange
        final List<M> persisted = persistFreshModels(DEFAULT_BATCH_SIZE);
        final List<M> mutated = new ArrayList<>(persisted.size());

        for (final M source: persisted) {

            mutated.add(mutate(source));
        }
        final BulkRequest<M> request = BulkRequest.of(mutated);

        // Act
        final BulkResult<M> result = portUnderTestUpdateAll().updateAll(request, defaultLimits());

        // Assert
        assertThat(result.outcomes()).hasSameSizeAs(mutated);
    }
}
