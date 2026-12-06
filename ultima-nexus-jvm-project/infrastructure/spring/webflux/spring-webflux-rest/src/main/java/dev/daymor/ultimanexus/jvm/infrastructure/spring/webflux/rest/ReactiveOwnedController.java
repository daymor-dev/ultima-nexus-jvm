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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.util.concurrent.Flow;
import java.util.function.Function;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

/**
 * Resolves the caller's row scope and publishes it for everything the request goes on to
 * touch.
 *
 * <p>
 * A generated controller for an entity declaring {@code @OwnedBy} mixes this in, and it
 * fills the {@link ReactiveRequestScope} seam every reactive controller already routes
 * through. Resolution happens here, and the scope then travels down as an argument,
 * because below this chain every call crosses a
 * {@code java.util.concurrent.Flow.Publisher} port: an implementation written against
 * {@code Flow} alone never sees a Reactor context, so a scope that had to be read from one
 * would be anonymous exactly there.
 * </p>
 *
 * <p>
 * The resolved scope is handed to the handler as an <strong>argument</strong>, and travels
 * as an argument the rest of the way down: owned input port, owned output port, query. No
 * ambient carrier is involved, because none of them work here. Six were built and each was
 * falsified by reading the emitted SQL — a {@code WebFilter} with a
 * {@code ThreadLocalAccessor}, a service-layer binding, a controller-layer binding,
 * {@code deferContextual} inside the adapter, a registered accessor plus
 * {@code contextWrite}, and a {@code Flux.using} window around the subscription.
 * </p>
 *
 * <p>
 * The measurement that rules all of them out: within a single request the scope was
 * published on {@code parallel-4} and read as absent on {@code reactor-tcp-epoll-3}. The
 * port's publisher is subscribed by the database client's own pipeline, not by the
 * request's chain, so no thread local set by this layer is visible to the reader and the
 * Reactor context does not cross the {@code java.util.concurrent.Flow.Publisher} boundary
 * in either direction.
 * </p>
 *
 * <p>
 * Passing it as data removes the failure mode rather than making it less likely, which
 * matters here more than the extra parameter costs: the failure degrades to
 * <em>denial</em>, so an inert scope answers with an empty list and a {@code 404} and reads
 * exactly like correct isolation.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public ReactiveScopeResolver getOwnershipScopeResolver() {
 *
 *     return ownershipScopeResolver;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveRequestScope
 * @since  0.9.0
 */
public interface ReactiveOwnedController extends ReactiveRequestScope {

    /**
     * Gets the resolver reading the caller's scope from the request's own chain.
     *
     * @return The scope resolver.
     */
    ReactiveScopeResolver getOwnershipScopeResolver();

    /**
     * Gets the ownership this entity declared.
     *
     * @return The declared policy.
     */
    OwnershipPolicy getOwnershipPolicy();

    /**
     * Resolves the scope, then calls the handler with it.
     *
     * <p>
     * The resolver returns a {@code Mono} rather than a neutral publisher on purpose: the
     * act of returning the answer through a {@code Flow.Publisher} would erase the context
     * the answer has to be read from, so a vendor-neutral resolver cannot resolve anything.
     * </p>
     *
     * @param  <T>     The emitted type.
     * @param  handler Produces the port's publisher, given the caller's scope.
     * @return         The handler's chain, narrowed to the caller.
     */
    @Override
    default <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

        return getOwnershipScopeResolver().scopeFor(getOwnershipPolicy())
            .flatMapMany(scope -> ReactorFlow.toFlux(handler.apply(scope)));
    }
}
