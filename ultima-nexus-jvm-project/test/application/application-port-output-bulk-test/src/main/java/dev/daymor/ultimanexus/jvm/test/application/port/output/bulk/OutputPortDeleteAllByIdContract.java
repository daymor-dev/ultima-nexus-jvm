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

import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortDeleteAllById} implementations.
 *
 * <p>
 * The contract verifies the batch delete removes every row
 * whose identifier appears in the supplied list and that
 * unknown identifiers are silently ignored (idempotency). The
 * fixture must supply a list of existing identifiers and a list
 * containing one or more identifiers that do not match any row.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortBulkTest implements OutputPortDeleteAllByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortDeleteAllById<UUID> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public List<UUID> existingIds() {
 *
 *         return List.of(adapter.seed(Company.builder().name("X").build()).getId(),
 *             adapter.seed(Company.builder().name("Y").build()).getId());
 *     }
 *
 *     @Override
 *     public List<UUID> idsContainingUnknown() {
 *
 *         return List.of(UUID.fromString("00000000-0000-0000-0000-000000000000"));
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
 * @see        OutputPortDeleteAllById
 * @since      0.9.0
 */
public interface OutputPortDeleteAllByIdContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the {@link OutputPortDeleteAllById} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortDeleteAllById<I> portUnderTest();

    /**
     * Returns a list of identifiers that already exist in the
     * store. The list must contain at least two items.
     *
     * @return A list of existing identifiers.
     */
    List<I> existingIds();

    /**
     * Returns a list of identifiers, at least one of which does
     * not match any persisted row. Used to verify idempotent
     * tolerance of unknown identifiers.
     *
     * @return A list of identifiers containing unknown entries.
     */
    List<I> idsContainingUnknown();

    /**
     * Returns the read port used to verify the persisted state
     * after the batch delete completes.
     *
     * @return The read port.
     */
    OutputPortFindById<I, M> readBackPort();

    /**
     * Verifies the port removes every persisted row whose
     * identifier appears in the supplied list so the read-back
     * port no longer yields any of the rows.
     */
    @Test
    @DisplayName("Should remove every row matched by the id list")
    default void shouldRemoveEveryRowMatchedByTheIdList() {

        // Arrange
        final List<I> ids = existingIds();

        // Act
        portUnderTest().deleteAllById(ids);

        // Assert
        for (final I id: ids) {

            assertThat(readBackPort().findById(id)).isEmpty();
        }
    }

    /**
     * Verifies the port completes without throwing when the
     * supplied list contains identifiers that do not match any
     * persisted row — output ports are idempotent.
     */
    @Test
    @DisplayName("Should silently ignore unknown ids in the batch")
    default void shouldSilentlyIgnoreUnknownIdsInTheBatch() {

        // Arrange
        final List<I> ids = idsContainingUnknown();

        // Act / Assert
        assertThatCode(() -> portUnderTest().deleteAllById(ids)).doesNotThrowAnyException();
    }
}
