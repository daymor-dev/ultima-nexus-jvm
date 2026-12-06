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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port reading one row of an owned entity, taking the caller's scope as an
 * argument.
 *
 * <p>
 * A row outside the scope completes empty, which the transport reports as the same
 * {@code 404} an absent identifier produces — answering {@code 403} would confirm the row
 * is real.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> one = port.findById(scope, id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortFindByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortFindById<I, M> {

    /**
     * Gets the scope-taking by-id output port.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindByIdOwned<I, M> getReactiveOutputPortFindByIdOwned();

    /**
     * Satisfies the unowned contract with the same port, which also fulfils it.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortFindById<I, M> getReactiveOutputPortFindById() {

        return getReactiveOutputPortFindByIdOwned();
    }

    /**
     * Reads the row when the caller may reach it.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to retrieve.
     * @return       A publisher emitting the found model, or completing empty.
     */
    @Override
    default Flow.Publisher<M> findById(final OwnershipScope scope, final I id) {

        return getReactiveOutputPortFindByIdOwned().findById(scope, id);
    }
}
