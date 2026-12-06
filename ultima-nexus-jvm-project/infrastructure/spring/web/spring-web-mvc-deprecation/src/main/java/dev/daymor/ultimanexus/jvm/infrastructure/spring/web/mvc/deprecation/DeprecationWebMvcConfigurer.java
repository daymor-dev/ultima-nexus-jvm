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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation;

import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC {@link WebMvcConfigurer} that registers the framework's
 * {@link DeprecationHeaderInterceptor} against every request path
 * ({@code /**}). The interceptor itself short-circuits when the
 * resolved handler is not a controller method or when the resolved
 * controller class carries no {@link DeprecatedApi} annotation, so
 * the registration is safe to apply globally.
 *
 * <p>
 * Wired by the framework's auto-config when the
 * {@code spring-web-mvc-deprecation} module is on the classpath;
 * applications can opt out by setting
 * {@code ultima-nexus.openapi.deprecation.enabled = false} (the
 * auto-config gates on that property).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecationHeaderInterceptor
 * @since  0.9.0
 */
public final class DeprecationWebMvcConfigurer implements WebMvcConfigurer {

    /** The interceptor instance constructor-injected by the auto-config. */
    private final DeprecationHeaderInterceptor interceptor;

    /**
     * Creates a configurer wrapping the supplied interceptor.
     *
     * @param interceptor the interceptor to register
     */
    public DeprecationWebMvcConfigurer(final DeprecationHeaderInterceptor interceptor) {

        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {

        registry.addInterceptor(interceptor).addPathPatterns("/**");
    }
}
