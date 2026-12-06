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
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;

/**
 * Output adapter for deleting an entity from the persistence layer
 * by its identifier.
 *
 * <p>
 * {@code OutputAdapterDeleteById} implements
 * {@link OutputPortDeleteById} and delegates to a data-source-specific
 * deletion via {@link #deleteSourceById(Comparable)}.
 * {@link Adaptable} pipelines convert the identifier before the
 * deletion and adapt the result afterward.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterDeleteById<UUID, Long> {
 *
 *     @Override
 *     public Void deleteSourceById(Long id) {
 *
 *         repository.deleteById(id);
 *         return null;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @author             Malcolm Rozé
 * @see                OutputPortDeleteById
 * @since              0.9.0
 */
public interface OutputAdapterDeleteById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> extends OutputPortDeleteById<I> {

    /**
     * Deletes an object data with the specified ID from the data source.
     *
     * @param  id The ID of the object to delete.
     * @return    Nothing.
     */
    Void deleteSourceById(I_ADAPTED id);

    /**
     * Gets the input adapters to adapt the ID before deleting the
     * source.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, Void> deleteByIdInputAdapters();

    /**
     * Gets the output adapters to perform an actions after deleting the source.
     *
     * @return The output adapters.
     */
    Adaptable<Void, Void, Void> deleteByIdOutputAdapters();

    @Override
    default void deleteById(final I id) {

        Adaptable.adaptProcess(id, deleteByIdInputAdapters(), deleteByIdOutputAdapters(), this::deleteSourceById);
    }
}
