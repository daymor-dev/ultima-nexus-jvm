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

package dev.daymor.ultimanexus.jvm.application.port.input.writable;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for listing the soft-deleted entities.
 *
 * <p>
 * {@code InputPortFindAllDeleted} provides a default
 * {@link #findAllDeleted()} implementation that delegates to an
 * {@link OutputPortFindAllDeleted}. Application services only need to
 * supply the output port; the delegation is handled automatically and the
 * backing list is returned unchanged. It is the read half of the restore
 * surface: a caller lists the deleted rows, then restores a chosen one by
 * its identifier through {@link InputPortRestoreById}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class DraftService implements InputPortFindAllDeleted<UUID, Draft> {
 *
 *     private final DraftRepository repository;
 *
 *     @Override
 *     public OutputPortFindAllDeleted<UUID, Draft> getOutputPortFindAllDeleted() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortRestoreById
 * @see        OutputPortFindAllDeleted
 * @since      0.9.0
 */
public interface InputPortFindAllDeleted<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Returns the output port used to list the soft-deleted entities.
     *
     * @return The output port.
     */
    OutputPortFindAllDeleted<I, M> getOutputPortFindAllDeleted();

    /**
     * Returns every soft-deleted model by delegating to the output port.
     *
     * @return The soft-deleted models, never {@code null}.
     */
    default List<M> findAllDeleted() {

        return getOutputPortFindAllDeleted().findAllDeleted();
    }
}
