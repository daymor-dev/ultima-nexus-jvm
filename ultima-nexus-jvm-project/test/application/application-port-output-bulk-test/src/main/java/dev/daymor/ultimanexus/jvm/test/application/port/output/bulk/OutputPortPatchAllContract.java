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

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortPatchAll;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortPatchAll}
 * implementations.
 *
 * <p>
 * The patch verb sits one layer up from the persistence port: the
 * service loads each target inside the transactional boundary,
 * applies the patch document via the entity's
 * {@code PatchApplier<M>}, then hands the mutated entities to
 * this port for the batch flush. The contract therefore verifies
 * the batch persists already-mutated entities and returns them
 * in encounter order. The fixture must supply pre-loaded,
 * already-mutated entities whose identifiers correspond to
 * persisted rows.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortBulkTest implements OutputPortPatchAllContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortPatchAll<UUID, Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public List<Company> patchedBatch() {
 *
 *         return List.of(adapter.seed(Company.builder().name("X").build()).toBuilder().name("X-patched").build());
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
 * @see        OutputPortPatchAll
 * @since      0.9.0
 */
public interface OutputPortPatchAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortPatchAll} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortPatchAll<I, M> portUnderTest();

    /**
     * Returns a batch of already-patched models. Each model must
     * carry a non-null identifier that corresponds to an already
     * persisted row. The list must contain at least one item.
     *
     * @return A batch of already-patched models.
     */
    List<M> patchedBatch();

    /**
     * Returns the read port used to verify the persisted state
     * after the batch patch completes.
     *
     * @return The read port.
     */
    OutputPortFindById<I, M> readBackPort();

    /**
     * Verifies the port persists every already-patched batch
     * item and returns the persisted models in encounter order.
     */
    @Test
    @DisplayName("Should persist every patched item and return them in encounter order")
    default void shouldPersistEveryPatchedItemAndReturnThemInEncounterOrder() {

        // Arrange
        final List<M> batch = patchedBatch();

        // Act
        final List<M> persisted = portUnderTest().patchAll(batch);

        // Assert
        assertThat(persisted).hasSize(batch.size())
            .zipSatisfy(batch, (got, expected) -> assertThat(got.getId()).isEqualTo(expected.getId()));
    }

    /**
     * Verifies every persisted batch item is visible through
     * the read-back port after the batch patch completes.
     */
    @Test
    @DisplayName("Should make every patched item visible to read-back port")
    default void shouldMakeEveryPatchedItemVisibleToReadBackPort() {

        // Arrange
        final List<M> batch = patchedBatch();

        // Act
        portUnderTest().patchAll(batch);

        // Assert
        for (final M item: batch) {

            assertThat(readBackPort().findById(item.getId())).isPresent();
        }
    }
}
