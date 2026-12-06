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

package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

/**
 * Runtime properties for the framework's token-bucket rate limiting.
 *
 * {@snippet lang=properties :
 *
 * # application.properties (showing every default)
 * # ultima-nexus.rate-limit.enabled = true            (disable the whole sub-system without removing the dependency)
 * # ultima-nexus.rate-limit.backend = in-memory        (in-memory | redis)
 * # ultima-nexus.rate-limit.buckets.max-idle = PT1H     (evict an idle client's bucket after this long)
 * # ultima-nexus.rate-limit.buckets.max-count = 100000  (in-memory backend: most buckets held at once)
 * # ultima-nexus.rate-limit.throttle.max-wait = PT5S    (longest a THROTTLE request waits for its token)
 * # ultima-nexus.rate-limit.headers.api-key = X-API-Key (header read by the API_KEY key strategy)
 * # ultima-nexus.rate-limit.headers.tenant = X-Tenant-ID (header read by the TENANT key strategy)
 * # ultima-nexus.rate-limit.trusted-proxies =           (proxies whose X-Forwarded-For is believed)
 *
 * # A limit on routes no handler serves, counted per client address:
 * ultima-nexus.rate-limit.routes.auth.paths = /api/auth/**
 * ultima-nexus.rate-limit.routes.auth.limit = 20/minute
 * # ultima-nexus.rate-limit.routes.auth.on-exceed = reject (reject | throttle)
 * }
 *
 * @param  enabled        when {@code true} (default), the framework
 *                        registers the rate-limit interceptor, the route
 *                        filter and the selected backend. Set to
 *                        {@code false} to disable the whole sub-system
 *                        without removing the dependency.
 * @param  backend        which backend holds the bucket state: an
 *                        in-memory Caffeine cache (default,
 *                        single-instance only) or a shared Redis store
 *                        (clustered deployments). Redis requires the
 *                        Bucket4j Lettuce module and a Lettuce client
 *                        on the classpath.
 * @param  buckets        how long idle buckets are kept and how many the
 *                        in-memory backend holds.
 * @param  headers        the request headers the {@code API_KEY} and
 *                        {@code TENANT} key strategies read.
 * @param  throttle       how long a request under a {@code THROTTLE}
 *                        policy may wait for its token.
 * @param  trustedProxies the IP addresses of the proxies whose
 *                        {@code X-Forwarded-For} is believed. Empty by
 *                        default, which means the header is never read
 *                        and the socket address decides — the only safe
 *                        choice for a directly exposed server.
 * @param  routes         limits applied by request path, keyed by
 *                        route name, checked in declaration order. A
 *                        route here replaces a {@code RouteRateLimit}
 *                        bean of the same name.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
@ConfigurationProperties(prefix = RateLimitProperties.PREFIX)
public record RateLimitProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("in-memory") Backend backend, @DefaultValue Buckets buckets,
    @DefaultValue Headers headers, @DefaultValue Throttle throttle, List<String> trustedProxies,
    Map<String, Route> routes) {

    /** Root prefix of the framework's rate-limit configuration properties. */
    public static final String PREFIX = "ultima-nexus.rate-limit";

    /**
     * Copies the collections, keeping the routes in declaration order.
     *
     * @param enabled        Whether rate limiting is on.
     * @param backend        The bucket backend.
     * @param buckets        The bucket retention bounds.
     * @param headers        The key-strategy headers.
     * @param throttle       The throttle cap.
     * @param trustedProxies The trusted proxies, or {@code null} for none.
     * @param routes         The route limits, or {@code null} for none.
     */
    public RateLimitProperties {

        trustedProxies = List.copyOf(Objects.requireNonNullElse(trustedProxies, List.of()));
        routes = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNullElse(routes, Map.of())));
    }

    /**
     * The configured routes as route limits, in declaration order.
     *
     * @return                       The route limits.
     * @throws IllegalStateException When a route names no path or its limit
     *                               is not a rate expression.
     */
    public List<RouteRateLimit> routeLimits() {

        final List<RouteRateLimit> limits = new ArrayList<>(routes.size());

        for (final Map.Entry<String, Route> route: routes.entrySet()) {

            limits.add(route.getValue().toLimit(route.getKey()));
        }
        return Collections.unmodifiableList(limits);
    }

    /**
     * The backend that holds the framework's token-bucket state.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Backend {

        /** In-memory Caffeine cache — single-instance deployments only. */
        IN_MEMORY,

        /** Shared Redis store — requires the Bucket4j Lettuce module on the classpath. */
        REDIS
    }

    /**
     * How long idle buckets are kept and how many the in-memory backend holds.
     *
     * {@snippet lang=properties :
     *
     * ultima-nexus.rate-limit.buckets.max-idle = PT2H
     * ultima-nexus.rate-limit.buckets.max-count = 50000
     * }
     *
     * @param  maxIdle  How long an idle client's bucket is kept before eviction; one hour by default. Sized to
     *                  comfortably exceed the longest refill window, so an active client is never evicted mid-window.
     * @param  maxCount The most buckets the in-memory backend holds at once; 100,000 by default. Beyond it those
     *                  least likely to be used again are evicted: bucket keys carry a caller-influenced address, so an
     *                  unbounded cache would let a caller choose how much memory it costs.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record Buckets(@DefaultValue("PT1H") Duration maxIdle, @DefaultValue("100000") long maxCount) {

        /** The fewest buckets the in-memory backend may be sized for. */
        private static final long MIN_COUNT = 1L;

        /**
         * Validates the bucket bound.
         *
         * @param maxIdle  How long an idle bucket is kept.
         * @param maxCount The most buckets held in memory; at least one.
         */
        public Buckets {

            if (maxCount < MIN_COUNT) {

                throw new IllegalArgumentException(PREFIX + ".buckets.max-count must be at least 1, got " + maxCount);
            }
        }
    }

    /**
     * How long a request under a {@code THROTTLE} policy may wait for its token.
     *
     * {@snippet lang=properties :
     *
     * ultima-nexus.rate-limit.throttle.max-wait = PT2S
     * }
     *
     * @param  maxWait The longest wait; five seconds by default. A request whose token refills later is refused with
     *                 {@code 429}, as a {@code REJECT} policy refuses it; {@code PT0S} makes every throttled policy
     *                 refuse at once.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Throttle(@DefaultValue("PT5S") Duration maxWait) {

        /**
         * The throttle cap the enforcement points apply.
         *
         * @return The cap.
         */
        public RateLimitThrottle toThrottle() {

            return new RateLimitThrottle(maxWait);
        }
    }

    /**
     * The request headers the header-based key strategies read.
     *
     * {@snippet lang=properties :
     *
     * ultima-nexus.rate-limit.headers.api-key = X-Client-Key
     * ultima-nexus.rate-limit.headers.tenant = X-Org
     * }
     *
     * @param  apiKey The header the {@code API_KEY} strategy reads; {@code X-API-Key} by default.
     * @param  tenant The header the {@code TENANT} strategy reads; {@code X-Tenant-ID} by default.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    public record Headers(@DefaultValue("X-API-Key") String apiKey, @DefaultValue("X-Tenant-ID") String tenant) {}

    /**
     * One limit applied by request path.
     *
     * {@snippet lang=properties :
     *
     * ultima-nexus.rate-limit.routes.auth.paths = /api/auth/**
     * ultima-nexus.rate-limit.routes.auth.limit = 20/minute
     * ultima-nexus.rate-limit.routes.auth.burst = 5
     * ultima-nexus.rate-limit.routes.auth.on-exceed = throttle
     * }
     *
     * @param  paths    The path patterns, in Spring's {@code PathPattern} syntax,
     *                  relative to the context path.
     * @param  limit    The rate, as {@code <count>/<window>} — {@code 20/minute},
     *                  {@code 5/second}, {@code 1000/hour}, {@code 10000/day}.
     * @param  burst    Extra tokens above the steady rate a client may spend
     *                  at once; none by default.
     * @param  onExceed What an exhausted client gets: {@code reject} (the
     *                  default) refuses it at once, {@code throttle} holds the
     *                  request until a token refills, within
     *                  {@code ultima-nexus.rate-limit.throttle.max-wait}.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record Route(
        List<String> paths, @Nullable String limit, @DefaultValue("0") int burst,
        @DefaultValue("reject") RateLimitPolicy.ExceedAction onExceed) {

        /**
         * Copies the paths, treating an unset list as empty.
         *
         * @param paths    The path patterns, or {@code null} for none.
         * @param limit    The rate expression.
         * @param burst    The burst allowance.
         * @param onExceed The exceed action.
         */
        public Route {

            paths = List.copyOf(Objects.requireNonNullElse(paths, List.of()));
        }

        /**
         * The route limit this configuration describes.
         *
         * @param  name                  The route's name, as configured.
         * @return                       The route limit.
         * @throws IllegalStateException When the route names no path or its
         *                               limit is not a rate expression.
         */
        RouteRateLimit toLimit(final String name) {

            final String property = PREFIX + ".routes." + name;

            if (paths.isEmpty()) {

                throw new IllegalStateException(property + ".paths names no path to limit");
            }
            final RateLimitPolicy policy = RateLimitPolicy.parse(limit, burst, onExceed.name());

            if (policy == null) {

                throw new IllegalStateException(property
                    + ".limit '"
                    + limit
                    + "' is not a rate: use <count>/<window>, such as 20/minute, with a window of second, minute,"
                    + " hour or day");
            }
            return new RouteRateLimit(name, paths, policy);
        }
    }
}
