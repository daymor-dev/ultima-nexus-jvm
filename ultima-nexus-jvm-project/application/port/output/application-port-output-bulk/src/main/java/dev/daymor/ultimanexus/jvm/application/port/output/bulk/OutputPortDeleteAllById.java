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
 * Output port for deleting a batch of entities by their
 * identifiers in one round-trip.
 *
 * <p>
 * {@code OutputPortDeleteAllById} is the outbound contract for
 * the body-driven bulk delete-by-IDs verb. Adapters that map to
 * an entity with no cascading children implement it via Spring
 * Data's {@code deleteAllByIdInBatch}; adapters whose entity
 * carries cascade, orphan removal, or lifecycle callbacks fall
 * back to {@code findAllById + deleteAll} so those side effects
 * still fire. Identifiers that match no row are silently ignored.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface MyRepository extends JpaRepository<Item, UUID>, OutputPortDeleteAllById<UUID> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortDeleteAllById<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes every {@link Identifiable} whose identifier appears
     * in {@code ids}. Unknown identifiers are ignored.
     *
     * @param ids the identifiers of the entities to delete; never
     *            {@code null} but may be empty.
     */
    void deleteAllById(List<I> ids);
}
