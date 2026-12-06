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

import java.util.Objects;
import java.util.Optional;

import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

/**
 * Enforces {@link RouteRateLimit route rate limits} on the reactive stack,
 * ahead of Spring Security's web filter chain.
 *
 * <p>
 * The peer of the servlet {@code RouteRateLimitFilter}. The routes it exists
 * for — Spring Security's sign-in, a federated broker's endpoints — are
 * answered by filters inside Spring Security's {@code WebFilterChainProxy},
 * never by a handler, so neither {@code @RateLimited} nor a filter ordered
 * after security would count them. This one therefore runs before security.
 * </p>
 *
 * <p>
 * A request whose path matches no route passes through untouched. A matching
 * one spends a token from its route's bucket for the client address — decided
 * by the shared trusted-proxy rule of {@link ClientAddresses}, and delayed until
 * it refills, within the {@link RateLimitThrottle} cap, when the route's policy
 * throttles — and carries the IETF {@code RateLimit-*} headers; a refused one is answered
 * {@code 429 Too Many Requests} with {@code Retry-After} and the same RFC 9457
 * body every other enforcement point writes.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveRouteRateLimitWebFilter routeRateLimitWebFilter(
 *     final BucketProvider buckets, final RouteRateLimits routes, final ClientAddresses addresses,
 *     final RateLimitThrottle throttle) {
 *
 *     return new ReactiveRouteRateLimitWebFilter(buckets, routes, addresses, throttle);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RouteRateLimit
 * @see    ClientAddresses
 * @since  0.9.0
 */
public class ReactiveRouteRateLimitWebFilter implements WebFilter, Ordered {

    /** How far behind the highest precedence the filter runs. */
    private static final int ORDER_MARGIN = 10;

    /**
     * Runs ahead of Spring Security's {@code WebFilterChainProxy} (order
     * {@code -100}): the routes limited here are served by filters inside that
     * chain, and a limit on a sign-in route has to refuse before the sign-in
     * runs. The margin keeps it behind the correlation-id filter, so a refusal
     * is still traceable, and behind the CORS filter, so a browser's preflight
     * is answered without spending a token.
     */
    private static final int FILTER_ORDER = HIGHEST_PRECEDENCE + ORDER_MARGIN;

    /** The bucket backend. */
    private final BucketProvider buckets;

    /** The routes in force. */
    private final RouteRateLimits routes;

    /** Decides the address a request is counted against. */
    private final ClientAddresses clientAddresses;

    /** Caps how long a throttled request waits for its token. */
    private final RateLimitThrottle throttle;

    /**
     * Creates the filter.
     *
     * @param bucketProvider The bucket backend.
     * @param routeLimits    The routes in force.
     * @param addresses      Decides the address a request is counted against.
     * @param throttleCap    Caps how long a throttled request waits for its token.
     */
    public ReactiveRouteRateLimitWebFilter(
        final BucketProvider bucketProvider, final RouteRateLimits routeLimits, final ClientAddresses addresses,
        final RateLimitThrottle throttleCap) {

        this.buckets = Objects.requireNonNull(bucketProvider, "bucketProvider");
        this.routes = Objects.requireNonNull(routeLimits, "routeLimits");
        this.clientAddresses = Objects.requireNonNull(addresses, "addresses");
        this.throttle = Objects.requireNonNull(throttleCap, "throttleCap");
    }

    @Override
    public int getOrder() {

        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        final ServerHttpRequest request = exchange.getRequest();
        final Optional<RouteRateLimit> route = routes.limitFor(request.getPath().pathWithinApplication().value());

        if (route.isEmpty()) {

            return chain.filter(exchange);
        }
        final RouteRateLimit matched = route.get();

        return spend(request, matched).flatMap(verdict -> {

            final ServerHttpResponse response = exchange.getResponse();
            ReactiveRateLimitResponses.writeHeaders(response, verdict);

            if (verdict.allowed()) {

                return chain.filter(exchange);
            }

            return ReactiveRateLimitResponses.refuse(response, verdict);
        });
    }

    /**
     * Spends a token from the route's bucket for the request's client, waiting
     * for it when the route throttles.
     *
     * @param  request The request.
     * @param  route   The route the request matched.
     * @return         What the bucket decided, once the backend has answered.
     */
    private Mono<RateLimitVerdict> spend(final ServerHttpRequest request, final RouteRateLimit route) {

        final String address = clientAddresses.resolve(PeerAddresses.of(request),
            request.getHeaders().getFirst(ClientAddresses.X_FORWARDED_FOR));
        final String key = RouteRateLimits.bucketKey(route, address);

        return ReactiveTokenSpender.spend(buckets, key, route.policy(), throttle);
    }
}
