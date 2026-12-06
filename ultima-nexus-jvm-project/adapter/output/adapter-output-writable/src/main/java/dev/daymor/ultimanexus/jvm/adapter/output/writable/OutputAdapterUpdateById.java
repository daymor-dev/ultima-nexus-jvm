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

package dev.daymor.ultimanexus.jvm.adapter.output.writable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiToOneAdaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for fully updating an entity in the persistence
 * layer by its identifier.
 *
 * <p>
 * {@code OutputAdapterUpdateById} implements
 * {@link OutputPortUpdateById} and delegates to a data-source-specific
 * update via {@link #updateSourceById(Comparable, Identifiable)}.
 * {@link BiAdaptable} pipelines convert both the identifier and the
 * model before the update, and {@link Adaptable} pipelines convert
 * the persisted source back into the domain model.
 * </p>
 *
 * {@snippet :
 * public class MyPort implements OutputAdapterUpdateById<UUID, Long, Entity, Item> {
 *
 *     @Override
 *     public Entity updateSourceById(Long id, Entity source) {
 *
 *         return repository.save(source);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortUpdateById
 * @since              0.9.0
 */
public interface OutputAdapterUpdateById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortUpdateById<I, M> {

    /**
     * Update the source object.
     *
     * @param  id     The id of the source to update.
     * @param  source The source to update.
     * @return        The updated source object.
     */
    S updateSourceById(I_ADAPTED id, S source);

    /**
     * Gets the input adapters to adapt the input before updating the
     * source.
     *
     * @return The input adapters.
     */
    BiAdaptable<I, M, I_ADAPTED, S, M> updateByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the source object after
     * updating the source.
     *
     * @return The output adapters.
     */
    Adaptable<S, M, M> updateByIdOutputAdapters();

    @Override
    default M updateById(final I id, final M model) {

        return BiToOneAdaptable.adaptProcess(id, model, updateByIdInputAdapters(), updateByIdOutputAdapters(),
            this::updateSourceById);
    }
}
