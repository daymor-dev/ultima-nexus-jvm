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

package dev.daymor.ultimanexus.jvm.test.application.port.output.projection;

import java.io.Serializable;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortFindByIdProjected} implementations.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, an existing identifier, and the projection
 * the port is expected to return for that identifier. The default
 * test methods verify the standard {@code Optional} semantics —
 * present-when-found, empty-when-missing.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanySummaryOutputPortFindByIdProjectedTest
 *     implements OutputPortFindByIdProjectedContract<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final OutputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary> port = ...;
 *
 *     @Override
 *     public OutputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return ...;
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
 *         return new CompanySummary(existingId(), "Acme");
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned by the port.
 * @author     Malcolm Rozé
 * @see        OutputPortFindByIdProjected
 * @since      0.9.0
 */
public interface OutputPortFindByIdProjectedContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> {

    /**
     * Returns the {@link OutputPortFindByIdProjected} instance
     * under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortFindByIdProjected<I, M, P> portUnderTest();

    /**
     * Returns an identifier that corresponds to a persisted
     * entity in the fixture.
     *
     * @return An existing id; never {@code null}.
     */
    I existingId();

    /**
     * Returns an identifier that does not correspond to any
     * persisted entity.
     *
     * @return A non-existent id; never {@code null}.
     */
    I nonExistentId();

    /**
     * Returns the projection the port is expected to return for
     * {@link #existingId()}.
     *
     * @return The expected projection; never {@code null}.
     */
    P expectedProjectionForExistingId();

    @Test
    @DisplayName("Should return projection when entity exists")
    default void shouldReturnProjectionWhenEntityExists() {

        // Act
        final Optional<P> projection = portUnderTest().findByIdProjected(existingId());

        // Assert
        assertThat(projection).isPresent().contains(expectedProjectionForExistingId());
    }

    @Test
    @DisplayName("Should return empty Optional when entity not found")
    default void shouldReturnEmptyWhenEntityNotFound() {

        // Act
        final Optional<P> projection = portUnderTest().findByIdProjected(nonExistentId());

        // Assert
        assertThat(projection).isEmpty();
    }
}
