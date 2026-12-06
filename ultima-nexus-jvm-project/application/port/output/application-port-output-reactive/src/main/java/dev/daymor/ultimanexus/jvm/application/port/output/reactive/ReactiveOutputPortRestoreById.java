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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

/**
 * Reactive output port for restoring a soft-deleted entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking restore output port, with one deliberate
 * difference: the blocking port performs no action when no soft-deleted row
 * carries the id and leaves the existence check to its service, whereas this
 * port reports it. A reactive adapter restores in one statement that matches
 * only a row that is currently soft-deleted, so the affected-row count is the
 * existence check and no second statement can race with the first; a restore
 * that matches no row therefore signals
 * {@code NotFoundException}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = reactiveOutputPortRestoreById.restoreById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortRestoreById<I extends Comparable<? super I> & Serializable> {

    /**
     * Restores the soft-deleted entity identified by {@code id}.
     *
     * @param  id The ID of the soft-deleted entity to restore.
     * @return    A completion-only publisher that completes once the entity is
     *            visible again, or signals {@code NotFoundException} when no
     *            soft-deleted entity carries the id.
     */
    Flow.Publisher<Void> restoreById(I id);
}
