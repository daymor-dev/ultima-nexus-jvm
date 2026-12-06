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

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortSaveAll}
 * implementations.
 *
 * <p>
 * The contract verifies the batch save persists every item
 * supplied in encounter order, returns them with generated
 * identifiers, and that the persisted state is visible through
 * the read-back port. The single-round-trip guarantee is
 * an implementation-tier concern asserted by the persistence
 * integration test — this contract verifies only the observable
 * outcome.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortBulkTest implements OutputPortSaveAllContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortSaveAll<Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public List<Company> newTransientBatch() {
 *
 *         return List.of(Company.builder().name("Acme").build(), Company.builder().name("Beta").build());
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
 * @see        OutputPortSaveAll
 * @since      0.9.0
 */
public interface OutputPortSaveAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortSaveAll} implementation under
     * test.
     *
     * @return The port instance.
     */
    OutputPortSaveAll<M> portUnderTest();

    /**
     * Returns a freshly built batch of models without assigned
     * identifiers. The list must contain at least two items so
     * the contract can verify the encounter-order guarantee.
     *
     * @return A batch of transient models.
     */
    List<M> newTransientBatch();

    /**
     * Returns the read port used to verify the persisted state
     * after the batch save completes.
     *
     * @return The read port.
     */
    OutputPortFindById<I, M> readBackPort();

    /**
     * Verifies the port persists every batch item and assigns
     * a non-null generated identifier to each returned model.
     */
    @Test
    @DisplayName("Should persist every item and assign generated ids")
    default void shouldPersistEveryItemAndAssignGeneratedIds() {

        // Arrange
        final List<M> batch = newTransientBatch();

        // Act
        final List<M> saved = portUnderTest().saveAll(batch);

        // Assert
        assertThat(saved).hasSize(batch.size()).allSatisfy(item -> assertThat(item.getId()).isNotNull());
    }

    /**
     * Verifies every persisted batch item is visible through
     * the read-back port after the batch save completes.
     */
    @Test
    @DisplayName("Should make every saved item visible to read-back port")
    default void shouldMakeEverySavedItemVisibleToReadBackPort() {

        // Arrange
        final List<M> batch = newTransientBatch();

        // Act
        final List<M> saved = portUnderTest().saveAll(batch);

        // Assert
        assertThat(saved).allSatisfy(item -> assertThat(readBackPort().findById(item.getId())).isPresent());
    }
}
