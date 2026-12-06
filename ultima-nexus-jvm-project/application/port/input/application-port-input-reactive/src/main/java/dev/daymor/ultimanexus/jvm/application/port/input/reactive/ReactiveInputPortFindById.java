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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for retrieving an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking find-by-id input port: it returns a
 * {@link Flow.Publisher} emitting the single found model (or completing
 * empty when none exists) and delegates to the reactive find-by-id output
 * port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> item = reactiveInputPortFindById.findById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Gets the reactive output port for finding an object by its ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindById<I, M> getReactiveOutputPortFindById();

    /**
     * Retrieves the entity with the given id reactively.
     *
     * @param  id The id of the entity to retrieve.
     * @return    A publisher emitting the single found model, or empty when
     *            none exists.
     */
    default Flow.Publisher<M> findById(final I id) {

        return getReactiveOutputPortFindById().findById(id);
    }

    /**
     * Retrieves the entity with the given id, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope The caller's resolved scope, unused here.
     * @param  id    The id of the entity to retrieve.
     * @return       A publisher emitting the single found model, or empty.
     */
    default Flow.Publisher<M> findById(final OwnershipScope scope, final I id) {

        return findById(id);
    }
}
