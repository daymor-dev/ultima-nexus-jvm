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

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import io.github.bucket4j.Bucket;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

/**
 * Enforces {@link RouteRateLimit route rate limits} on the servlet stack,
 * ahead of Spring Security's filter chain.
 *
 * <p>
 * Registered as a servlet filter rather than a handler interceptor because the
 * routes it exists for are answered by filters: Spring Security's sign-in and
 * a federated broker's routes never reach a handler, so an interceptor would
 * count nothing there. Placed ahead of the security chain for the same
 * reason — a limit on a sign-in route has to refuse before the sign-in runs.
 * </p>
 *
 * <p>
 * A request whose path matches no route passes through untouched. A matching
 * one spends a token from its route's bucket for the client address — waiting
 * for the refill, within the {@link RateLimitThrottle} cap, when the route's
 * policy throttles — and carries the IETF {@code RateLimit-*} headers; a refused one is answered
 * {@code 429 Too Many Requests} with {@code Retry-After} and the same RFC 9457
 * body the handler interceptor writes, and goes no further.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * FilterRegistrationBean<RouteRateLimitFilter> routeRateLimitFilter(
 *     final BucketProvider buckets, final RouteRateLimits routes, final ClientAddresses addresses) {
 *
 *     final RouteRateLimitFilter filter = new RouteRateLimitFilter(buckets, routes, addresses,
 *         new RateLimitProblemWriter(), RateLimitThrottle.defaults());
 *
 *     return new FilterRegistrationBean<>(filter);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RouteRateLimit
 * @see    ClientAddresses
 * @since  0.9.0
 */
public final class RouteRateLimitFilter extends OncePerRequestFilter {

    /** The bucket backend. */
    private final BucketProvider buckets;

    /** The routes in force. */
    private final RouteRateLimits routes;

    /** Decides the address a request is counted against. */
    private final ClientAddresses clientAddresses;

    /** Writes the refusal's problem body. */
    private final RateLimitProblemWriter problemWriter;

    /** Caps how long a throttled request waits for its token. */
    private final RateLimitThrottle throttle;

    /**
     * Creates the filter.
     *
     * @param bucketProvider The bucket backend.
     * @param routeLimits    The routes in force.
     * @param addresses      Decides the address a request is counted against.
     * @param problemBody    Writes the refusal's problem body.
     * @param throttleCap    Caps how long a throttled request waits.
     */
    public RouteRateLimitFilter(
        final BucketProvider bucketProvider, final RouteRateLimits routeLimits, final ClientAddresses addresses,
        final RateLimitProblemWriter problemBody, final RateLimitThrottle throttleCap) {

        super();
        this.buckets = Objects.requireNonNull(bucketProvider, "bucketProvider");
        this.routes = Objects.requireNonNull(routeLimits, "routeLimits");
        this.clientAddresses = Objects.requireNonNull(addresses, "addresses");
        this.problemWriter = Objects.requireNonNull(problemBody, "problemBody");
        this.throttle = Objects.requireNonNull(throttleCap, "throttleCap");
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        final Optional<RouteRateLimit> route = routes.limitFor(pathWithinApplication(request));

        if (route.isEmpty() || admit(request, response, route.get())) {

            filterChain.doFilter(request, response);
        }
    }

    /**
     * Spends a token, waiting for it when the route throttles, and answers the
     * refusal when there is none.
     *
     * @param  request     The request.
     * @param  response    The response.
     * @param  route       The route the request matched.
     * @return             Whether the request may continue.
     * @throws IOException When the refusal cannot be written.
     */
    private
        boolean admit(final HttpServletRequest request, final HttpServletResponse response, final RouteRateLimit route)
            throws IOException {

        final String address
            = clientAddresses.resolve(request.getRemoteAddr(), request.getHeader(ClientAddresses.X_FORWARDED_FOR));
        final Bucket bucket = buckets.resolveBucket(RouteRateLimits.bucketKey(route, address), route.policy());
        final RateLimitVerdict verdict = throttle.spend(bucket, route.policy());
        response.setHeader(RateLimitVerdict.LIMIT_HEADER, Long.toString(verdict.limit()));
        response.setHeader(RateLimitVerdict.REMAINING_HEADER, Long.toString(verdict.remaining()));
        response.setHeader(RateLimitVerdict.RESET_HEADER, Long.toString(verdict.resetSeconds()));

        if (verdict.allowed()) {

            return true;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(verdict.retryAfterSeconds()));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        problemWriter.write(response, verdict.retryAfterSeconds());
        response.flushBuffer();
        return false;
    }

    /**
     * The request path below the context path, which is what route patterns
     * are written against.
     *
     * @param  request The request.
     * @return         The path within the application.
     */
    private static String pathWithinApplication(final HttpServletRequest request) {

        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
