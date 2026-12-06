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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port streaming an owned entity's rows, taking the caller's scope as an
 * argument.
 *
 * <p>
 * The scope is a parameter rather than ambient state, and on this stack that is the only
 * shape that works at all. Measured within a single request: the transport resolves the
 * scope on {@code parallel-4}, while the publisher this returns is subscribed by the
 * database client's own pipeline on {@code reactor-tcp-epoll-3}. A thread local set by the
 * caller is therefore not visible to the reader, and the Reactor context does not survive
 * the {@code java.util.concurrent.Flow.Publisher} boundary in either direction.
 * </p>
 *
 * <p>
 * Six ambient carriers were built and each falsified against the emitted SQL. Passing the
 * value as data removes the failure mode instead of making it less likely — which matters
 * because the failure degrades to <em>denial</em>: an inert scope narrows every query to
 * nothing, answering with an empty list that reads exactly like correct isolation.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> mine = port.findAll(scope, filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllFiltered
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortFindAllFiltered<I, M> {

    /**
     * Gets the scope-taking find-all output port.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindAllOwned<I, M> getReactiveOutputPortFindAllOwned();

    /**
     * Satisfies the unowned contract with the same port, which also fulfils it.
     *
     * <p>
     * The inherited unscoped {@code findAll} therefore still compiles, and narrows to the
     * closed scope — so a call site that has not been taught to pass a scope denies every
     * row rather than returning all of them.
     * </p>
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortFindAllFiltered<I, M> getReactiveOutputPortFindAllFiltered() {

        return getReactiveOutputPortFindAllOwned();
    }

    /**
     * Streams the rows the caller may reach.
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher streaming the matching models.
     */
    @Override
    default
        Flow.Publisher<M> findAll(final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        return getReactiveOutputPortFindAllOwned().findAll(scope, filter, query);
    }
}
