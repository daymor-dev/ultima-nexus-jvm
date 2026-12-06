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

/**
 * Wire-level token-bucket rate limiting for Spring MVC, driven by a
 * {@code @RateLimited} marker the framework's code generator stamps
 * on every controller whose entity carries {@code @RateLimit} (and
 * which hand-written controller methods may carry directly).
 *
 * <p>
 * A small {@link org.springframework.web.servlet.HandlerInterceptor}
 * reads the marker, resolves the per-client
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy}
 * (including tier overrides), and consumes one token from the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider}'s
 * Bucket4j bucket. A rejected request returns
 * {@code 429 Too Many Requests} with {@code Retry-After}, the IETF
 * {@code RateLimit-*} observability headers, and an RFC 9457
 * {@code application/problem+json} body; a permitted request carries
 * the same observability headers so clients can self-pace.
 * </p>
 *
 * <p>
 * The backend ({@code BucketProvider}) and the client-key strategy
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitKeyResolver})
 * are both SPIs: the framework ships an in-memory Caffeine backend
 * and a Redis backend in the stack-neutral rate-limit
 * auto-configuration module, and a default servlet key resolver
 * covering {@code USER} / {@code API_KEY} / {@code IP} /
 * {@code TENANT}.
 * </p>
 *
 * <p>
 * Routes answered by filters rather than handlers — Spring Security's
 * sign-in, a federated broker — are limited by path instead, through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit}
 * and a servlet filter placed ahead of the security chain. Both the
 * {@code IP} key and the route limits decide a caller's address with
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses},
 * which believes {@code X-Forwarded-For} only from a configured trusted
 * proxy.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import org.jspecify.annotations.NullMarked;
