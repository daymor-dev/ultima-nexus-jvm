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

import java.util.Objects;

import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

/**
 * Spring MVC {@link WebMvcConfigurer} that registers the framework's
 * {@link RateLimitInterceptor} against every request path
 * ({@code /**}). The interceptor short-circuits when the resolved
 * handler carries no {@link RateLimited} marker, so the registration
 * is safe to apply globally.
 *
 * <p>
 * Wired by the framework's auto-config when the
 * {@code spring-web-mvc-rate-limit} module is on the classpath;
 * applications opt out by setting
 * {@code ultima-nexus.rate-limit.enabled = false} (the auto-config
 * gates on that property).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitInterceptor
 * @since  0.9.0
 */
public final class RateLimitWebMvcConfigurer implements WebMvcConfigurer {

    /** The interceptor instance constructor-injected by the auto-config. */
    private final RateLimitInterceptor interceptor;

    /**
     * Creates a configurer wrapping the supplied interceptor.
     *
     * @param interceptor the interceptor to register.
     */
    public RateLimitWebMvcConfigurer(final RateLimitInterceptor interceptor) {

        this.interceptor = Objects.requireNonNull(interceptor, "interceptor");
    }

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {

        registry.addInterceptor(interceptor).addPathPatterns("/**");
    }
}
