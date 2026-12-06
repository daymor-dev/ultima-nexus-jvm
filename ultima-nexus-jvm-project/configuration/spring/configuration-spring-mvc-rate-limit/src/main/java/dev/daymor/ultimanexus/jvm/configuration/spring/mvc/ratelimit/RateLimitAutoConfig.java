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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.ratelimit;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit.RateLimitProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.DefaultRateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitKeyResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitProblemWriter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RateLimitWebMvcConfigurer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit.RouteRateLimitFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

/**
 * Spring Boot auto-configuration registering rate-limit enforcement on the
 * servlet stack: the framework's {@link RateLimitInterceptor}, its key
 * resolver and problem-body writer, the {@link WebMvcConfigurer} attaching
 * the interceptor, and the {@link RouteRateLimitFilter} limiting filter-served
 * routes by path.
 *
 * <p>
 * Activation is conditional on a servlet web application, on the framework's
 * {@link RateLimitInterceptor} being on the classpath, and on the
 * {@code ultima-nexus.rate-limit.enabled} runtime toggle being unset or
 * {@code true}.
 * </p>
 *
 * <p>
 * The {@link BucketProvider} backend, the trusted-proxy rule, the route limits
 * and the throttle cap are not declared here: they come from
 * {@link RateLimitCoreAutoConfig}, which this configuration orders after, so a
 * limit declared once is counted in one set of buckets on either web stack.
 * The route filter is registered ahead of Spring Security's filter chain,
 * whose sign-in and broker filters serve the routes it limits.
 * </p>
 *
 * <p>
 * Every bean is {@link ConditionalOnMissingBean}, so an application may
 * register its own {@link RateLimitKeyResolver} to override the framework
 * default entirely.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.rate-limit.headers.api-key = X-API-Key
 * ultima-nexus.rate-limit.headers.tenant = X-Tenant-ID
 * }
 *
 * @author Malcolm Rozé
 * @see    RateLimitInterceptor
 * @see    RateLimitCoreAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = RateLimitCoreAutoConfig.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(RateLimitInterceptor.class)
@ConditionalOnProperty(prefix = RateLimitProperties.PREFIX, name = "enabled", matchIfMissing = true)
public class RateLimitAutoConfig {

    /**
     * Registers the default key resolver covering {@code USER},
     * {@code API_KEY}, {@code IP}, and {@code TENANT}.
     *
     * @param  properties      the resolved runtime properties.
     * @param  clientAddresses the trusted-proxy rule for the client IP.
     * @return                 the default key resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public RateLimitKeyResolver ultimaNexusRateLimitKeyResolver(
        final RateLimitProperties properties, final ClientAddresses clientAddresses) {

        return new DefaultRateLimitKeyResolver(properties.headers().apiKey(), properties.headers().tenant(),
            clientAddresses);
    }

    /**
     * Registers the RFC 9457 problem-body writer for {@code 429}
     * rejections.
     *
     * @return the problem-body writer.
     */
    @Bean
    @ConditionalOnMissingBean
    public RateLimitProblemWriter ultimaNexusRateLimitProblemWriter() {

        return new RateLimitProblemWriter();
    }

    /**
     * Registers the framework's {@link RateLimitInterceptor} bean.
     *
     * @param  bucketProvider the selected backend.
     * @param  keyResolver    the client-key resolver.
     * @param  problemWriter  the problem-body writer.
     * @param  throttle       the throttle cap.
     * @return                the registered interceptor.
     */
    @Bean
    @ConditionalOnMissingBean
    public RateLimitInterceptor ultimaNexusRateLimitInterceptor(
        final BucketProvider bucketProvider, final RateLimitKeyResolver keyResolver,
        final RateLimitProblemWriter problemWriter, final RateLimitThrottle throttle) {

        return new RateLimitInterceptor(bucketProvider, keyResolver, problemWriter, throttle);
    }

    /**
     * Registers a {@link WebMvcConfigurer} that attaches the
     * interceptor to every request path.
     *
     * @param  interceptor the interceptor bean.
     * @return             the configurer registering it.
     */
    @Bean
    @ConditionalOnMissingBean(RateLimitWebMvcConfigurer.class)
    public WebMvcConfigurer ultimaNexusRateLimitWebMvcConfigurer(final RateLimitInterceptor interceptor) {

        return new RateLimitWebMvcConfigurer(interceptor);
    }

    /**
     * Nested configuration registering the servlet route filter, only when
     * Spring Boot's servlet filter registration is on the classpath.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(FilterRegistrationBean.class)
    static class ServletRouteRateLimitConfiguration {

        /**
         * Runs behind the framework's CORS filter ({@code -102}), so a browser's
         * preflight is answered without spending a token, and ahead of Spring
         * Security's filter chain ({@code -100}), whose sign-in and broker
         * filters serve the routes this limits. Spring Security's constant is
         * not referenced, to keep this module free of a security dependency.
         */
        private static final int ROUTE_FILTER_ORDER = -101;

        /**
         * Registers the route filter ahead of Spring Security's chain.
         *
         * @param  bucketProvider  the selected backend.
         * @param  routes          the route limits.
         * @param  clientAddresses the trusted-proxy rule.
         * @param  problemWriter   the problem-body writer.
         * @param  throttle        the throttle cap.
         * @return                 the ordered filter registration.
         */
        @Bean
        @ConditionalOnMissingBean(name = "ultimaNexusRouteRateLimitFilter")
        FilterRegistrationBean<RouteRateLimitFilter> ultimaNexusRouteRateLimitFilter(
            final BucketProvider bucketProvider, final RouteRateLimits routes, final ClientAddresses clientAddresses,
            final RateLimitProblemWriter problemWriter, final RateLimitThrottle throttle) {

            final FilterRegistrationBean<RouteRateLimitFilter> registration = new FilterRegistrationBean<>(
                new RouteRateLimitFilter(bucketProvider, routes, clientAddresses, problemWriter, throttle));

            registration.setOrder(ROUTE_FILTER_ORDER);
            return registration;
        }
    }
}
