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

package dev.daymor.ultimanexus.jvm.application.port.output.writable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for persisting an entity in the data store.
 *
 * <p>
 * {@code OutputPortSave} is the outbound contract that the
 * application layer uses to save a new or existing entity.
 * Infrastructure adapters (typically Spring Data repositories)
 * implement this interface, mapping the {@code save} call to the
 * underlying persistence mechanism.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface MyRepository extends JpaRepository<Item, UUID>, OutputPortSave<Item> {}
 * }
 *
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortSave<M extends Identifiable<?>> {

    /**
     * Save an {@link Identifiable}.
     *
     * @param  model The {@link Identifiable} to save.
     * @return       The saved {@link Identifiable}.
     */
    M save(M model);

    /**
     * Saves an {@link Identifiable} and returns it paired with the
     * freshness coordinates captured in the same transaction, so the
     * body and the {@link VersionSnapshot} are mutually consistent.
     * The default implementation pairs {@link #save(Identifiable)}
     * with an {@linkplain VersionSnapshot#EMPTY empty} snapshot.
     * Persistence adapters whose body type omits the version / audit
     * columns override this to read the snapshot off the managed
     * entity before mapping.
     *
     * @param  model The {@link Identifiable} to save.
     * @return       The saved model paired with its snapshot.
     */
    default VersionedResult<M> saveVersioned(final M model) {

        return VersionedResult.of(save(model));
    }
}
