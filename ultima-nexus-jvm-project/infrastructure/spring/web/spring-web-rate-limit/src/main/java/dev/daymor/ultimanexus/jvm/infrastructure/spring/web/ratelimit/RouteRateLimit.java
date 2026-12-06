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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import java.util.List;
import java.util.Objects;

/**
 * A rate limit applied by request path rather than by handler, counted per
 * client address.
 *
 * <p>
 * {@code @RateLimited} is enforced once a request has been mapped to a
 * handler, which is too late for a route served by a filter — Spring
 * Security's sign-in routes, a broker endpoint, a static resource. A route
 * limit is checked before any of that runs, so it bounds those routes too.
 * The paths use Spring's {@code PathPattern} syntax, relative to the
 * application's context path; the client address follows the shared
 * trusted-proxy rule of {@link ClientAddresses}.
 * </p>
 *
 * <p>
 * The policy's exceed action applies as it does on an endpoint: a
 * {@code THROTTLE} route holds a request until a token refills, within the
 * {@link RateLimitThrottle} cap, instead of refusing it at once.
 * </p>
 *
 * <p>
 * Each route counts in its own buckets, keyed by the route name and the
 * client address, apart from every {@code @RateLimited} endpoint: exhausting a
 * route never refuses an unrelated endpoint, and the reverse.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * RouteRateLimit signInRateLimit() {
 *
 *     final RateLimitPolicy twentyPerMinute
 *         = new RateLimitPolicy(20, 20, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT);
 *
 *     return new RouteRateLimit("sign-in", List.of("/api/auth/**"), twentyPerMinute);
 * }
 * }
 *
 * @param  name   The route's name; its buckets are keyed by it, and a route
 *                configured in properties under the same name replaces this
 *                one.
 * @param  paths  The path patterns the limit applies to; at least one.
 * @param  policy The limit.
 * @author        Malcolm Rozé
 * @see           RouteRateLimits
 * @since         0.9.0
 */
public record RouteRateLimit(String name, List<String> paths, RateLimitPolicy policy) {

    /**
     * Validates the route and copies its paths.
     *
     * @param name   The route's name; never blank.
     * @param paths  The path patterns; never empty.
     * @param policy The limit.
     */
    public RouteRateLimit {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(paths, "paths");
        Objects.requireNonNull(policy, "policy");

        if (name.isBlank()) {

            throw new IllegalArgumentException("A route rate limit needs a name");
        }

        if (paths.isEmpty()) {

            throw new IllegalArgumentException("Route rate limit '" + name + "' names no path");
        }
        paths = List.copyOf(paths);
    }
}
