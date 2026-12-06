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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive output port for restoring a soft-deleted entity of an owned entity type, narrowed to the caller's rows.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveOutputPortRestoreById}. An owned reactive entity cannot read the caller
 * from anything ambient, so the restore takes the {@link OwnershipScope} as an argument and the one statement that
 * shows the row again matches only a soft-deleted row the scope may write: an id belonging to somebody else answers
 * exactly as an id that does not exist. The scope-less method restores nothing, because it acts in the closed scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = port.restoreById(scope.writable(), id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortRestoreById
 * @since      0.9.0
 */
public interface ReactiveOutputPortRestoreByIdOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveOutputPortRestoreById<I> {

    /**
     * Restores the soft-deleted entity identified by {@code id}, if the scope may write it.
     *
     * @param  scope The caller's scope.
     * @param  id    The id of the soft-deleted entity to restore.
     * @return       A completion-only publisher, or a {@code NotFoundException} when no soft-deleted row of the scope
     *               carries the id.
     */
    Flow.Publisher<Void> restoreById(OwnershipScope scope, I id);

    /**
     * Restores nothing: with no caller there is no row the closed scope may write.
     *
     * @param  id The id of the soft-deleted entity.
     * @return    A publisher signalling {@code NotFoundException}.
     */
    @Override
    default Flow.Publisher<Void> restoreById(final I id) {

        return restoreById(OwnershipScope.closed(), id);
    }
}
