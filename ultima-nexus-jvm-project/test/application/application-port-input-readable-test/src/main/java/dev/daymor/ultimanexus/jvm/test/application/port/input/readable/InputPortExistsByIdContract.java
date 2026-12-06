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

package dev.daymor.ultimanexus.jvm.test.application.port.input.readable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral contract for
 * {@link InputPortExistsById} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortExistsById#existsById(Comparable)} returns
 * {@code true} when the supplied identifier resolves to a
 * persisted row and {@code false} otherwise. The contract is
 * framework-free: implementing classes wire in their own port and
 * identifier fixtures without any Spring, JPA or HTTP context.
 * </p>
 *
 * {@snippet :
 * class MyServiceExistsByIdContractTest implements InputPortExistsByIdContract<Long, Company> {
 *
 *     private final MyService service = new MyService(new InMemoryRepo());
 *
 *     @Override
 *     public InputPortExistsById<Long> portUnderTestExistsById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Long existingId() {
 *
 *         return service.save(Company.builder().name("Acme").build()).getId();
 *     }
 *
 *     @Override
 *     public Long nonExistentId() {
 *
 *         return -1L;
 *     }
 *
 *     @Override
 *     public Company expectedModelForExistingId() {
 *
 *         return service.findById(existingId());
 *     }
 * }
 * }
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type the parent
 *             template-method fixtures bind to; not consumed by
 *             the existence checks themselves but required by the
 *             shared {@link InputPortReadableTestBase} parent so
 *             several read-side contracts can compose in one
 *             concrete test class.
 * @author     Malcolm Rozé
 * @see        InputPortExistsById
 * @since      0.9.0
 */
public interface InputPortExistsByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortReadableTestBase<I, M> {

    /**
     * Returns the {@link InputPortExistsById} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortExistsById<I> portUnderTestExistsById();

    /**
     * Asserts the port returns {@code true} when the supplied
     * identifier resolves to a persisted row.
     */
    @Test
    @DisplayName("Should return true when the id exists")
    default void shouldReturnTrueWhenIdExists() {

        // Arrange
        final I id = existingId();

        // Act
        final boolean exists = portUnderTestExistsById().existsById(id);

        // Assert
        assertThat(exists).isTrue();
    }

    /**
     * Asserts the port returns {@code false} when the supplied
     * identifier resolves to no persisted row.
     */
    @Test
    @DisplayName("Should return false when the id does not resolve to a row")
    default void shouldReturnFalseWhenIdDoesNotExist() {

        // Arrange
        final I missing = nonExistentId();

        // Act
        final boolean exists = portUnderTestExistsById().existsById(missing);

        // Assert
        assertThat(exists).isFalse();
    }
}
