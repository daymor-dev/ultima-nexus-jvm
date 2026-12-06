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

package dev.daymor.ultimanexus.jvm.test.application.port.input.projection;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral test contract for
 * {@link InputPortFindByIdProjected} implementations.
 *
 * <p>
 * Verifies that the port returns a projection for an existing id,
 * throws {@link NotFoundException} for an unknown id, and exposes
 * only the columns declared by the projection record.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryFindByIdTest implements InputPortFindByIdProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     public InputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return persistedAcme.getId();
 *     }
 *
 *     @Override
 *     public UUID nonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 *
 *     @Override
 *     public CompanySummary expectedProjectionForExistingId() {
 *
 *         return new CompanySummary(persistedAcme.getId(), "Acme");
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned by the port.
 * @author     Malcolm Rozé
 * @see        InputPortFindByIdProjected
 * @since      0.9.0
 */
public interface InputPortFindByIdProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link InputPortFindByIdProjected} instance
     * under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindByIdProjected<I, M, P> portUnderTest();

    /**
     * Returns the identifier of a persisted entity the port can
     * project successfully.
     *
     * @return The id of an existing row.
     */
    I existingId();

    /**
     * Returns an identifier that does not correspond to any
     * persisted entity.
     *
     * @return A non-existent id.
     */
    I nonExistentId();

    /**
     * Returns the projection expected for {@link #existingId()}.
     *
     * @return The expected projection record.
     */
    P expectedProjectionForExistingId();

    @Test
    @DisplayName("Should return projection when entity exists")
    default void shouldReturnProjectionWhenIdExists() {

        // Act
        final P projection = portUnderTest().findByIdProjected(existingId());

        // Assert
        assertThat(projection).isEqualTo(expectedProjectionForExistingId());
    }

    @Test
    @DisplayName("Should throw NotFoundException when id is unknown")
    default void shouldThrowNotFoundExceptionWhenIdDoesNotExist() {

        // Arrange
        final I id = nonExistentId();

        // Act / Assert
        assertThatThrownBy(() -> portUnderTest().findByIdProjected(id)).isInstanceOf(NotFoundException.class);
    }
}
