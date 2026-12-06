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

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Non-blocking store of the responses a reactive bulk route replays for a repeated {@code Idempotency-Key}.
 *
 * <p>
 * The reactive peer of the blocking {@code IdempotencyStore}, kept in a separate type so a reactive application
 * never needs the servlet stack on its classpath. The key a store receives is already scoped to the caller, the
 * method and the path ({@link IdempotencyWebFilter} builds it), so an implementation only has to remember
 * and expire entries. The bundled {@link InMemoryReactiveIdempotencyStore} is bounded and per instance; a
 * deployment running several instances behind a load balancer supplies its own bean of this type backed by a
 * shared store (Redis, a database), which replaces the default.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveIdempotencyStore store(ReactiveStringRedisTemplate redis) {
 *
 *     return new RedisReactiveIdempotencyStore(redis);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    InMemoryReactiveIdempotencyStore
 * @since  0.9.0
 */
public interface ReactiveIdempotencyStore {

    /**
     * Looks up the response remembered for a key.
     *
     * @param  key the caller-scoped key.
     * @return     the remembered response, or an empty publisher when there is none or it expired.
     */
    Mono<CachedReactiveResponse> lookup(String key);

    /**
     * Remembers the response for a key, replacing any earlier one.
     *
     * @param  key      the caller-scoped key.
     * @param  response the response to replay.
     * @return          a publisher completing once the response is remembered.
     */
    Mono<Void> store(String key, CachedReactiveResponse response);

    /**
     * Atomically claims the key for the request that is about to run: exactly one of several concurrent claims of a
     * key succeeds, whichever instance makes it, so a duplicate that arrives while the first request runs is not run
     * a second time. A claim lapses after the store's claim timeout, so a request that died cannot block its key.
     *
     * @param  key the caller-scoped key.
     * @return     {@link InFlightKeys.Outcome#ACQUIRED} when the caller holds the key and may run,
     *             {@link InFlightKeys.Outcome#DUPLICATE} when another request holds it, and
     *             {@link InFlightKeys.Outcome#SATURATED} when a bounded store cannot hold one more claim.
     */
    Mono<InFlightKeys.Outcome> claim(String key);

    /**
     * Gives a claimed key back; harmless when the key is not claimed. Called however the request ends.
     *
     * @param  key the key passed to {@link #claim(String)}.
     * @return     a publisher completing once the claim is released.
     */
    Mono<Void> release(String key);
}
