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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortRestoreByIdOwned;

/**
 * Reactive input port for restoring a soft-deleted entity of an owned entity type.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveInputPortRestoreById}. The restore is a write, so it runs in the caller's
 * {@link OwnershipScope#writable() writable} scope: a row the caller may only read, or one that belongs to somebody
 * else, is not found.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = port.restoreById(scope, id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortRestoreById
 * @since      0.9.0
 */
public interface ReactiveInputPortRestoreByIdOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveInputPortRestoreById<I> {

    /**
     * Gets the scope-taking reactive output port for restoring an object by its ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortRestoreByIdOwned<I> getReactiveOutputPortRestoreByIdOwned();

    @Override
    default ReactiveOutputPortRestoreById<I> getReactiveOutputPortRestoreById() {

        return getReactiveOutputPortRestoreByIdOwned();
    }

    @Override
    default Flow.Publisher<Void> restoreById(final OwnershipScope scope, final I id) {

        return getReactiveOutputPortRestoreByIdOwned().restoreById(scope.writable(), id);
    }
}
