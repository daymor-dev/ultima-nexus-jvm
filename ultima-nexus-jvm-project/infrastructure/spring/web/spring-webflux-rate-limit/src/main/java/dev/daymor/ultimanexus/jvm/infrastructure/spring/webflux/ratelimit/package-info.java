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
 * Token-bucket rate limiting for the reactive web stack.
 *
 * <p>
 * The peer of the Spring MVC rate-limit package. WebFlux runs no interceptor
 * chain, so the {@code @RateLimited} marker the code generator stamps on a
 * controller was previously accepted and enforced by nothing on a reactive
 * application. This package enforces it through a {@code WebFilter} instead,
 * answering a refused caller exactly as the servlet stack does.
 * </p>
 *
 * <p>
 * Only the request-facing seam is duplicated: the policy, the window, the
 * bucket backend and the problem body come from the stack-neutral rate-limit
 * module both stacks share, so the two cannot drift apart in what they
 * enforce, and a reactive application never pulls the servlet stack onto its
 * classpath.
 * </p>
 *
 * <p>
 * Routes served inside Spring Security's chain — sign-in, a federated broker —
 * never reach a handler, so they are limited by path instead, by a filter
 * ordered ahead of the security chain. Both filters decide a caller's address
 * with the shared trusted-proxy rule.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import org.jspecify.annotations.NullMarked;
