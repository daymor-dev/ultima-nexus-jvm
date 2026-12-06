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
 * Contract for restoring a soft-deleted entity by its identifier.
 *
 * <p>
 * {@code Restorable} is a write-side contract in the Ultima Nexus
 * hexagonal architecture, the inverse of {@link Deletable} for entities
 * that soft-delete. Input ports and application services implement this
 * interface to expose a restore-by-ID capability that clears the
 * soft-delete marker so the row is visible again.
 * </p>
 *
 * {@snippet :
 * public interface DraftService extends Restorable<UUID> {
 *
 *     @Override
 *     void restoreById(UUID id);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        Deletable
 * @since      0.9.0
 */
public interface Restorable<I extends Comparable<? super I> & Serializable> {

    /**
     * Restore a soft-deleted object with the specified ID.
     *
     * @param id The ID of the object to restore.
     */
    void restoreById(I id);
}
