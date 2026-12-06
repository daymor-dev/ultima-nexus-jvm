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

import java.util.List;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for persisting a batch of new entities in one
 * round-trip.
 *
 * <p>
 * {@code OutputPortSaveAll} is the outbound contract the
 * application layer uses for the all-or-nothing path of a bulk
 * create — every item is inserted inside a single transaction,
 * benefiting from the JDBC batching defaults
 * ({@code hibernate.jdbc.batch_size}, {@code order_inserts}).
 * Per-item failure isolation (the {@code PARTIAL} /
 * {@code BEST_EFFORT} strategies) is handled by the service
 * layer, which calls the single-row
 * {@code dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave}
 * per item instead. Infrastructure adapters (typically Spring
 * Data repositories) implement this interface by delegating to
 * {@code saveAll}.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface MyRepository extends JpaRepository<Item, UUID>, OutputPortSaveAll<Item> {}
 * }
 *
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortSaveAll<M extends Identifiable<?>> {

    /**
     * Persists every entity in {@code items} as a batch.
     *
     * @param  items the entities to insert; never {@code null}
     *               but may be empty.
     * @return       the persisted entities in encounter order,
     *               each carrying its generated identifier; never
     *               {@code null}.
     */
    List<M> saveAll(List<? extends M> items);
}
