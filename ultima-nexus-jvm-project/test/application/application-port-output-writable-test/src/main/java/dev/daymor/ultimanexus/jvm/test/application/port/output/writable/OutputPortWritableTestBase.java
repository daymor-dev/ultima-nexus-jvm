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

package dev.daymor.ultimanexus.jvm.test.application.port.output.writable;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Parent base interface for write-side output-port test
 * contracts.
 *
 * <p>
 * Centralises the shared template methods every writable
 * output-port contract needs: a freshly built non-persisted
 * model for save operations, a persisted-fixture identifier for
 * update / delete operations, an identifier that is not present
 * in the store, and a read-back hook for assertions. Concrete
 * test classes that compose multiple writable contracts
 * implement these methods exactly once.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortWritableTest
 *     implements OutputPortSaveContract<UUID, Company>, OutputPortDeleteByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public Company newTransientModel() {
 *
 *         return Company.builder().name("Acme").build();
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return adapter.seed(newTransientModel()).getId();
 *     }
 *
 *     @Override
 *     public UUID nonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 *
 *     @Override
 *     public OutputPortFindById<UUID, Company> readBackPort() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortWritableTestBase<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns a freshly built model without an assigned identifier.
     * Suitable input for the save contract.
     *
     * @return A transient model.
     */
    M newTransientModel();

    /**
     * Returns the identifier of an already-persisted fixture.
     * Suitable input for the update and delete contracts.
     *
     * @return The identifier of a persisted fixture.
     */
    I existingId();

    /**
     * Returns an identifier that no persisted fixture carries.
     * Used by the delete contract to assert idempotent behaviour.
     *
     * @return An identifier that is not present in the store.
     */
    I nonExistentId();

    /**
     * Returns the read port used to verify side-effects of the
     * writable operations (persistence after save, absence after
     * delete). Typically the same adapter instance that
     * implements the writable port under test.
     *
     * @return The read port.
     */
    OutputPortFindById<I, M> readBackPort();

    /**
     * Returns the model loaded from the read port for the given
     * identifier.
     *
     * @param  id The identifier to look up.
     * @return    An {@link Optional} with the persisted model,
     *            or empty when no row carries the identifier.
     */
    default Optional<M> readBack(final I id) {

        return readBackPort().findById(id);
    }
}
