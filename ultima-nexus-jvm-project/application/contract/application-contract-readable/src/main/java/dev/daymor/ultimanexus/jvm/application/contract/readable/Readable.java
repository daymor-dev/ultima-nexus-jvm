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
 * Contract for retrieving an entity by its identifier.
 *
 * <p>
 * {@code Readable} is a read-side contract in the Ultima Nexus
 * hexagonal architecture. Input ports and application services
 * implement this interface to expose a find-by-ID capability.
 * The output type {@code OUT} may differ from the domain model
 * (for example, a DTO or a projection), allowing the contract
 * to support various response representations.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Readable<UUID, Company> {
 *
 *     @Override
 *     Company findById(UUID id);
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <OUT> The output type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface Readable<I extends Comparable<? super I> & Serializable, OUT> {

    /**
     * Retrieves an object with the specified ID.
     *
     * @param  id The ID of the object to retrieve.
     * @return    The entity matching the given identifier.
     */
    OUT findById(I id);
}
