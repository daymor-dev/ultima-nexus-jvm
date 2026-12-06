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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.io.Serializable;

/**
 * Contract for checking the existence of an entity by its identifier.
 *
 * <p>
 * {@code Existable} is a read-side contract in the Ultima Nexus
 * hexagonal architecture. Input ports and application services
 * implement this interface to expose an existence-check capability
 * without retrieving the full entity. This is useful for
 * guard-clause validations (for example, verifying that an entity
 * exists before attempting an update or delete operation).
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Existable<UUID> {
 *
 *     @Override
 *     boolean existsById(UUID id);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface Existable<I extends Comparable<? super I> & Serializable> {

    /**
     * Verifies if an object with the specified ID exists.
     *
     * @param  id The ID of the object to check the existence.
     * @return    {@code true} if the object exists, {@code false} otherwise.
     */
    boolean existsById(I id);
}
