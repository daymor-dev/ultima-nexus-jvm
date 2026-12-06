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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.io.Serializable;

/**
 * Contract for deleting an entity by its identifier.
 *
 * <p>
 * {@code Deletable} is a write-side contract in the Ultima Nexus
 * hexagonal architecture. Input ports and application services
 * implement this interface to expose a delete-by-ID capability.
 * Implementations may choose to throw an exception when the entity
 * does not exist, or to silently ignore the request.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Deletable<UUID> {
 *
 *     @Override
 *     void deleteById(UUID id);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface Deletable<I extends Comparable<? super I> & Serializable> {

    /**
     * Delete an object with the specified ID.
     *
     * @param id The ID of the object to delete.
     */
    void deleteById(I id);
}
