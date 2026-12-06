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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import java.io.Serializable;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AsyncAdaptation;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiToOneAdaptable;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for fully updating an entity by its identifier.
 *
 * <p>
 * {@code InputAdapterUpdateById} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortUpdateById} input port. It uses
 * {@link BiAdaptable} pipelines to convert both the incoming
 * identifier and the input object into their domain
 * representations, and {@link Adaptable} pipelines to convert
 * the updated model back into the output representation.
 * </p>
 *
 * {@snippet :
 * public class MyController implements InputAdapterUpdateById<String, UUID, Dto, Item, Dto> {
 *
 *     @Override
 *     public
 *         BiAdaptable<String, Dto, UUID, Item, Dto>//
 *         updateByIdInputAdapters() {
 *
 *         return BiAdaptable.from(UUID::fromString, mapper::toEntity);
 *     }
 *
 *     @Override
 *     public Adaptable<Item, Dto, Dto> updateByIdOutputAdapters() {
 *
 *         return Adaptable.from(mapper::toDto);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input type.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterUpdateById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Gets the input port for updating an object by its ID.
     *
     * @return The input port.
     */
    InputPortUpdateById<I_ADAPTED, M> getInputPortUpdateById();

    /**
     * Update the model.
     *
     * @param  id    The id of the {@link Identifiable} to update.
     * @param  model The {@link Identifiable} to update.
     * @return       The updated model.
     */
    default M updateModelById(final I_ADAPTED id, final M model) {

        return getInputPortUpdateById().updateById(id, model);
    }

    /**
     * Update the model, evaluating a precondition against the
     * persisted target before the update.
     *
     * @param  id           The id of the {@link Identifiable} to update.
     * @param  model        The {@link Identifiable} to update.
     * @param  precondition The post-load guard.
     * @return              The updated model.
     */
    default M updateModelById(final I_ADAPTED id, final M model, final Predicate<VersionSnapshot> precondition) {

        return getInputPortUpdateById().updateById(id, model, precondition);
    }

    /**
     * Gets the input bi-adapters to adapt the id and the model before
     * updating the model.
     *
     * @return The input adapters.
     */
    BiAdaptable<I, IN, I_ADAPTED, M, OUT> updateByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the model after updating the model.
     *
     * @return The output adapters.
     */
    Adaptable<M, OUT, OUT> updateByIdOutputAdapters();

    /**
     * Update an object with the specified ID.
     *
     * @param  id     The id of the object to update.
     * @param  object The object to update.
     * @return        An output.
     */
    default OUT updateById(final I id, final IN object) {

        return BiToOneAdaptable.adaptProcess(id, object, updateByIdInputAdapters(), updateByIdOutputAdapters(),
            this::updateModelById);
    }

    /**
     * Update an object with the specified ID, evaluating a precondition
     * against the persisted target before the update.
     *
     * @param  id           The id of the object to update.
     * @param  object       The object to update.
     * @param  precondition The post-load guard.
     * @return              An output.
     */
    default OUT updateById(final I id, final IN object, final Predicate<VersionSnapshot> precondition) {

        return BiToOneAdaptable.adaptProcess(id, object, updateByIdInputAdapters(), updateByIdOutputAdapters(),
            (adaptedId, model) -> updateModelById(adaptedId, model, precondition));
    }

    /**
     * Updates an object asynchronously-friendly: runs the id and model
     * mapping and the persist, returning the updated model without the
     * output adapter.
     *
     * <p>
     * The output adapter builds a request-relative response that cannot be
     * read off the request thread once the servlet request is recycled. An
     * {@code @Async} update therefore dispatches this request-context-free
     * variant — the updated model is the asynchronous job's result, and the
     * input adapter's stop branch surfaces as the job's failure.
     * </p>
     *
     * @param  id     The id of the object to update.
     * @param  object The object to update.
     * @return        The updated model.
     */
    default M updateModelByIdFrom(final I id, final IN object) {

        return updateByIdInputAdapters().adapt(id, object).fold(this::updateModelById, AsyncAdaptation::stopped);
    }
}
