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

package dev.daymor.ultimanexus.jvm.application.port.output.writable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for deleting an entity from the data store.
 *
 * <p>
 * {@code OutputPortDeleteById} is the outbound contract that the
 * application layer uses to remove an entity by its identifier.
 * If no entity with the given ID exists, the implementation
 * performs no action. Infrastructure adapters (typically Spring
 * Data repositories) implement this interface.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface Repo extends JpaRepository<E, UUID>, OutputPortDeleteById<UUID> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortDeleteById<I extends Comparable<? super I> & Serializable> {

    /**
     * Delete an {@link Identifiable} with the specified ID.
     * If no model is found with the given ID, the method performs no action.
     *
     * @param id The ID of the {@link Identifiable} to delete.
     */
    void deleteById(I id);
}
