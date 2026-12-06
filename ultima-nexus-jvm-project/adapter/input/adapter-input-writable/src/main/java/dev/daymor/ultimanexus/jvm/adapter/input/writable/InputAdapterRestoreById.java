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
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortRestoreById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for restoring a soft-deleted entity by its identifier.
 *
 * <p>
 * {@code InputAdapterRestoreById} bridges the external interface (for
 * example, a REST controller) to the {@link InputPortRestoreById} input
 * port, the inverse of {@link InputAdapterDeleteById}. It uses
 * {@link Adaptable} pipelines to convert the incoming identifier and to
 * adapt the response after the restore.
 * </p>
 *
 * {@snippet :
 * public class DraftController implements InputAdapterRestoreById<String, UUID, Draft, Void> {
 *
 *     @Override
 *     public Adaptable<String, UUID, Void> restoreByIdInputAdapters() {
 *
 *         return Adaptable.from(UUID::fromString);
 *     }
 *
 *     @Override
 *     public Adaptable<Void, Void, Void> restoreByIdOutputAdapters() {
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
 * @see                InputAdapterDeleteById
 * @since              0.9.0
 */
public interface InputAdapterRestoreById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Gets the input port for restoring an object by its ID.
     *
     * @return The input port.
     */
    InputPortRestoreById<I_ADAPTED, M> getInputPortRestoreById();

    /**
     * Restores a model with the specified ID.
     *
     * @param  id The ID of the model to restore.
     * @return    Nothing.
     */
    default Void restoreModelById(final I_ADAPTED id) {

        getInputPortRestoreById().restoreById(id);
        return null;
    }

    /**
     * Restores a model with the specified ID, evaluating a precondition
     * against the persisted target before the restore.
     *
     * @param  id           The ID of the model to restore.
     * @param  precondition The post-load guard.
     * @return              Nothing.
     */
    default Void restoreModelById(final I_ADAPTED id, final Predicate<VersionSnapshot> precondition) {

        getInputPortRestoreById().restoreById(id, precondition);
        return null;
    }

    /**
     * Gets the input adapters to adapt the ID before restoring the
     * model.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, OUT> restoreByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the response after restoring the
     * model.
     *
     * @return The output adapters.
     */
    Adaptable<Void, OUT, OUT> restoreByIdOutputAdapters();

    /**
     * Restore an object with the specified ID.
     *
     * @param  id The ID of the object to restore.
     * @return    An output.
     */
    default OUT restoreById(final I id) {

        return Adaptable.adaptProcess(id, restoreByIdInputAdapters(), restoreByIdOutputAdapters(),
            this::restoreModelById);
    }

    /**
     * Restore an object with the specified ID, evaluating a precondition
     * against the persisted target before the restore.
     *
     * @param  id           The ID of the object to restore.
     * @param  precondition The post-load guard.
     * @return              An output.
     */
    default OUT restoreById(final I id, final Predicate<VersionSnapshot> precondition) {

        return Adaptable.adaptProcess(id, restoreByIdInputAdapters(), restoreByIdOutputAdapters(),
            adaptedId -> restoreModelById(adaptedId, precondition));
    }
}
