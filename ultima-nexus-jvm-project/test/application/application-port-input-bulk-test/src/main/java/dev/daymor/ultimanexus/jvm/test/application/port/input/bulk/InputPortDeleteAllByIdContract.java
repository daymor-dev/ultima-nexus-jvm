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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral contract for
 * {@link InputPortDeleteAllById} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortDeleteAllById#deleteAllById(List, dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits)}
 * returns one {@link BulkResult} outcome per supplied identifier
 * — including identifiers that resolve to no row, which the
 * service-layer reports as {@code BulkItemStatus.SKIPPED} rather
 * than as a failure.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type the parent
 *             template-method fixtures bind to; delete itself
 *             does not return models but the shared
 *             {@link InputPortBulkTestBase} parent requires
 *             {@code M} so several bulk contracts can compose in
 *             one concrete test class.
 * @author     Malcolm Rozé
 * @see        InputPortDeleteAllById
 * @since      0.9.0
 */
public interface InputPortDeleteAllByIdContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends InputPortBulkTestBase<I, M> {

    /**
     * Default batch size the delete-all contract dispatches when
     * no override is needed.
     */
    int DEFAULT_BATCH_SIZE = 3;

    /**
     * Returns the {@link InputPortDeleteAllById} implementation
     * the contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortDeleteAllById<I> portUnderTestDeleteAllById();

    /**
     * Asserts the port returns one {@link BulkResult} outcome per
     * supplied identifier.
     */
    @Test
    @DisplayName("Should delete every id and return one outcome per id")
    default void shouldDeleteAllIdsAndReturnOneOutcomePerId() {

        // Arrange
        final List<M> persisted = persistFreshModels(DEFAULT_BATCH_SIZE);
        final List<I> ids = new ArrayList<>(persisted.size());

        for (final M model: persisted) {

            ids.add(model.getId());
        }

        // Act
        final BulkResult<I> result = portUnderTestDeleteAllById().deleteAllById(ids, defaultLimits());

        // Assert
        assertThat(result.outcomes()).hasSameSizeAs(ids);
    }

    /**
     * Asserts the port still returns one {@link BulkResult}
     * outcome per supplied identifier when some of those
     * identifiers resolve to no row (the service-layer reports
     * them as {@code SKIPPED}).
     */
    @Test
    @DisplayName("Should report a SKIPPED outcome when an id resolves to no row")
    default void shouldReturnOneOutcomePerIdEvenWhenSomeAreMissing() {

        // Arrange
        final List<I> ids = List.of(nonExistentId());

        // Act
        final BulkResult<I> result = portUnderTestDeleteAllById().deleteAllById(ids, defaultLimits());

        // Assert
        assertThat(result.outcomes()).hasSameSizeAs(ids);
    }
}
