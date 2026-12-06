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

package dev.daymor.ultimanexus.jvm.application.port.output.readable;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for retrieving an entity from the persistence layer.
 *
 * <p>
 * {@code OutputPortFindById} is the outbound contract that the
 * application layer uses to look up an entity by its identifier.
 * The method returns an {@link java.util.Optional} so that the
 * calling input port can decide how to handle a missing entity
 * (for example, by throwing a
 * {@code dev.daymor.ultimanexus.jvm.application.exception.NotFoundException}).
 * Infrastructure adapters (typically Spring Data repositories)
 * implement this interface.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyRepository extends JpaRepository<Company, UUID>, OutputPortFindById<UUID, Company> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Retrieves an {@link Identifiable} with the specified ID.
     * Returns an {@link Optional} containing the found model.
     *
     * @param  id The ID of the {@link Identifiable} to
     *            retrieve.
     * @return    An {@link Optional} that contains the
     *            {@link Identifiable} if found, or empty.
     */
    Optional<M> findById(I id);

    /**
     * Retrieves an {@link Identifiable} together with its freshness
     * coordinates, captured in the same lookup so the body and the
     * {@link VersionSnapshot} are mutually consistent. The default
     * implementation pairs {@link #findById(Comparable)} with an
     * {@linkplain VersionSnapshot#EMPTY empty} snapshot — correct for
     * resources without optimistic-lock or audit validators.
     * Persistence adapters whose body type omits the version / audit
     * columns (for example a DTO-mapped domain model) override this to
     * read the snapshot off the managed entity before mapping.
     *
     * @param  id The ID of the {@link Identifiable} to retrieve.
     * @return    An {@link Optional} containing the model paired with
     *            its snapshot if found, or empty.
     */
    default Optional<VersionedResult<M>> findByIdVersioned(final I id) {

        return findById(id).map(VersionedResult::of);
    }
}
