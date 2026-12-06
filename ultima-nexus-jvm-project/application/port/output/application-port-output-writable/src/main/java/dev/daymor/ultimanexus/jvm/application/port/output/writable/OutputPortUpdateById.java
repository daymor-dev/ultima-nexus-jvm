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

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for fully updating an entity in the data store.
 *
 * <p>
 * {@code OutputPortUpdateById} is the outbound contract that the
 * application layer uses to replace an existing entity by its
 * identifier. Unlike a simple {@code save}, this port explicitly
 * receives the target ID so that implementations can enforce
 * identity consistency at the persistence level. Infrastructure
 * adapters implement this interface.
 * </p>
 *
 * <p>
 * The {@code id} argument is authoritative: an implementation writes
 * the row that identifier names, whether the model carries the same
 * identifier or none. Front ends refuse a model that carries another
 * identifier before they reach this port.
 * </p>
 *
 * {@snippet :
 * @Component
 * public class CompanyOutputPort implements OutputPortUpdateById<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     @Override
 *     public Company updateById(final UUID id, final Company model) {
 *
 *         return repository.save(model.toBuilder().id(id).build());
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortUpdateById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Update the {@link Identifiable} the {@code id} names.
     *
     * @param  id    The id of the {@link Identifiable} to
     *               update.
     * @param  model The {@link Identifiable} to update.
     * @return       The updated {@link Identifiable}.
     */
    M updateById(I id, M model);

    /**
     * Updates an {@link Identifiable} and returns it paired with the
     * freshness coordinates captured in the same transaction, so the
     * body and the {@link VersionSnapshot} are mutually consistent
     * (the snapshot reflects the post-update {@code @Version} /
     * last-modified value). The default implementation pairs
     * {@link #updateById(Comparable, Identifiable)} with an
     * {@linkplain VersionSnapshot#EMPTY empty} snapshot. Persistence
     * adapters whose body type omits the version / audit columns
     * override this to read the snapshot off the managed entity before
     * mapping.
     *
     * @param  id    The id of the {@link Identifiable} to update.
     * @param  model The {@link Identifiable} to update.
     * @return       The updated model paired with its snapshot.
     */
    default VersionedResult<M> updateByIdVersioned(final I id, final M model) {

        return VersionedResult.of(updateById(id, model));
    }
}
