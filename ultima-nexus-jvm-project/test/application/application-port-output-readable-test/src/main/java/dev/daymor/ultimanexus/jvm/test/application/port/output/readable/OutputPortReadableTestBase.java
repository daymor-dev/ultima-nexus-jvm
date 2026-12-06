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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Parent base interface for read-side output-port test contracts.
 *
 * <p>
 * Centralises the shared template methods every readable
 * output-port contract needs: an identifier that resolves to a
 * persisted fixture, and an identifier that does not. Concrete
 * test classes that compose multiple readable contracts implement
 * these methods exactly once.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortReadableTest
 *     implements OutputPortFindByIdContract<UUID, Company>, OutputPortExistsByIdContract<UUID> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     private final UUID seededId = adapter.seed(new Company("Acme")).getId();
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
 *
 *     // ... port-specific getters
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortReadableTestBase<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the identifier of an already-persisted fixture.
     * Used by the read-side contracts to assert a hit.
     *
     * @return The identifier of a persisted fixture.
     */
    I existingId();

    /**
     * Returns an identifier that no persisted fixture carries.
     * Used by the read-side contracts to assert a miss.
     *
     * @return An identifier that is not present in the store.
     */
    I nonExistentId();
}
