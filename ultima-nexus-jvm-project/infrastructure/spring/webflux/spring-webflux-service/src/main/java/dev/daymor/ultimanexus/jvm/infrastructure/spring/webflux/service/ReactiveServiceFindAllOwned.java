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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for streaming an owned entity's rows, narrowed
 * to the caller.
 *
 * <p>
 * The owned peer of {@link ReactiveServiceFindAllFiltered}, and it differs in the one
 * respect that carries the whole capability: the caller's scope is resolved per
 * subscription and then handed to the output port <strong>as an argument</strong>.
 * </p>
 *
 * <p>
 * Both halves are necessary. Resolving per subscription is what lets the scope see the
 * caller at all — on a reactive stack every body in the chain runs on an event-loop
 * thread whose thread-local security context is empty, so nothing can be read
 * synchronously. Passing it as data is what lets it survive the {@code Flow.Publisher}
 * port boundary, past which the publisher is subscribed by the database client's own
 * pipeline with no context of any kind.
 * </p>
 *
 * <p>
 * The composition lives here rather than in the port because it needs a reactive
 * library: flat-mapping one publisher into another by hand means reimplementing demand
 * tracking, and the application layer may not depend on Reactor.
 * </p>
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveServiceFindAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortFindAllOwned<I, M> {

    /**
     * Streams the rows matching the filter that the caller may reach.
     *
     * <p>
     * Inherited unchanged from the port: the scope arrives as an argument, so this service
     * adds nothing to it. There is deliberately no unscoped
     * overload — one would compile at every call site and narrow to nothing at runtime.
     * </p>
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher streaming the matching models in scope.
     */
    @Override
    default
        Flow.Publisher<M> findAll(final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        return getReactiveOutputPortFindAllOwned().findAll(scope, filter, query);
    }

    /**
     * Lists as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return asActor(scope -> findAll(scope, filter, query),
            () -> ReactiveInputPortFindAllOwned.super.findAll(filter, query));
    }
}
