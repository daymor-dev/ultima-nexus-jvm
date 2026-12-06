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
 * Stack-neutral token-bucket rate limiting, shared by the Spring MVC and
 * Spring WebFlux enforcement modules.
 *
 * <p>
 * The framework's code generator stamps the runtime-retained
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited}
 * marker on every controller whose entity carries {@code @RateLimit}.
 * Each web stack reads it with its own request-facing seam — a
 * {@code HandlerInterceptor} on Spring MVC, a {@code WebFilter} on
 * WebFlux — and both resolve the same
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy},
 * consume tokens from the same
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider},
 * wait under the same
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle},
 * and answer a refusal with the same
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict}
 * headers and RFC 9457 problem body.
 * </p>
 *
 * <p>
 * Routes answered by filters rather than handlers are limited by path
 * through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit},
 * and every client address is decided by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses},
 * which believes {@code X-Forwarded-For} only from a configured trusted
 * proxy.
 * </p>
 *
 * <p>
 * Nothing here references a servlet or reactive type, so an application
 * depending on this package alone keeps the web-application type Spring
 * Boot deduces from the stack it actually runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import org.jspecify.annotations.NullMarked;
