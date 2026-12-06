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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Service provider interface that resolves the bucket key for an
 * incoming request under a given {@code keyBy} strategy.
 *
 * <p>
 * The key partitions buckets so each client gets its own token
 * bucket: requests sharing a key share a bucket. The framework ships
 * a {@link DefaultRateLimitKeyResolver} covering {@code USER},
 * {@code API_KEY}, {@code IP}, and {@code TENANT}; applications add
 * a custom strategy by registering their own
 * {@code @Bean RateLimitKeyResolver} — Spring's auto-configuration
 * backs off via {@code @ConditionalOnMissingBean}.
 * </p>
 *
 * <p>
 * Implementations MUST be thread-safe and side-effect free: the
 * resolver is consulted on every rate-limited request from the
 * container's worker threads.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DefaultRateLimitKeyResolver
 * @see    RateLimitInterceptor
 * @since  0.9.0
 */
public interface RateLimitKeyResolver {

    /**
     * Resolves the bucket key for the given request under the named
     * strategy.
     *
     * <p>
     * The returned key is combined with a scope discriminator (the
     * controller / method the limit applies to) by the interceptor,
     * so a resolver need only return the client-identifying portion
     * (e.g. the principal name, API key, or client IP). When the
     * strategy cannot identify a client (e.g. {@code USER} on an
     * anonymous request), implementations SHOULD return a stable
     * fallback such as the remote address so anonymous traffic is
     * still bounded rather than unlimited.
     * </p>
     *
     * @param  request the incoming request; never {@code null}.
     * @param  keyBy   the strategy name from the rate-limit policy
     *                 (e.g. {@code "USER"}); never {@code null}.
     * @return         the client-identifying key portion; never
     *                 {@code null} or blank.
     */
    String resolve(HttpServletRequest request, String keyBy);
}
