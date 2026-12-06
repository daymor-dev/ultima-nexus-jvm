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

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral contract for
 * {@link InputPortDeleteById} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortDeleteById#deleteById(Comparable)} completes
 * without throwing when the target row exists and raises
 * {@link NotFoundException} when the identifier resolves to
 * nothing. The unconditional overload — equivalent to passing an
 * always-true precondition — is the surface this contract
 * exercises; conditional-delete behaviour is covered by separate
 * contracts when the implementing service opts in to
 * {@code @Version}-aware deletes.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type the parent
 *             template-method fixtures bind to; delete itself does
 *             not return a model but the shared
 *             {@link InputPortWritableTestBase} parent requires
 *             {@code M} so several write-side contracts can
 *             compose in one concrete test class.
 * @author     Malcolm Rozé
 * @see        InputPortDeleteById
 * @since      0.9.0
 */
public interface InputPortDeleteByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link InputPortDeleteById} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortDeleteById<I, M> portUnderTestDeleteById();

    /**
     * Asserts the port completes without throwing when the
     * supplied identifier resolves to a persisted row.
     */
    @Test
    @DisplayName("Should complete normally when the persisted target exists")
    default void shouldDeleteWhenIdExists() {

        // Arrange
        final M persisted = persistFreshModel();
        final I id = persisted.getId();

        // Act / Assert
        assertThatCode(() -> portUnderTestDeleteById().deleteById(id)).doesNotThrowAnyException();
    }

    /**
     * Asserts the port raises {@link NotFoundException} when the
     * supplied identifier resolves to no persisted row.
     */
    @Test
    @DisplayName("Should throw NotFoundException when the id resolves to no persisted row")
    default void shouldThrowNotFoundWhenIdDoesNotExist() {

        // Arrange
        final I missing = nonExistentId();

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestDeleteById().deleteById(missing)).isInstanceOf(NotFoundException.class);
    }
}
