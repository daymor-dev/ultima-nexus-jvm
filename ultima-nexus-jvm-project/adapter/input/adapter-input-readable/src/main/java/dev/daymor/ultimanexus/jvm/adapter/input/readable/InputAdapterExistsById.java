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

package dev.daymor.ultimanexus.jvm.adapter.input.readable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortExistsById;

/**
 * Input adapter for checking entity existence by its identifier.
 *
 * <p>
 * {@code InputAdapterExistsById} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortExistsById} input port. It uses
 * {@link Adaptable} pipelines to convert the incoming identifier
 * and the outgoing boolean result, enabling type-safe composition
 * between the web layer and the application layer.
 * </p>
 *
 * {@snippet :
 * public class MyController implements InputAdapterExistsById<String, UUID, Boolean> {
 *
 *     @Override
 *     public Adaptable<String, UUID, Boolean> existsByIdInputAdapters() {
 *
 *         return Adaptable.from(UUID::fromString);
 *     }
 *
 *     @Override
 *     public Adaptable<Boolean, Boolean, Boolean> existsByIdOutputAdapters() {
 *
 *         return Adaptable.identity();
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterExistsById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, OUT> {

    /**
     * Gets the input port for verifying if an object exists by its ID.
     *
     * @return The input port.
     */
    InputPortExistsById<I_ADAPTED> getInputPortExistsById();

    /**
     * Verify if the model exists by ID.
     *
     * @param  id The ID of the model to verify the existence.
     * @return    {@code true} if the model exists, {@code false} otherwise.
     */
    default boolean isModelPresentById(final I_ADAPTED id) {

        return getInputPortExistsById().existsById(id);
    }

    /**
     * Gets the input adapters to adapt the ID before verifying the existence
     * of the model.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, OUT> existsByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the response after verifying the
     * existence of the model.
     *
     * @return The output adapters.
     */
    Adaptable<Boolean, OUT, OUT> existsByIdOutputAdapters();

    /**
     * Verifies if an object with the specified ID exists.
     *
     * @param  id The ID of the object to check the existence.
     * @return    An output.
     */
    default OUT existsById(final I id) {

        return Adaptable.adaptProcess(id, existsByIdInputAdapters(), existsByIdOutputAdapters(),
            this::isModelPresentById);
    }
}
