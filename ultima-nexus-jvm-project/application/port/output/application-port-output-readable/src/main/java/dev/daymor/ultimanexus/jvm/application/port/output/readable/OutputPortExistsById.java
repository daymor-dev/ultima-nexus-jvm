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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for checking entity existence in the persistence layer.
 *
 * <p>
 * {@code OutputPortExistsById} is the outbound contract that the
 * application layer uses to verify whether an entity with a given
 * identifier exists in the data store. Infrastructure adapters
 * (typically Spring Data repositories) implement this interface to
 * bridge the application layer to the actual persistence mechanism.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface Repo extends JpaRepository<E, UUID>, OutputPortExistsById<UUID> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortExistsById<I extends Comparable<? super I> & Serializable> {

    /**
     * Verify if an {@link Identifiable} exists with the specified ID.
     *
     * @param  id The ID of the {@link Identifiable} to
     *            verify the existence.
     * @return    {@code true} if the {@link Identifiable}
     *            exists, {@code false} otherwise.
     */
    boolean existsById(I id);
}
