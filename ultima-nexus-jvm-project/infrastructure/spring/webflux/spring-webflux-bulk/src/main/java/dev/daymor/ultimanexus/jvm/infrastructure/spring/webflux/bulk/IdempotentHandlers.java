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

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Decides whether the handler a request will reach opted into {@code Idempotency-Key} replay.
 *
 * <p>
 * The reactive peer of the servlet filter's handler-method check: the filter runs before the dispatcher has chosen
 * a handler, so it asks this lookup, which resolves the handler through the application's handler mappings.
 * </p>
 *
 * {@snippet :
 *
 * IdempotentHandlers none = exchange -> Mono.just(false);
 *
 * IdempotentHandlers annotated = new MappedIdempotentHandlers(() -> handlerMappings);
 * }
 *
 * @author Malcolm Rozé
 * @see    MappedIdempotentHandlers
 * @since  0.9.0
 */
@FunctionalInterface
public interface IdempotentHandlers {

    /**
     * Tells whether the request will be served by a handler marked for {@code Idempotency-Key} replay.
     *
     * @param  exchange the request under consideration.
     * @return          {@code true} when its handler is marked; {@code false} when it is not, or when no handler
     *                  could be resolved.
     */
    Mono<Boolean> replayable(ServerWebExchange exchange);
}
