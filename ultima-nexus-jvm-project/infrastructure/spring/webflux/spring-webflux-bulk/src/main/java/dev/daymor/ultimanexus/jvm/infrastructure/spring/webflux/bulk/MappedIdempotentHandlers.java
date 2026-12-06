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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.Idempotent;

/**
 * Resolves the handler of a request through the application's handler mappings and reports whether its method
 * carries {@link Idempotent}.
 *
 * <p>
 * The mappings are read when the first request arrives, not when the filter is built, so the lookup never takes
 * part in the start-up order of the web infrastructure. A mapping that cannot resolve a request (for example a
 * method that is not allowed) is skipped: the dispatcher answers that request properly when it reaches it, and
 * nothing is replayed for it.
 * </p>
 *
 * {@snippet :
 *
 * IdempotentHandlers handlers = new MappedIdempotentHandlers(() -> handlerMappings);
 *
 * Mono<Boolean> marked = handlers.replayable(exchange);
 * }
 *
 * @author Malcolm Rozé
 * @see    IdempotentHandlers
 * @since  0.9.0
 */
public final class MappedIdempotentHandlers implements IdempotentHandlers {

    /** Supplies the handler mappings, in precedence order. */
    private final Supplier<? extends List<? extends HandlerMapping>> mappings;

    /**
     * Creates a lookup over the given handler mappings.
     *
     * @param handlerMappings supplies the handler mappings in precedence order; read on each request.
     */
    public MappedIdempotentHandlers(final Supplier<? extends List<? extends HandlerMapping>> handlerMappings) {

        this.mappings = Objects.requireNonNull(handlerMappings, "handlerMappings");
    }

    @Override
    public Mono<Boolean> replayable(final ServerWebExchange exchange) {

        return Flux.defer(() -> Flux.fromIterable(mappings.get()))
            .concatMap(mapping -> mapping.getHandler(exchange).onErrorResume(failure -> Mono.empty()))
            .next()
            .map(MappedIdempotentHandlers::marked)
            .defaultIfEmpty(Boolean.FALSE);
    }

    private static boolean marked(final Object handler) {

        return handler instanceof final HandlerMethod method && method.hasMethodAnnotation(Idempotent.class);
    }
}
