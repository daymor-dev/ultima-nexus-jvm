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
 * Contract for fully updating an entity by its identifier.
 *
 * <p>
 * {@code Updatable} is a write-side contract in the Ultima Nexus
 * hexagonal architecture. It corresponds to a PUT semantic where
 * the entire entity is replaced with the provided input. Input
 * ports and application services implement this interface to
 * expose a full-update capability.
 * </p>
 *
 * {@snippet :
 * public interface MyService extends Updatable<UUID, Item, Item> {
 *
 *     @Override
 *     Item updateById(UUID id, Item object);
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The input type.
 * @param  <OUT> The output type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface Updatable<I extends Comparable<? super I> & Serializable, IN, OUT> {

    /**
     * Update an object with the specified ID.
     *
     * @param  id     The id of the object to update.
     * @param  object The object to update.
     * @return        The updated entity.
     */
    OUT updateById(I id, IN object);
}
