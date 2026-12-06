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

/**
 * Contract for creating (saving) a new entity.
 *
 * <p>
 * {@code Creatable} is a write-side contract in the Ultima Nexus
 * hexagonal architecture. Input ports and application services
 * implement this interface to expose a save capability. The input
 * type {@code IN} and output type {@code OUT} may differ, allowing
 * the contract to accept a creation request and return a persisted
 * representation.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends Creatable<Company, Company> {
 *
 *     @Override
 *     Company save(Company object);
 * }
 * }
 *
 * @param  <IN>  The input type.
 * @param  <OUT> The output type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface Creatable<IN, OUT> {

    /**
     * Save an object.
     *
     * @param  object The object to save.
     * @return        The saved entity.
     */
    OUT save(IN object);
}
