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
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for deleting an entity by its identifier.
 *
 * <p>
 * {@code InputAdapterDeleteById} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortDeleteById} input port. It uses
 * {@link Adaptable} pipelines to convert the incoming identifier
 * and to adapt the response after deletion.
 * </p>
 *
 * {@snippet :
 * public class CompanyController implements InputAdapterDeleteById<String, UUID, Company, Void> {
 *
 *     @Override
 *     public Adaptable<String, UUID, Void> deleteByIdInputAdapters() {
 *
 *         return Adaptable.from(UUID::fromString);
 *     }
 *
 *     @Override
 *     public Adaptable<Void, Void, Void> deleteByIdOutputAdapters() {
 *
 *         return Adaptable.identity();
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterDeleteById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Gets the input port for deleting an object by its ID.
     *
     * @return The input port.
     */
    InputPortDeleteById<I_ADAPTED, M> getInputPortDeleteById();

    /**
     * Deletes a model with the specified ID.
     *
     * @param  id The ID of the model to delete.
     * @return    Nothing.
     */
    default Void deleteModelById(final I_ADAPTED id) {

        getInputPortDeleteById().deleteById(id);
        return null;
    }

    /**
     * Deletes a model with the specified ID, evaluating a precondition
     * against the persisted target before the delete.
     *
     * @param  id           The ID of the model to delete.
     * @param  precondition The post-load guard.
     * @return              Nothing.
     */
    default Void deleteModelById(final I_ADAPTED id, final Predicate<VersionSnapshot> precondition) {

        getInputPortDeleteById().deleteById(id, precondition);
        return null;
    }

    /**
     * Gets the input adapters to adapt the ID before deleting the
     * model.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, OUT> deleteByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the response after deleting the model.
     *
     * @return The output adapters.
     */
    Adaptable<Void, OUT, OUT> deleteByIdOutputAdapters();

    /**
     * Delete an object with the specified ID.
     *
     * @param  id The ID of the object to delete.
     * @return    An output.
     */
    default OUT deleteById(final I id) {

        return Adaptable.adaptProcess(id, deleteByIdInputAdapters(), deleteByIdOutputAdapters(), this::deleteModelById);
    }

    /**
     * Delete an object with the specified ID, evaluating a precondition
     * against the persisted target before the delete.
     *
     * @param  id           The ID of the object to delete.
     * @param  precondition The post-load guard.
     * @return              An output.
     */
    default OUT deleteById(final I id, final Predicate<VersionSnapshot> precondition) {

        return Adaptable.adaptProcess(id, deleteByIdInputAdapters(), deleteByIdOutputAdapters(),
            adaptedId -> deleteModelById(adaptedId, precondition));
    }

    /**
     * Deletes an object asynchronously-friendly: runs the id mapping and
     * the delete without the output adapter.
     *
     * <p>
     * The output adapter builds a request-relative response that cannot be
     * read off the request thread once the servlet request is recycled. An
     * {@code @Async} delete therefore dispatches this request-context-free
     * variant — the input adapter's stop branch surfaces as the job's
     * failure.
     * </p>
     *
     * @param  id The ID of the object to delete.
     * @return    {@code null} once the delete completes.
     */
    default Void deleteModelByIdFrom(final I id) {

        return deleteByIdInputAdapters().adapt(id).fold(this::deleteModelById, AsyncAdaptation::stopped);
    }
}
