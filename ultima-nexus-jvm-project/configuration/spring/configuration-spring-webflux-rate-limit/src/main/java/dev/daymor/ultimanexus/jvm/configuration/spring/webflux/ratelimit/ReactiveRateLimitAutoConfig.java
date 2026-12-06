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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.ratelimit;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.HandlerMapping;

import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.DefaultReactiveRateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRateLimitWebFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit.ReactiveRouteRateLimitWebFilter;

/**
 * Registers rate-limit enforcement on the reactive web stack.
 *
 * <p>
 * Its whole reason for existing is that the servlet auto-configuration
 * registers a {@code HandlerInterceptor}, which WebFlux never invokes. Without
 * this, an application that declares a limit on a reactive endpoint gets the
 * annotation, the policy, the bucket backend — and no enforcement anywhere.
 * </p>
 *
 * <p>
 * The {@link BucketProvider} is <em>not</em> declared here. It comes from the
 * stack-neutral {@link RateLimitCoreAutoConfig}, which selects between the
 * in-memory and Redis backends from {@code ultima-nexus.rate-limit.backend}
 * and which the servlet auto-configuration builds on too. Declaring a second one
 * would give a mixed application two independent sets of buckets for one limit,
 * so this configuration requires the existing bean instead of competing with
 * it. The same holds for the trusted-proxy rule and the route limits and the
 * throttle cap: they come from the shared configuration, so a route declared
 * once is enforced, and a throttled request waits, the same way on whichever
 * stack the application runs. None of it references a servlet type, so a
 * reactive application stays a reactive one.
 * </p>
 *
 * {@snippet lang=properties :
 * # A reactive application needs no configuration beyond the limit itself.
 * ultima-nexus.rate-limit.enabled = true
 * ultima-nexus.rate-limit.backend = in-memory
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(after = RateLimitCoreAutoConfig.class)
@ConditionalOnClass(ReactiveRateLimitWebFilter.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnProperty(prefix = RateLimitProperties.PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(RateLimitProperties.class)
public class ReactiveRateLimitAutoConfig {

    /**
     * The reactive key resolver, unless the application supplies one.
     *
     * @param  properties      The configured headers.
     * @param  clientAddresses The trusted-proxy rule for the caller's address.
     * @return                 The resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(ClientAddresses.class)
    public ReactiveRateLimitKeyResolver ultimaNexusReactiveRateLimitKeyResolver(
        final RateLimitProperties properties, final ClientAddresses clientAddresses) {

        return new DefaultReactiveRateLimitKeyResolver(properties.headers().apiKey(), properties.headers().tenant(),
            clientAddresses);
    }

    /**
     * The filter that enforces route limits ahead of Spring Security.
     *
     * @param  bucketProvider  The shared bucket backend.
     * @param  routes          The route limits.
     * @param  clientAddresses The trusted-proxy rule for the caller's address.
     * @param  throttle        The throttle cap.
     * @return                 The filter.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean({
        BucketProvider.class, RouteRateLimits.class, ClientAddresses.class, RateLimitThrottle.class
    })
    public ReactiveRouteRateLimitWebFilter ultimaNexusReactiveRouteRateLimitWebFilter(
        final BucketProvider bucketProvider, final RouteRateLimits routes, final ClientAddresses clientAddresses,
        final RateLimitThrottle throttle) {

        return new ReactiveRouteRateLimitWebFilter(bucketProvider, routes, clientAddresses, throttle);
    }

    /**
     * The filter that enforces the limit.
     *
     * <p>
     * The handler mappings are injected as an {@link ObjectProvider} and read in
     * order rather than as a plain list: the filter has to consult them in the
     * same order the dispatcher does, and a bean of its own that depended on
     * every mapping eagerly would be built before some of them exist.
     * </p>
     *
     * @param  bucketProvider  The shared bucket backend.
     * @param  keyResolver     Resolves the key a request counts against.
     * @param  handlerMappings The mappings, in dispatcher order.
     * @param  throttle        The throttle cap.
     * @return                 The filter.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean({
        BucketProvider.class, RateLimitThrottle.class
    })
    public ReactiveRateLimitWebFilter ultimaNexusReactiveRateLimitWebFilter(
        final BucketProvider bucketProvider, final ReactiveRateLimitKeyResolver keyResolver,
        final ObjectProvider<HandlerMapping> handlerMappings, final RateLimitThrottle throttle) {

        final List<HandlerMapping> ordered = handlerMappings.orderedStream().toList();

        return new ReactiveRateLimitWebFilter(bucketProvider, keyResolver, ordered, throttle);
    }
}
