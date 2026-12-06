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

package dev.daymor.ultimanexus.jvm.application.port.input.readable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.Existable;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for checking entity existence by identifier.
 *
 * <p>
 * {@code InputPortExistsById} provides a default implementation of
 * the {@link Existable} contract that delegates directly to an
 * {@link OutputPortExistsById}. Application services only need to
 * supply the output port via {@link #getOutputPortExistsById()};
 * the existence check logic is handled automatically.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortExistsById<UUID> {
 *
 *     private final CompanyOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortExistsById<UUID> getOutputPortExistsById() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        Existable
 * @since      0.9.0
 */
public interface InputPortExistsById<I extends Comparable<? super I> & Serializable> extends Existable<I> {

    /**
     * Gets the output port for verifying if an object exists by its ID.
     *
     * @return The output port.
     */
    OutputPortExistsById<I> getOutputPortExistsById();

    /**
     * Verify if an {@link Identifiable} exists with the specified ID.
     *
     * @param  id The ID of the {@link Identifiable} to
     *            verify the existence.
     * @return    {@code true} if the {@link Identifiable}
     *            exists, {@code false} otherwise.
     */
    @Override
    default boolean existsById(final I id) {

        return getOutputPortExistsById().existsById(id);
    }
}
