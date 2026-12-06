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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Vendor-neutral base interface for write-side input-port
 * contract tests.
 *
 * <p>
 * Centralises the template-method fixtures every write-side
 * {@code Contract} interface needs: a freshly built model without
 * an identifier (for save), a model that is already persisted
 * (for update / delete / patch), an identifier that resolves to no
 * persisted entity (for the not-found path), and a mutator that
 * returns a copy of an existing model with one field changed (for
 * the update/patch happy path). Concrete test classes implement
 * these once and can compose
 * {@link InputPortSaveContract},
 * {@link InputPortUpdateByIdContract},
 * {@link InputPortDeleteByIdContract} and
 * {@link InputPortApplyPatchByIdContract} without redeclaring the
 * fixtures.
 * </p>
 *
 * <p>
 * This base is deliberately framework-free: it does not depend on
 * Spring, JPA, or any container, so the same contract can be
 * driven by a plain in-memory fake, a Testcontainers-backed
 * integration harness, or a Spring slice test.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type the write-side
 *             ports operate on.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortWritableTestBase<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Builds a fresh model whose {@link Identifiable#getId()}
     * returns {@code null}. Used by the save contract to exercise
     * the "no id yet" happy path.
     *
     * @return A new transient model; never {@code null} and with
     *         a {@code null} identifier.
     */
    M newModelWithoutId();

    /**
     * Persists a fresh model and returns it as the data layer
     * sees it (managed instance, generated id, default-valued
     * persistence columns). Used by the update, delete, and patch
     * contracts to obtain a target row.
     *
     * @return A persisted model with a non-{@code null}
     *         identifier; never {@code null}.
     */
    M persistFreshModel();

    /**
     * Returns an identifier that resolves to no persisted entity
     * so the write-side contracts can exercise the not-found
     * path.
     *
     * @return An identifier that maps to no row; never
     *         {@code null}.
     */
    I nonExistentId();

    /**
     * Returns a copy of {@code source} with one mutable field
     * changed so the update / patch contracts can assert the new
     * value was persisted. The returned model carries the same
     * identifier as {@code source}.
     *
     * @param  source A persisted model returned by
     *                {@link #persistFreshModel()}.
     * @return        A mutated copy carrying the same identifier
     *                as {@code source}; never {@code null}.
     */
    M mutate(M source);
}
