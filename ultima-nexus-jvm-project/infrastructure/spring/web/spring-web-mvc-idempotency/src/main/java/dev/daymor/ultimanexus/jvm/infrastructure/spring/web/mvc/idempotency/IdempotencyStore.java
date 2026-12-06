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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Service provider interface for storing and replaying cached
 * responses keyed by the client-supplied {@code Idempotency-Key}
 * request header.
 *
 * <p>
 * Implementations cache successful (status {@code <400}) responses
 * for a configurable time-to-live and return them on subsequent
 * retries with the same key. The framework ships a Caffeine-backed
 * default in
 * {@code configuration-spring-mvc-idempotency} that is sufficient
 * for single-instance deployments; clustered deployments supply a
 * Redis- or database-backed implementation by registering their own
 * {@code @Bean IdempotencyStore} — Spring's auto-configuration
 * backs off via {@code @ConditionalOnMissingBean}.
 * </p>
 *
 * <p>
 * The contract is intentionally narrow:
 * </p>
 * <ul>
 * <li>{@link #lookup(String)} returns the cached entry for a key,
 * or {@link Optional#empty()} when the key has not been seen (or
 * its entry has expired). Implementations MUST NOT distinguish
 * between an expired entry and an absent entry — both are
 * equivalent at the protocol level.</li>
 * <li>{@link #store(String, CachedIdempotentResponse)} records a
 * fresh response under the given key. Implementations MAY overwrite
 * an existing entry; the contract is only that a subsequent
 * {@link #lookup(String)} within the TTL returns <em>some</em>
 * consistent entry for that key.</li>
 * <li>{@link #claim(String)} and {@link #release(String)} guard a request that is still running. A duplicate that
 * arrives before the first request has stored its response has nothing to replay, so the filter claims the key before
 * it runs the request; a second claim of the same key is refused until the first is released or expires. The claim
 * belongs to the store, not to the filter, so it follows whichever store is configured: two instances of an
 * application sharing a Redis or database store share their claims, and the guard holds across them.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    CachedIdempotentResponse
 * @see    IdempotencyKeyFilter
 * @since  0.9.0
 */
public interface IdempotencyStore {

    /**
     * Returns the cached entry for the given key, or
     * {@link Optional#empty()} when the key has not been seen
     * within the configured TTL.
     *
     * @param  idempotencyKey the client-supplied
     *                        {@code Idempotency-Key} header value;
     *                        never {@code null} or blank.
     * @return                the cached entry, or
     *                        {@link Optional#empty()}.
     */
    Optional<CachedIdempotentResponse> lookup(String idempotencyKey);

    /**
     * Records a fresh response under the given key so a subsequent
     * retry replays it. Called by the framework's filter after a
     * successful execution (status {@code <400}).
     *
     * @param idempotencyKey the client-supplied
     *                       {@code Idempotency-Key} header value;
     *                       never {@code null} or blank.
     * @param response       the response to cache; never
     *                       {@code null}.
     */
    void store(String idempotencyKey, CachedIdempotentResponse response);

    /**
     * Atomically claims the key for the request that is about to run.
     *
     * <p>
     * Exactly one of several concurrent claims of a key succeeds, whichever instance makes it. A claim lapses on its
     * own after the store's claim timeout, so a request that died without releasing cannot block its key for ever.
     * </p>
     *
     * @param  idempotencyKey the store key of the request (it already names the caller, the method, the path and the
     *                        client key); never {@code null} or blank.
     * @return                {@link InFlightKeys.Outcome#ACQUIRED} when the caller holds the key and may run,
     *                        {@link InFlightKeys.Outcome#DUPLICATE} when another request holds it, and
     *                        {@link InFlightKeys.Outcome#SATURATED} when a bounded store cannot hold one more claim.
     */
    InFlightKeys.Outcome claim(String idempotencyKey);

    /**
     * Gives a claimed key back; harmless when the key is not claimed. Called when the request ends, whatever the
     * outcome.
     *
     * @param idempotencyKey the key passed to {@link #claim(String)}; never {@code null} or blank.
     */
    void release(String idempotencyKey);
}
