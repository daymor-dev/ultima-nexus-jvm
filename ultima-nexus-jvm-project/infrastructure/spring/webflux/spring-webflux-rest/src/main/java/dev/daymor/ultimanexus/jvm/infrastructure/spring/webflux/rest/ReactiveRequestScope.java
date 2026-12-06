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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The one place a reactive request can attach state that everything below it will need.
 *
 * <p>
 * Every reactive controller routes its handler's publisher through {@link #around}, which
 * by default returns it unchanged. A controller whose entity needs request state — today,
 * row ownership — overrides it and enriches the chain there.
 * </p>
 *
 * <p>
 * It has to be here, and nowhere lower. The layers below are reached through
 * vendor-neutral {@code java.util.concurrent.Flow.Publisher} ports, and a port may be
 * implemented without Reactor at all — such an implementation has no Reactor context to
 * read, so anything it needs from the request must arrive as an argument. The
 * thread-local security context is empty in all three, because every body runs on an
 * event-loop thread rather than a request thread.
 * </p>
 *
 * <p>
 * So the controller's chain is the last point at which the caller is knowable at all.
 * Anything resolved lower comes back anonymous — which for a row predicate means
 * {@code owner IS NULL}, a silent denial that reads exactly like an empty table rather
 * than raising an error.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public <T> Flux<T> around(Function<OwnershipScope, Flow.Publisher<T>> handler) {
 *
 *     return resolver.scopeFor(policy).flatMapMany(scope -> flowPublisherToFlux(handler.apply(scope)));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ReactiveRequestScope {

    /**
     * Supplies the handler with whatever request state the layers below need.
     *
     * <p>
     * Calls the handler with {@link OwnershipScope#closed()} by default, which a controller
     * for an entity declaring no ownership ignores — so it pays nothing and reads as though
     * this seam did not exist.
     * </p>
     *
     * <p>
     * The handler arrives as a {@link Function} of the scope rather than as an already-built
     * chain, and that is load-bearing: the resolved value has to reach the port as an
     * <em>argument</em>. Nothing ambient survives the boundary below — measured within one
     * request, a scope published on {@code parallel-4} was read as absent on
     * {@code reactor-tcp-epoll-3}, because the port's publisher is subscribed by the
     * database client's own pipeline rather than by the request's chain.
     * </p>
     *
     * @param  <T>     The emitted type.
     * @param  handler Produces the port's publisher, given the caller's scope.
     * @return         The chain to return to the framework.
     */
    default <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

        return ReactorFlow.toFlux(handler.apply(OwnershipScope.closed()));
    }

    /**
     * The HTTP cache policy this controller's read replies carry. The default emits no directive; the generated
     * controller of an entity that declares {@code @Cached(httpCacheControl = ...)} overrides it.
     *
     * @return the policy applied to the single-row, page and count replies.
     */
    default ReadCachePolicy readCachePolicy() {

        return ReadCachePolicy.none();
    }

    /**
     * Runs a port call through {@link #around}, deferring it until subscription.
     *
     * <p>
     * {@code Flux.defer} so the port is not called while the handler method body runs, which
     * keeps a controller method free of work done before anything subscribes.
     * </p>
     *
     * @param  <T>     The emitted type.
     * @param  handler Produces the port's publisher, given the caller's scope.
     * @return         The enriched chain.
     */
    default <T> Flux<T> scoped(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

        return Flux.defer(() -> around(handler));
    }
}
