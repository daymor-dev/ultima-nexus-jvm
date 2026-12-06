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

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vendor-neutral contract for
 * {@link InputPortApplyPatchById} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortApplyPatchById#applyPatchById(Comparable, Patch, PatchApplier)}
 * loads the target row, hands it to the supplied
 * {@link PatchApplier}, persists the merged result, and returns
 * the patched model — all inside a single transactional boundary
 * so a lazily-loaded JPA collection traversed by the applier does
 * not raise {@code LazyInitializationException}. When the path
 * identifier resolves to nothing, the contract asserts
 * {@link NotFoundException} is raised.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortApplyPatchById
 * @since      0.9.0
 */
public interface InputPortApplyPatchByIdContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends InputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link InputPortApplyPatchById} implementation
     * the contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortApplyPatchById<I, M> portUnderTestApplyPatchById();

    /**
     * Builds a patch document the contract can dispatch against
     * the persisted target. Implementations typically return a
     * partial-DTO {@code MergeDtoPatch} mutating one nullable
     * scalar so the test does not need to know the entity's wire
     * format.
     *
     * @return A patch document targeting the persisted entity;
     *         never {@code null}.
     */
    Patch buildPatchForExistingTarget();

    /**
     * Returns the entity-specific {@link PatchApplier} the
     * service-layer dispatcher resolves at runtime. The
     * annotation processor emits one {@code {Entity}PatchApplier}
     * per entity; concrete test classes wire that bean in.
     *
     * @return The applier the port should dispatch through;
     *         never {@code null}.
     */
    PatchApplier<M> patchApplier();

    /**
     * Asserts the port returns the merged model carrying the
     * same identifier as the persisted target.
     */
    @Test
    @DisplayName("Should apply the patch and return the merged model when the target exists")
    default void shouldApplyPatchAndReturnMergedModelWhenIdExists() {

        // Arrange
        final M persisted = persistFreshModel();
        final I id = persisted.getId();
        final Patch patch = buildPatchForExistingTarget();

        // Act
        final M patched = portUnderTestApplyPatchById().applyPatchById(id, patch, patchApplier());

        // Assert
        assertThat(patched.getId()).isEqualTo(id);
    }

    /**
     * Asserts the port raises {@link NotFoundException} when the
     * path identifier resolves to no persisted row.
     */
    @Test
    @DisplayName("Should throw NotFoundException when the path id resolves to no persisted row")
    default void shouldThrowNotFoundWhenIdDoesNotExist() {

        // Arrange
        final I missing = nonExistentId();
        final Patch patch = buildPatchForExistingTarget();
        final PatchApplier<M> applier = patchApplier();

        // Act / Assert
        assertThatThrownBy(() -> portUnderTestApplyPatchById().applyPatchById(missing, patch, applier))
            .isInstanceOf(NotFoundException.class);
    }
}
