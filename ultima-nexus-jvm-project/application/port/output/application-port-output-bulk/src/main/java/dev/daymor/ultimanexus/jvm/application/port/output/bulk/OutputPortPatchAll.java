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

package dev.daymor.ultimanexus.jvm.application.port.output.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for persisting a batch of already-patched entities
 * in one round-trip.
 *
 * <p>
 * Body-driven bulk PATCH carries one patch document per target
 * identifier. The service layer loads each target inside the
 * transactional boundary, applies the document via the entity's
 * {@code PatchApplier<M>}, collects the mutated entities, and
 * hands them to this port for the batch flush. Per-item failure
 * isolation (the {@code PARTIAL} / {@code BEST_EFFORT}
 * strategies) is handled in the service by calling the single-row
 * {@code dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById}
 * per item instead. Infrastructure adapters (typically Spring
 * Data repositories) implement this interface by delegating to
 * {@code saveAll}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface MyRepository extends JpaRepository<Item, UUID>, OutputPortPatchAll<UUID, Item> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortPatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Persists every already-patched entity in
     * {@code patchedEntities} as a batch.
     *
     * @param  patchedEntities the entities the service has loaded
     *                         and mutated; never {@code null} but
     *                         may be empty.
     * @return                 the persisted entities in
     *                         encounter order; never
     *                         {@code null}.
     */
    List<M> patchAll(List<? extends M> patchedEntities);
}
