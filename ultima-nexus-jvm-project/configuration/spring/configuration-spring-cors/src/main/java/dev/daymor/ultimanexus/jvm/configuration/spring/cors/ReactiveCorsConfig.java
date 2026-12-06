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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Registers the reactive enforcement of the framework's global CORS policy.
 *
 * <p>
 * The WebFlux peer of the servlet {@code CorsFilter} that
 * {@link CorsAutoConfig} registers. It exists because a
 * {@code FilterRegistrationBean} is a servlet concept that WebFlux ignores
 * entirely: a reactive application could bind every
 * {@code ultima-nexus.cors.*} property, publish the
 * {@code CorsConfigurationSource} bean, and still answer a cross-origin
 * request with no {@code Access-Control-Allow-Origin} header and no warning
 * — the policy was configured and enforced nowhere.
 * </p>
 *
 * <p>
 * {@link CorsWebFilter} answers a preflight itself and adds the response
 * headers whether or not the reactive security chain is active, which mirrors
 * the servlet filter's role. It is ordered ahead of Spring Security's chain so
 * a credential-less preflight {@code OPTIONS} is answered before the
 * authorization rules could reject it.
 * </p>
 *
 * <p>
 * The reactive filter takes the reactive
 * {@code org.springframework.web.cors.reactive.CorsConfigurationSource},
 * which is a different type from the servlet interface of the same simple
 * name that {@link CorsAutoConfig} publishes — so the source is built here
 * from the shared {@link CorsPolicy#from(CorsProperties)}
 * policy rather than injected, keeping one definition of the policy and one
 * of each stack's plumbing.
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
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(CorsWebFilter.class)
public class ReactiveCorsConfig {

    /** Path pattern matched by the framework's global CORS source. */
    private static final String ALL_PATHS = "/**";

    /**
     * Order placing the CORS filter ahead of Spring Security's reactive
     * chain, so a credential-less preflight is answered before the
     * authorization rules run.
     */
    private static final int CORS_FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 8;

    /**
     * Registers the reactive {@link CorsWebFilter} enforcing the framework's
     * global policy.
     *
     * @param  properties            the bound CORS configuration.
     * @return                       the reactive CORS filter.
     * @throws IllegalStateException when {@code allow-credentials} is
     *                               {@code true} and the origin allow-list
     *                               contains the {@code "*"} wildcard.
     */
    @Bean
    @ConditionalOnMissingBean
    @Order(CORS_FILTER_ORDER)
    public CorsWebFilter ultimaNexusCorsWebFilter(final CorsProperties properties) {

        final CorsConfiguration configuration = CorsPolicy.from(properties);
        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(ALL_PATHS, configuration);
        return new CorsWebFilter(source);
    }
}
