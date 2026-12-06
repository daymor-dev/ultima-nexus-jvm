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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortRestoreById;

/**
 * Reactive input port for restoring a soft-deleted entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking restore input port: it returns a
 * completion-only {@link Flow.Publisher} of {@link Void} and delegates to the
 * reactive restore output port, which signals
 * {@code NotFoundException}
 * when no soft-deleted entity carries the id.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = reactiveInputPortRestoreById.restoreById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortRestoreById<I extends Comparable<? super I> & Serializable> {

    /**
     * Gets the reactive output port for restoring an object by its ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortRestoreById<I> getReactiveOutputPortRestoreById();

    /**
     * Restores the soft-deleted entity identified by {@code id} reactively.
     *
     * @param  id The id of the soft-deleted entity to restore.
     * @return    A completion-only publisher that completes once the restore
     *            finishes, or signals {@code NotFoundException} when no
     *            soft-deleted entity carries the id.
     */
    default Flow.Publisher<Void> restoreById(final I id) {

        return getReactiveOutputPortRestoreById().restoreById(id);
    }

    /**
     * Restores the soft-deleted entity identified by {@code id} on behalf of a caller.
     *
     * <p>
     * An entity without row ownership ignores the scope; an owned entity's port overrides this to narrow the restore
     * to the caller's rows (see {@link ReactiveInputPortRestoreByIdOwned}).
     * </p>
     *
     * @param  scope The caller's scope.
     * @param  id    The id of the soft-deleted entity to restore.
     * @return       A completion-only publisher that completes once the restore finishes, or signals
     *               {@code NotFoundException} when no soft-deleted entity carries the id.
     */
    default Flow.Publisher<Void> restoreById(final OwnershipScope scope, final I id) {

        return restoreById(id);
    }
}
