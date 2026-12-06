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

package dev.daymor.ultimanexus.jvm.test.application.port.input.bulk;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Vendor-neutral base interface for bulk input-port contract
 * tests.
 *
 * <p>
 * Centralises the template-method fixtures every bulk
 * {@code Contract} interface needs: factories for fresh and
 * persisted models, a non-existent identifier for the
 * {@code SKIPPED} path, a mutator that returns an edited copy of
 * a persisted model for batch updates / patches, and a default
 * {@link BulkLimits} large enough for the per-test payload sizes
 * the contracts iterate. Concrete test classes implement these
 * once and the implementing class can compose
 * {@link InputPortSaveAllContract},
 * {@link InputPortUpdateAllContract},
 * {@link InputPortDeleteAllByIdContract} and
 * {@link InputPortPatchAllContract} without redeclaring the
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
 * @param  <M> The {@link Identifiable} model type the bulk-write
 *             ports operate on.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortBulkTestBase<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Default {@code maxItems} and {@code maxAffectedRows} cap
     * the {@link #defaultLimits()} factory installs — large
     * enough for the per-test payloads the contracts dispatch
     * (typically a handful of items), small enough to keep a
     * misconfigured fake from accepting unbounded input.
     */
    int DEFAULT_LIMIT_CAP = 1024;

    /**
     * Builds a list of fresh models, each carrying a
     * {@code null} identifier, sized to {@code count}. Used by
     * the save-all contract to exercise the batch-persist happy
     * path.
     *
     * @param  count The number of fresh models to build; must be
     *               positive.
     * @return       A list of {@code count} transient models;
     *               never {@code null} and {@code List#size()} ==
     *               {@code count}.
     */
    List<M> newModelsWithoutId(int count);

    /**
     * Persists {@code count} fresh models and returns them in
     * insertion order. Used by the update-all, patch-all, and
     * delete-all contracts to obtain a batch of target rows.
     *
     * @param  count The number of models to persist; must be
     *               positive.
     * @return       The persisted models in insertion order;
     *               never {@code null}.
     */
    List<M> persistFreshModels(int count);

    /**
     * Returns an identifier that resolves to no persisted row so
     * the delete-all contract can exercise the {@code SKIPPED}
     * outcome.
     *
     * @return An identifier that maps to no row; never
     *         {@code null}.
     */
    I nonExistentId();

    /**
     * Returns a copy of {@code source} with one mutable field
     * changed so the update-all / patch-all contracts can assert
     * the new value was persisted. The returned model carries
     * the same identifier as {@code source}.
     *
     * @param  source A persisted model returned by
     *                {@link #persistFreshModels(int)}.
     * @return        A mutated copy carrying the same identifier
     *                as {@code source}; never {@code null}.
     */
    M mutate(M source);

    /**
     * Returns a {@link BulkLimits} sized to accept the per-test
     * payloads the contracts dispatch (typically 3 items). Tests
     * that need to exercise the safety caps build their own
     * {@code BulkLimits} inline.
     *
     * @return A default safety envelope; never {@code null}.
     */
    default BulkLimits defaultLimits() {

        return BulkLimits.of(DEFAULT_LIMIT_CAP, DEFAULT_LIMIT_CAP, Map.<BulkOperation, BulkSafety>of(), BulkSafety.OFF);
    }
}
