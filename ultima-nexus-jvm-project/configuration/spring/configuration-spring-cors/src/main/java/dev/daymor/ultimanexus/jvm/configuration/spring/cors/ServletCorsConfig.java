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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Registers the servlet enforcement of the framework's global CORS policy.
 *
 * <p>
 * {@link CorsFilter} extends {@code OncePerRequestFilter} and adds the CORS
 * response headers whether or not Spring Security is present, so the policy
 * applies uniformly to a plain {@code DispatcherServlet} as well as to a
 * secured chain — a bare {@link CorsConfigurationSource} bean is consulted by
 * Spring Security but not by the servlet itself. Placing it before the security
 * filter chain (order {@code -102} against Security's {@code -100}) means a
 * credential-less preflight {@code OPTIONS} is answered before
 * {@code anyRequest().authenticated()} could reject it, so no
 * {@code http.cors(...)} wiring is needed on this stack and headers are never
 * emitted twice.
 * </p>
 *
 * <p>
 * Its own class rather than a conditional method on {@link CorsAutoConfig},
 * and that matters: Spring reflects over every method of a configuration class
 * when it evaluates a condition on any one of them, so a
 * {@link FilterRegistrationBean} return type sitting beside the shared beans
 * made the whole auto-configuration fail to introspect on a reactive-only
 * classpath — before any condition could exclude it. The reactive peer,
 * {@link ReactiveCorsConfig}, is separated for the same reason.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.cors.enabled         = true
 * ultima-nexus.cors.allowed-origins = https://app.example.com
 * }
 *
 * @author Malcolm Rozé
 * @see    CorsAutoConfig
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "ultima-nexus.cors", name = "enabled", havingValue = "true")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(CorsFilter.class)
public class ServletCorsConfig {

    /** Path pattern matched by the framework's global CORS source. */
    private static final String ALL_PATHS = "/**";

    /**
     * Servlet-filter order placing the CORS filter ahead of Spring Security
     * (whose chain defaults to {@code -100}), so a credential-less preflight is
     * answered before the authentication rules run.
     */
    private static final int CORS_FILTER_ORDER = -102;

    /**
     * Registers the framework's application-wide {@link CorsConfigurationSource}.
     *
     * <p>
     * Declared here rather than beside the shared beans because the type is
     * servlet-only in a way that is easy to miss: its single method takes an
     * {@code HttpServletRequest}, so on a reactive-only classpath the interface
     * cannot be loaded at all and any bean definition naming it fails the whole
     * context. The reactive stack builds its own source, from the same policy.
     * </p>
     *
     * @param  properties            The bound CORS configuration.
     * @return                       The global CORS source consulted for every
     *                               route.
     * @throws IllegalStateException When {@code allow-credentials} is
     *                               {@code true} and the origin allow-list
     *                               contains the {@code "*"} wildcard.
     */
    @Bean
    @ConditionalOnMissingBean
    public CorsConfigurationSource ultimaNexusCorsConfigurationSource(final CorsProperties properties) {

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(ALL_PATHS, CorsPolicy.from(properties));
        return source;
    }

    /**
     * Registers the servlet-level {@link CorsFilter} enforcing the framework's
     * global policy, ordered ahead of Spring Security.
     *
     * @param  corsConfigurationSource The resolved global CORS policy.
     * @return                         The ordered CORS filter registration.
     */
    @Bean
    @ConditionalOnMissingBean
    public FilterRegistrationBean<CorsFilter> ultimaNexusCorsFilter(
        final CorsConfigurationSource corsConfigurationSource) {

        final FilterRegistrationBean<CorsFilter> registration
            = new FilterRegistrationBean<>(new CorsFilter(corsConfigurationSource));

        registration.setOrder(CORS_FILTER_ORDER);
        return registration;
    }
}
