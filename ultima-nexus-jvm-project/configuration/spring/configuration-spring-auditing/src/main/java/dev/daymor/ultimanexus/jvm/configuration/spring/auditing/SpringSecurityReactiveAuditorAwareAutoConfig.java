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

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Spring Boot auto-configuration that registers a default
 * {@link ReactiveAuditorAware ReactiveAuditorAware&lt;String&gt;} backed by Spring Security's
 * {@link ReactiveSecurityContextHolder}.
 *
 * <p>
 * The reactive twin of {@link SpringSecurityAuditorAwareAutoConfig}, for the stores whose writes run on a Reactor
 * chain (Spring Data R2DBC), where the authenticated principal is in the subscription's context and the blocking
 * {@code AuditorAware} would find nothing. It follows the same rules: applied only when Spring Security and Reactor
 * are on the classpath and the context declares no {@code ReactiveAuditorAware} of its own; the
 * {@code ultima-nexus.security.auditor.claim} property selects the JWT-claim variant when the OAuth2 JOSE module is
 * present. An application without Spring Security sees no default bean, so its audit author stays {@code null}
 * until it supplies one.
 * </p>
 *
 * {@snippet :
 *
 * // Wired automatically on a WebFlux application with Spring Security. To override:
 * // @Bean
 * // ReactiveAuditorAware<String> myAuditor() { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringSecurityReactiveAuditorAware
 * @see    JwtClaimReactiveAuditorAware
 * @see    SpringSecurityAuditorAwareAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass({
    Authentication.class, ReactiveSecurityContextHolder.class, ReactiveAuditorAware.class
})
@ConditionalOnMissingBean(ReactiveAuditorAware.class)
@EnableConfigurationProperties(SpringSecurityAuditorAwareProperties.class)
public class SpringSecurityReactiveAuditorAwareAutoConfig {

    /**
     * Registers the default Spring-Security-backed reactive auditor when no higher-precedence one is registered.
     *
     * @return a {@link SpringSecurityReactiveAuditorAware} instance.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveAuditorAware.class)
    ReactiveAuditorAware<String> springSecurityReactiveAuditorAware() {

        return new SpringSecurityReactiveAuditorAware();
    }

    /**
     * Nested configuration gated on the OAuth2 JOSE module being on the classpath, so {@link Jwt} is never
     * introspected without it.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Jwt.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.security.auditor", name = "claim")
    static class JwtClaimConfiguration {

        /**
         * Registers the JWT-claim-aware reactive auditor when a claim is configured.
         *
         * @param  properties the bound auditor configuration.
         * @return            a {@link JwtClaimReactiveAuditorAware} reading the configured claim.
         */
        @Bean
        ReactiveAuditorAware<String>
            jwtClaimReactiveAuditorAware(final SpringSecurityAuditorAwareProperties properties) {

            final String claim = properties.claim();

            if (claim == null || claim.isBlank()) {

                throw new IllegalStateException("ultima-nexus.security.auditor.claim is required but was blank");
            }
            return new JwtClaimReactiveAuditorAware(claim);
        }
    }
}
