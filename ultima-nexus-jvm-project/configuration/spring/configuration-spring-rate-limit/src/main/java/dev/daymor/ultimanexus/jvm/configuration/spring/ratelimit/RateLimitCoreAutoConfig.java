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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

/**
 * Spring Boot auto-configuration registering the stack-neutral half of the
 * framework's token-bucket rate limiting: the {@link BucketProvider} backend
 * selected by {@code ultima-nexus.rate-limit.backend}, the trusted-proxy rule,
 * the route limits and the throttle cap.
 *
 * <p>
 * Every enforcement point — the Spring MVC interceptor and route filter, the
 * WebFlux web filters — consumes these same beans, so one declared limit is
 * counted in one set of buckets whichever stack serves the request. The
 * stack-specific auto-configurations order themselves after this one and add
 * only their request-facing seams. Nothing here references a servlet or
 * reactive type, so a reactive application keeps the web-application type
 * Spring Boot deduces from its own stack.
 * </p>
 *
 * <p>
 * The backend is selected by the {@code ultima-nexus.rate-limit.backend}
 * property:
 * </p>
 * <ul>
 * <li>{@code in-memory} (default) — a Caffeine-backed provider,
 * single-instance only;</li>
 * <li>{@code redis} — a Redis-backed provider over Bucket4j's Lettuce
 * compare-and-swap proxy manager, requiring the Bucket4j Lettuce module and
 * Spring Data Redis (for the resolved connection details) on the
 * classpath.</li>
 * </ul>
 *
 * <p>
 * Routes answered by filters rather than handlers are limited by path: the
 * {@link RouteRateLimits} bean gathers the routes declared under
 * {@code ultima-nexus.rate-limit.routes} first, then every
 * {@link RouteRateLimit} bean another module or the application contributes.
 * A route declared in properties under the name of a contributed bean replaces
 * that bean, so an application retunes a framework-contributed limit without
 * code.
 * </p>
 *
 * <p>
 * The Redis store lives in {@link RedisBucketProviderConfiguration}, guarded
 * by a class condition, so the auto-configuration parses cleanly even when the
 * Lettuce module is absent. Every bean is
 * {@link ConditionalOnMissingBean}, so an application may register its own
 * {@link BucketProvider} to override the framework default entirely. The
 * whole configuration backs off when {@code ultima-nexus.rate-limit.enabled}
 * is {@code false}.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.rate-limit.backend = in-memory
 * ultima-nexus.rate-limit.trusted-proxies = 10.0.0.1
 * ultima-nexus.rate-limit.routes.auth.paths = /api/auth/**
 * ultima-nexus.rate-limit.routes.auth.limit = 20/minute
 * }
 *
 * @author Malcolm Rozé
 * @see    RateLimitProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = RateLimitProperties.PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(RateLimitProperties.class)
@Import(RedisBucketProviderConfiguration.class)
public class RateLimitCoreAutoConfig {

    /**
     * Registers the trusted-proxy rule deciding a caller's address, from
     * {@code ultima-nexus.rate-limit.trusted-proxies}.
     *
     * @param  properties the resolved runtime properties.
     * @return            the rule.
     */
    @Bean
    @ConditionalOnMissingBean
    public ClientAddresses ultimaNexusRateLimitClientAddresses(final RateLimitProperties properties) {

        return new ClientAddresses(properties.trustedProxies());
    }

    /**
     * Registers the route limits: the routes declared in properties, in
     * declaration order, then every contributed {@link RouteRateLimit} bean
     * whose name no property route already claims. Two contributed beans
     * under one name fail startup, since their buckets would merge.
     *
     * @param  properties  the resolved runtime properties.
     * @param  contributed the {@link RouteRateLimit} beans, in bean order.
     * @return             the route limits.
     */
    @Bean
    @ConditionalOnMissingBean
    public RouteRateLimits ultimaNexusRouteRateLimits(
        final RateLimitProperties properties, final ObjectProvider<RouteRateLimit> contributed) {

        final List<RouteRateLimit> routes = new ArrayList<>(properties.routeLimits());
        final Set<String> configured = properties.routes().keySet();

        contributed.orderedStream().filter(route -> !configured.contains(route.name())).forEach(routes::add);
        return new RouteRateLimits(routes);
    }

    /**
     * Registers the cap on how long a request under a {@code THROTTLE} policy
     * waits for its token, from
     * {@code ultima-nexus.rate-limit.throttle.max-wait}; every enforcement
     * point, servlet and reactive, applies this one bean.
     *
     * @param  properties the resolved runtime properties.
     * @return            the throttle cap.
     */
    @Bean
    @ConditionalOnMissingBean
    public RateLimitThrottle ultimaNexusRateLimitThrottle(final RateLimitProperties properties) {

        return properties.throttle().toThrottle();
    }

    /**
     * Registers the in-memory Caffeine bucket provider — the default
     * backend, selected when {@code ultima-nexus.rate-limit.backend} is unset
     * or {@code in-memory}.
     *
     * @param  properties the resolved runtime properties.
     * @return            the Caffeine-backed provider.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(
        prefix = RateLimitProperties.PREFIX,
        name = "backend",
        havingValue = "in-memory",
        matchIfMissing = true)
    public BucketProvider ultimaNexusBucketProvider(final RateLimitProperties properties) {

        return new CaffeineBucketProvider(properties.buckets().maxIdle(), properties.buckets().maxCount());
    }
}
