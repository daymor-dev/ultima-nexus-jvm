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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllDeletedOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for streaming the soft-deleted entities of an owned entity type.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveInputPortFindAllDeleted}: the trash lists only the deleted rows the
 * caller may bring back, so it runs in the caller's {@link OwnershipScope#writable() writable} scope. A row that is
 * merely shared with the caller, or published to everybody, is not the caller's to restore and is not listed.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Note> trash = port.findAllDeleted(scope);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllDeleted
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllDeletedOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortFindAllDeleted<I, M> {

    /**
     * Gets the scope-taking reactive output port for streaming the soft-deleted entities.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindAllDeletedOwned<I, M> getReactiveOutputPortFindAllDeletedOwned();

    @Override
    default ReactiveOutputPortFindAllDeleted<I, M> getReactiveOutputPortFindAllDeleted() {

        return getReactiveOutputPortFindAllDeletedOwned();
    }

    @Override
    default Flow.Publisher<M> findAllDeleted(final OwnershipScope scope) {

        return getReactiveOutputPortFindAllDeletedOwned().findAllDeleted(scope.writable());
    }
}
