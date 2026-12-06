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

package dev.daymor.ultimanexus.jvm.test.application.port.output.readable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortExistsById}
 * implementations.
 *
 * <p>
 * The contract verifies the boolean existence check returns
 * {@code true} when the identifier resolves to a persisted
 * fixture and {@code false} otherwise. It runs against any
 * persistence backend by supplying the template methods — no
 * Spring container required.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortReadableTest implements OutputPortExistsByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     private final UUID seededId = adapter.seed(new Company("Acme")).getId();
 *
 *     @Override
 *     public OutputPortExistsById<UUID> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return seededId;
 *     }
 *
 *     @Override
 *     public UUID nonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortExistsById
 * @since      0.9.0
 */
public interface OutputPortExistsByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortReadableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortExistsById} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortExistsById<I> portUnderTest();

    /**
     * Verifies the port reports {@code true} when the identifier
     * resolves to a persisted fixture.
     */
    @Test
    @DisplayName("Should return true when entity exists")
    default void shouldReturnTrueWhenEntityExists() {

        // Arrange
        final I id = existingId();

        // Act
        final boolean result = portUnderTest().existsById(id);

        // Assert
        assertThat(result).isTrue();
    }

    /**
     * Verifies the port reports {@code false} when the
     * identifier does not match any persisted fixture.
     */
    @Test
    @DisplayName("Should return false when entity does not exist")
    default void shouldReturnFalseWhenEntityDoesNotExist() {

        // Arrange
        final I id = nonExistentId();

        // Act
        final boolean result = portUnderTest().existsById(id);

        // Assert
        assertThat(result).isFalse();
    }
}
