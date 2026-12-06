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
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral contract for
 * {@link InputPortUpdateById} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortUpdateById#updateById(Comparable, Identifiable)}
 * returns the updated model when the persisted target exists,
 * raises {@link NotFoundException} when the path identifier
 * resolves to nothing, and raises {@link InvalidInputException}
 * when the model carries no identifier or one that does not match
 * the path identifier.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortUpdateById
 * @since      0.9.0
 */
public interface InputPortUpdateByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link InputPortUpdateById} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortUpdateById<I, M> portUnderTestUpdateById();

    /**
     * Asserts the port returns the updated model carrying the
     * same identifier as the persisted target.
     */
    @Test
    @DisplayName("Should return the updated model when the persisted target exists")
    default void shouldReturnUpdatedModelWhenIdExists() {

        // Arrange
        final M persisted = persistFreshModel();
        final I id = persisted.getId();
        final M mutated = mutate(persisted);

        // Act
        final M updated = portUnderTestUpdateById().updateById(id, mutated);

        // Assert
        assertThat(updated.getId()).isEqualTo(id);
    }

    /**
     * Asserts the port raises {@link NotFoundException} (or
     * {@link InvalidInputException} when the path/body id
     * mismatch is detected first) when the path identifier
     * resolves to no persisted row.
     */
    @Test
    @DisplayName("Should throw NotFoundException when the path id resolves to no persisted row")
    default void shouldThrowNotFoundWhenIdDoesNotExist() {

        // Arrange
        final I missing = nonExistentId();
        final M persisted = persistFreshModel();
        final M mutated = mutate(persisted);

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestUpdateById().updateById(missing, mutated))
            .isInstanceOfAny(NotFoundException.class, InvalidInputException.class);
    }

    /**
     * Asserts the port raises {@link InvalidInputException} (or
     * {@link NotFoundException} when the resolved-path id is
     * checked first) when the path identifier and the body
     * identifier disagree.
     */
    @Test
    @DisplayName("Should throw InvalidInputException when the path id and model id disagree")
    default void shouldThrowInvalidInputWhenPathAndModelIdDisagree() {

        // Arrange
        final M persisted = persistFreshModel();
        final I otherId = nonExistentId();
        final M mutated = mutate(persisted);

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestUpdateById().updateById(otherId, mutated))
            .isInstanceOfAny(InvalidInputException.class, NotFoundException.class);
    }
}
