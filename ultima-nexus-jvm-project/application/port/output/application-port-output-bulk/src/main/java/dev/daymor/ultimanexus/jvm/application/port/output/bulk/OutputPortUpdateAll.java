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
 * Output port for persisting a batch of full-replacement entity
 * states in one round-trip.
 *
 * <p>
 * {@code OutputPortUpdateAll} is the outbound contract for the
 * all-or-nothing path of a bulk full-update — every item carries
 * its identifier and replaces the existing row wholesale. The
 * service layer is responsible for rejecting items without an ID
 * before invoking this port; per-item failure isolation is
 * handled there by calling the single-row
 * {@code dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById}
 * per item instead. Infrastructure adapters (typically Spring
 * Data repositories) implement this interface by delegating to
 * {@code saveAll}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface MyRepository extends JpaRepository<Item, UUID>, OutputPortUpdateAll<UUID, Item> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortUpdateAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Persists every entity in {@code items} as a batch,
     * replacing the existing row matched by each item's
     * identifier.
     *
     * @param  items the replacement entity states; never
     *               {@code null} but may be empty. Each item must
     *               carry a non-null identifier.
     * @return       the persisted entities in encounter order;
     *               never {@code null}.
     */
    List<M> updateAll(List<? extends M> items);
}
