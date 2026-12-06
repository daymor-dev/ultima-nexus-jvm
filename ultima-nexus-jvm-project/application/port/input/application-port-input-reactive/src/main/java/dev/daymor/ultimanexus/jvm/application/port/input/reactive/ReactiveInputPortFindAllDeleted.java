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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for streaming the soft-deleted entities, the trash.
 *
 * <p>
 * The reactive peer of the blocking find-all-deleted input port: it delegates
 * to the reactive find-all-deleted output port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> trash = reactiveInputPortFindAllDeleted.findAllDeleted();
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllDeleted<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Gets the reactive output port for streaming the soft-deleted entities.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindAllDeleted<I, M> getReactiveOutputPortFindAllDeleted();

    /**
     * Streams every soft-deleted model by delegating to the output port.
     *
     * @return A publisher emitting the soft-deleted models.
     */
    default Flow.Publisher<M> findAllDeleted() {

        return getReactiveOutputPortFindAllDeleted().findAllDeleted();
    }

    /**
     * Streams the soft-deleted entities a caller may see.
     *
     * <p>
     * An entity without row ownership ignores the scope; an owned entity's port overrides this to list only the
     * caller's rows (see {@link ReactiveInputPortFindAllDeletedOwned}).
     * </p>
     *
     * @param  scope The caller's scope.
     * @return       A publisher emitting the soft-deleted models in identifier order.
     */
    default Flow.Publisher<M> findAllDeleted(final OwnershipScope scope) {

        return findAllDeleted();
    }
}
