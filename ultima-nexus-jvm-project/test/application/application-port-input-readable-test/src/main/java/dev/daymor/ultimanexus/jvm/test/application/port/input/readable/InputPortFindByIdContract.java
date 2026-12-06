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

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral contract for
 * {@link InputPortFindById} implementations.
 *
 * <p>
 * Asserts that {@link InputPortFindById#findById(Comparable)}
 * returns the expected model when the identifier resolves and
 * raises {@link NotFoundException} when it does not. The contract
 * is framework-free: implementing classes wire in their own port
 * and identifier fixtures without any Spring, JPA or HTTP context.
 * </p>
 *
 * {@snippet :
 * class MyServiceFindByIdContractTest implements InputPortFindByIdContract<Long, Company> {
 *
 *     private final MyService service = new MyService(new InMemoryRepo());
 *
 *     @Override
 *     public InputPortFindById<Long, Company> portUnderTestFindById() {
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
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortFindById
 * @since      0.9.0
 */
public interface InputPortFindByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortReadableTestBase<I, M> {

    /**
     * Returns the {@link InputPortFindById} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortFindById<I, M> portUnderTestFindById();

    /**
     * Asserts the port returns the persisted model when the
     * supplied identifier resolves.
     */
    @Test
    @DisplayName("Should return the persisted model when the id exists")
    default void shouldReturnPersistedModelWhenIdExists() {

        // Arrange
        final I id = existingId();
        final M expected = expectedModelForExistingId();

        // Act
        final M result = portUnderTestFindById().findById(id);

        // Assert
        assertThat(result).isEqualTo(expected);
    }

    /**
     * Asserts the port raises
     * {@link NotFoundException} when the supplied identifier
     * resolves to no persisted row.
     */
    @Test
    @DisplayName("Should throw NotFoundException when the id does not resolve to a row")
    default void shouldThrowNotFoundWhenIdDoesNotExist() {

        // Arrange
        final I missing = nonExistentId();

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestFindById().findById(missing)).isInstanceOf(NotFoundException.class);
    }
}
