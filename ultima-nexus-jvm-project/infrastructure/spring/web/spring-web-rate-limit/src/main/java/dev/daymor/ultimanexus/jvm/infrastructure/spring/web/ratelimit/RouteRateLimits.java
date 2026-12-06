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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * The route rate limits in force, in the order they are checked.
 *
 * <p>
 * The first route whose pattern matches a path is the one applied, so a
 * narrower route declared ahead of a broader one takes precedence. Every
 * pattern is parsed once, here, so a malformed pattern fails at startup rather
 * than on the first request that reaches it, and two routes under one name are
 * refused because their buckets would silently merge.
 * </p>
 *
 * {@snippet :
 *
 * final RouteRateLimits limits = new RouteRateLimits(List.of(signInLimit, brokerLimit));
 *
 * limits.limitFor("/api/auth/sign-in")
 *     .map(route -> RouteRateLimits.bucketKey(route, "198.51.100.7"))
 *     .ifPresent(key -> log.debug("counting {}", key));
 * }
 *
 * @author Malcolm Rozé
 * @see    RouteRateLimit
 * @since  0.9.0
 */
public final class RouteRateLimits {

    /** Prefix of every route bucket key, apart from the handler-scoped keys of {@code @RateLimited}. */
    private static final String BUCKET_KEY_PREFIX = "route:";

    /** The routes with their parsed patterns, in declaration order. */
    private final List<CompiledRoute> ordered;

    /**
     * Parses the routes' patterns.
     *
     * @param  routes                   The routes, in the order they are checked.
     * @throws IllegalArgumentException When two routes share a name or a pattern
     *                                  does not parse.
     */
    public RouteRateLimits(final Collection<RouteRateLimit> routes) {

        this.ordered = compile(Objects.requireNonNull(routes, "routes"));
    }

    /**
     * The key of the bucket a client counts against on a route.
     *
     * @param  route         The route.
     * @param  clientAddress The client's address.
     * @return               The bucket key.
     */
    public static String bucketKey(final RouteRateLimit route, final String clientAddress) {

        return BUCKET_KEY_PREFIX + route.name() + ':' + clientAddress;
    }

    /**
     * The routes, in the order they are checked.
     *
     * @return The routes.
     */
    public List<RouteRateLimit> routes() {

        return ordered.stream().map(CompiledRoute::route).toList();
    }

    /**
     * Whether no route is limited, which lets a filter skip the path match.
     *
     * @return Whether there is no route.
     */
    public boolean isEmpty() {

        return ordered.isEmpty();
    }

    /**
     * The first route whose pattern matches a path.
     *
     * @param  path The path within the application, without the context path.
     * @return      The route, or empty when none applies.
     */
    public Optional<RouteRateLimit> limitFor(final String path) {

        if (ordered.isEmpty()) {

            return Optional.empty();
        }
        final PathContainer container = PathContainer.parsePath(path);

        for (final CompiledRoute route: ordered) {

            if (route.matches(container)) {

                return Optional.of(route.route());
            }
        }
        return Optional.empty();
    }

    /**
     * Parses every route's patterns, refusing duplicate names.
     *
     * @param  routes The routes.
     * @return        The compiled routes, in order.
     */
    private static List<CompiledRoute> compile(final Collection<RouteRateLimit> routes) {

        final Set<String> names = new HashSet<>();
        final List<CompiledRoute> compiled = new ArrayList<>(routes.size());

        for (final RouteRateLimit route: routes) {

            if (!names.add(route.name())) {

                throw new IllegalArgumentException("Two route rate limits are named '" + route.name() + '\'');
            }
            compiled.add(CompiledRoute.of(route));
        }
        return Collections.unmodifiableList(compiled);
    }

    /**
     * A route with its patterns parsed.
     *
     * @param route    The route.
     * @param patterns Its parsed patterns.
     */
    private record CompiledRoute(RouteRateLimit route, List<PathPattern> patterns) {

        /**
         * Parses a route's patterns.
         *
         * @param  route The route.
         * @return       The route with its patterns parsed, in declaration
         *               order.
         */
        static CompiledRoute of(final RouteRateLimit route) {

            return new CompiledRoute(route,
                route.paths().stream().map(PathPatternParser.defaultInstance::parse).toList());
        }

        /**
         * Whether any of the route's patterns matches.
         *
         * @param  path The parsed path.
         * @return      Whether it matches.
         */
        boolean matches(final PathContainer path) {

            for (final PathPattern pattern: patterns) {

                if (pattern.matches(path)) {

                    return true;
                }
            }
            return false;
        }
    }
}
