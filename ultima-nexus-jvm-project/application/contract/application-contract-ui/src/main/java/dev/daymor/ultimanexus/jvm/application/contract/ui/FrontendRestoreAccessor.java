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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

/**
 * The soft-delete trash operations a generated Vaadin view needs to render a
 * "recently deleted" grid with a per-row restore control, independent of how the
 * data is reached.
 *
 * <p>
 * This is the read-and-restore peer of {@link FrontendDataAccessor}: a generated
 * {@code {Entity}ListView} supplies an accessor whose implementation either calls
 * the in-process application ports (the service binding) or the generated typed
 * client over HTTP (the client binding). The base view calls only these two
 * operations, so the trash grid renders the same regardless of the binding. The
 * accessor is generated only for a restorable entity — one whose soft-delete
 * maps an explicit {@code deleted} column, so the deleted rows can be listed and
 * cleared.
 * </p>
 *
 * {@snippet :
 *
 * FrontendRestoreAccessor<DraftResponse, UUID> accessor = new FrontendRestoreAccessor<>() {
 *
 *     @Override
 *     public List<DraftResponse> findAllDeleted() {
 *
 *         return draftService.findAllDeleted();
 *     }
 *
 *     @Override
 *     public void restore(UUID id) {
 *
 *         draftService.restoreById(id);
 *     }
 * };
 * }
 *
 * @param  <M> the entity model type the trash grid renders (the response DTO)
 * @param  <I> the identifier type
 * @author     Malcolm Rozé
 * @see        FrontendDataAccessor
 * @since      0.9.0
 */
public interface FrontendRestoreAccessor<M, I> {

    /**
     * Returns the soft-deleted entities to populate the trash grid.
     *
     * @return the soft-deleted entities, never {@code null}
     */
    List<M> findAllDeleted();

    /**
     * Restores the soft-deleted entity with the given identifier.
     *
     * @param id the identifier to restore
     */
    void restore(I id);
}
