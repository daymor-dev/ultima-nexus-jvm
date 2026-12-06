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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Controls the {@code Cache-Control} header the generated read
 * endpoints emit when the entity carries {@link Cached}.
 *
 * <p>
 * The framework derives a {@code max-age} from the resolved
 * {@link Cached#ttl()} (or the runtime
 * {@code ultima-nexus.cache.default-ttl} fallback) and combines it
 * with a scope directive selected from this enum. The resulting
 * header lands on the {@code findById}, no-arg {@code findAll()},
 * and no-arg {@code count()} read endpoints — the same operations
 * the L3 Spring-Cache annotations target — so upstream HTTP caches
 * (CDNs, reverse proxies, browsers) can serve replies without
 * touching the origin while the application's own L3 cache covers
 * the within-process hot path.
 * </p>
 *
 * <p>
 * Write responses ({@code save}, {@code update}, {@code patch},
 * {@code delete}, every bulk + filtered write) are unaffected —
 * the framework continues to emit {@code Cache-Control: no-store}
 * on those replies via the existing
 * {@code ConditionalRequestSupport} infra regardless of this
 * setting. RFC 9111 §5.2 forbids caching state-mutating responses.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Cached#httpCacheControl()
 * @since  0.9.0
 */
public enum HttpCachePolicy {

    /**
     * Auto-derive the scope from the entity's security posture:
     * {@code private} when the entity carries {@code @Secured}
     * (per-principal authorization implies the response may differ
     * by principal — must not be stored by shared caches), and
     * {@code public} otherwise. Default.
     */
    AUTO,

    /**
     * Emit {@code Cache-Control: public, max-age=<ttl>} —
     * intermediaries (CDNs, reverse proxies) may store the reply
     * and serve it to any client. Pick this when the read endpoint
     * returns data identical for every caller and the deployment
     * sits behind a shared cache layer.
     */
    PUBLIC,

    /**
     * Emit {@code Cache-Control: private, max-age=<ttl>} — the
     * browser may store the reply but shared intermediaries must
     * not. Pick this when the response varies by principal,
     * tenant, or other per-request context the URL does not
     * uniquely identify.
     */
    PRIVATE,

    /**
     * Emit {@code Cache-Control: no-store} on every read endpoint
     * — suppress upstream HTTP caching entirely. Pick this when
     * the L3 application cache is sufficient on its own and the
     * deployment cannot afford a single stale reply at any
     * intermediate hop (e.g. financial balances, regulatory
     * disclosures).
     */
    NO_STORE
}
