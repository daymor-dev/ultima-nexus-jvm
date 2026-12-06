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
import java.util.List;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for listing the soft-deleted entities in the data store.
 *
 * <p>
 * {@code OutputPortFindAllDeleted} is the outbound contract the
 * application layer uses to read the rows a soft-delete has hidden from
 * every ordinary query — the "trash" or "recycle bin" of a restorable
 * entity, the read counterpart of {@link OutputPortRestoreById}. It reads
 * past the soft-delete filter so a caller can present the deleted rows and
 * choose which to restore; ordinary reads never surface them.
 * Infrastructure adapters (typically Spring Data repositories) implement
 * this interface.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface Repo extends JpaRepository<E, UUID>, OutputPortFindAllDeleted<UUID, E> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortRestoreById
 * @since      0.9.0
 */
public interface OutputPortFindAllDeleted<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns every soft-deleted model, reading past the soft-delete
     * filter. When no row is soft-deleted, the returned list is empty.
     *
     * @return The soft-deleted models, never {@code null}.
     */
    List<M> findAllDeleted();
}
