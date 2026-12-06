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

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;

/**
 * Output adapter for checking entity existence in the persistence
 * layer by its identifier.
 *
 * <p>
 * {@code OutputAdapterExistsById} implements
 * {@link OutputPortExistsById} and delegates to a data-source-specific
 * existence check via {@link #sourceExistsById(Comparable)}.
 * {@link Adaptable} pipelines convert the identifier before the check
 * and the boolean result after the check, enabling type-safe mapping
 * between the domain layer and the persistence representation.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterExistsById<UUID, Long> {
 *
 *     @Override
 *     public Boolean sourceExistsById(Long id) {
 *
 *         return repository.existsById(id);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @author             Malcolm Rozé
 * @see                OutputPortExistsById
 * @since              0.9.0
 */
public interface OutputAdapterExistsById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> extends OutputPortExistsById<I> {

    /**
     * Verifying if an object data with the specified ID exists from the data
     * source.
     *
     * @param  id The ID of the object to verify the existence.
     * @return    {@code true} if the source object exists, {@code false}
     *            otherwise.
     */
    Boolean sourceExistsById(I_ADAPTED id);

    /**
     * Gets the input adapters to adapt the ID before verifying the existence
     * the source.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, Boolean> existsByIdInputAdapters();

    /**
     * Gets the output adapters to perform an actions after verifying the
     * existence of the source.
     *
     * @return The output adapters.
     */
    Adaptable<Boolean, Boolean, Boolean> existsByIdOutputAdapters();

    @Override
    default boolean existsById(final I id) {

        return Adaptable.adaptProcess(id, existsByIdInputAdapters(), existsByIdOutputAdapters(),
            this::sourceExistsById);
    }
}
