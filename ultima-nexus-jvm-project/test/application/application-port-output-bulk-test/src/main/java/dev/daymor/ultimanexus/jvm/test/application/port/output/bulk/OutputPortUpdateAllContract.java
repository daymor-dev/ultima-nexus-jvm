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

package dev.daymor.ultimanexus.jvm.test.application.port.output.bulk;

import java.io.Serializable;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortUpdateAll}
 * implementations.
 *
 * <p>
 * The contract verifies the batch update replaces every row
 * matched by each item's identifier and returns the updated
 * batch in encounter order. The fixture must supply a list of
 * replacement models, each carrying a non-null identifier that
 * already exists in the store.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortBulkTest implements OutputPortUpdateAllContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortUpdateAll<UUID, Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public List<Company> replacementBatch() {
 *
 *         return List.of(adapter.seed(Company.builder().name("X").build()).toBuilder().name("X1").build(),
 *             adapter.seed(Company.builder().name("Y").build()).toBuilder().name("Y1").build());
 *     }
 *
 *     @Override
 *     public OutputPortFindById<UUID, Company> readBackPort() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateAll
 * @since      0.9.0
 */
public interface OutputPortUpdateAllContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortUpdateAll} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortUpdateAll<I, M> portUnderTest();

    /**
     * Returns a batch of replacement models. Each model must
     * carry a non-null identifier that corresponds to an already
     * persisted row. The list must contain at least two items so
     * the contract can verify the encounter-order guarantee.
     *
     * @return A batch of replacement models.
     */
    List<M> replacementBatch();

    /**
     * Returns the read port used to verify the persisted state
     * after the batch update completes.
     *
     * @return The read port.
     */
    OutputPortFindById<I, M> readBackPort();

    /**
     * Verifies the port replaces every batch item and returns
     * the updated models in encounter order.
     */
    @Test
    @DisplayName("Should update every item and return them in encounter order")
    default void shouldUpdateEveryItemAndReturnThemInEncounterOrder() {

        // Arrange
        final List<M> batch = replacementBatch();

        // Act
        final List<M> updated = portUnderTest().updateAll(batch);

        // Assert
        assertThat(updated).hasSize(batch.size())
            .zipSatisfy(batch, (got, expected) -> assertThat(got.getId()).isEqualTo(expected.getId()));
    }

    /**
     * Verifies every updated batch item is visible through the
     * read-back port after the batch update completes.
     */
    @Test
    @DisplayName("Should make every updated item visible to read-back port")
    default void shouldMakeEveryUpdatedItemVisibleToReadBackPort() {

        // Arrange
        final List<M> batch = replacementBatch();

        // Act
        portUnderTest().updateAll(batch);

        // Assert
        for (final M item: batch) {

            assertThat(readBackPort().findById(item.getId())).isPresent();
        }
    }
}
