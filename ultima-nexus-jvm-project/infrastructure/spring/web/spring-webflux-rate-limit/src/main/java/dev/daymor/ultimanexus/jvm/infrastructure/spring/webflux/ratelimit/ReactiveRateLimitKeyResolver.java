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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Resolves the client key a reactive request is counted against.
 *
 * <p>
 * The reactive peer of the servlet {@code RateLimitKeyResolver}. It cannot share
 * that interface: the servlet one takes an {@code HttpServletRequest}, a type
 * WebFlux never produces. Everything else about rate limiting — the policy, the
 * window, the bucket backend — is shared, so this is the single seam where the
 * two stacks genuinely differ.
 * </p>
 *
 * <p>
 * The key is answered as a {@link Mono} rather than a value because the most
 * useful key on a reactive stack is the authenticated principal, and on WebFlux
 * the principal lives in the Reactor context rather than in a thread local. A
 * blocking signature would have forced every implementation that wants the user
 * to either block an event-loop thread or give up and key on the address.
 * </p>
 *
 * {@snippet :
 * public final class TenantKeyResolver implements ReactiveRateLimitKeyResolver {
 *
 *     @Override
 *     public Mono<String> resolve(final ServerWebExchange exchange, final String keyBy) {
 *
 *         return Mono.just(exchange.getRequest().getHeaders().getFirst("X-Tenant-Id"));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DefaultReactiveRateLimitKeyResolver
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveRateLimitKeyResolver {

    /**
     * Resolves the key this request is counted against.
     *
     * @param  exchange The current exchange.
     * @param  keyBy    The strategy named by the policy (USER, API_KEY, IP, TENANT).
     * @return          The key, never empty.
     */
    Mono<String> resolve(ServerWebExchange exchange, String keyBy);
}
