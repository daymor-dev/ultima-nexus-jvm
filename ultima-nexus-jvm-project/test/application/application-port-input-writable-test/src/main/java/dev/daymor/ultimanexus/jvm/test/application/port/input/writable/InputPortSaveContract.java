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

package dev.daymor.ultimanexus.jvm.test.application.port.input.writable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral contract for
 * {@link InputPortSave} implementations.
 *
 * <p>
 * Asserts that {@link InputPortSave#save(Identifiable)} persists a
 * model whose identifier is {@code null}, returns the saved model
 * with a generated identifier, and raises
 * {@link InvalidInputException} when invoked with a model that
 * already carries an identifier — preventing accidental updates
 * through the save path.
 * </p>
 *
 * {@snippet :
 * class MyServiceSaveContractTest implements InputPortSaveContract<Long, Company> {
 *
 *     private final MyService service = new MyService(new InMemoryRepo());
 *
 *     @Override
 *     public InputPortSave<Long, Company> portUnderTestSave() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Company newModelWithoutId() {
 *
 *         return Company.builder().name("Acme").build();
 *     }
 *
 *     @Override
 *     public Company persistFreshModel() {
 *
 *         return service.save(newModelWithoutId());
 *     }
 *
 *     @Override
 *     public Long nonExistentId() {
 *
 *         return -1L;
 *     }
 *
 *     @Override
 *     public Company mutate(final Company source) {
 *
 *         return source.toBuilder().name(source.getName() + "-edit").build();
 *     }
 * }
 * }
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortSave
 * @since      0.9.0
 */
public interface InputPortSaveContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link InputPortSave} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortSave<I, M> portUnderTestSave();

    /**
     * Asserts the port persists the supplied transient model and
     * returns it carrying a generated identifier.
     */
    @Test
    @DisplayName("Should persist the model and return a generated id when the input id is null")
    default void shouldPersistModelAndReturnGeneratedIdWhenIdIsNull() {

        // Arrange
        final M transientModel = newModelWithoutId();

        // Act
        final M saved = portUnderTestSave().save(transientModel);

        // Assert
        assertThat(saved.getId()).isNotNull();
    }

    /**
     * Asserts the port raises {@link InvalidInputException} when
     * invoked with a model that already carries an identifier,
     * preventing accidental updates through the save path.
     */
    @Test
    @DisplayName("Should throw InvalidInputException when the model already carries an id")
    default void shouldThrowInvalidInputWhenModelAlreadyHasId() {

        // Arrange
        final M persisted = persistFreshModel();

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestSave().save(persisted)).isInstanceOf(InvalidInputException.class);
    }
}
