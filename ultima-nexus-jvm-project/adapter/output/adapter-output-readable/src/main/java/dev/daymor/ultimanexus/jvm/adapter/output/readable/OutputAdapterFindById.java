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

package dev.daymor.ultimanexus.jvm.adapter.output.readable;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for retrieving an {@link Identifiable} from the
 * persistence layer by its identifier.
 *
 * <p>
 * {@code OutputAdapterFindById} implements {@link OutputPortFindById}
 * and delegates to a data-source-specific lookup via
 * {@link #findSourceById(Comparable)}. {@link dev.daymor.ultimanexus.jvm.adapter.Adaptable} pipelines
 * convert the identifier before the query and the source object
 * after the query, enabling type-safe mapping between the domain
 * model and the persistence representation.
 * </p>
 *
 * {@snippet :
 * public class MyPort implements OutputAdapterFindById<UUID, Long, Entity, Item> {
 *
 *     @Override
 *     public Optional<Entity> findSourceById(Long id) {
 *
 *         return repository.findById(id);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortFindById
 * @since              0.9.0
 */
public interface OutputAdapterFindById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortFindById<I, M> {

    /**
     * Retrieves an object data with the specified ID from the data source.
     *
     * @param  id The ID of the object to retrieve.
     * @return    An {@link Optional} containing the source object if found, or
     *            empty if not found.
     */
    Optional<S> findSourceById(I_ADAPTED id);

    /**
     * Gets the input adapters to adapt the ID before querying the source.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, Optional<M>> findByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the source object after querying the
     * source.
     *
     * @return The output adapters.
     */
    Adaptable<Optional<S>, Optional<M>, Optional<M>> findByIdOutputAdapters();

    @Override
    default Optional<M> findById(final I id) {

        return Adaptable.adaptProcess(id, findByIdInputAdapters(), findByIdOutputAdapters(), this::findSourceById);
    }
}
