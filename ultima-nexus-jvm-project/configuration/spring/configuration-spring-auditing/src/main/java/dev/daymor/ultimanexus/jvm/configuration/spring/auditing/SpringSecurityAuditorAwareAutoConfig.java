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
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Spring Boot auto-configuration that registers a default
 * {@link AuditorAware AuditorAware&lt;String&gt;} backed by
 * Spring Security's {@code SecurityContextHolder}.
 *
 * <p>
 * Activation is conditional: the auto-configuration is applied only
 * when Spring Security's {@link Authentication} class is on the
 * classpath <b>and</b> the context does not already declare an
 * {@code AuditorAware} bean. Applications without Spring Security
 * see no default bean — the generated {@code @CreatedBy} /
 * {@code @LastModifiedBy} fields stay {@code null} until the
 * application supplies its own {@code AuditorAware}. This keeps
 * misconfigurations visible rather than hiding them behind a
 * placeholder value.
 * </p>
 *
 * <p>
 * Two variants are wired with mutually exclusive conditions:
 * </p>
 * <ul>
 * <li>{@link JwtClaimAuditorAware} — registered when the JWT support
 * module ({@link Jwt}) is on the classpath <b>and</b> a non-blank
 * {@code ultima-nexus.security.auditor.claim} property is supplied.
 * Reads the named claim from a JWT principal; falls back to
 * {@link Authentication#getName()} for non-JWT principals or when
 * the claim is absent.</li>
 * <li>{@link SpringSecurityAuditorAware} — registered otherwise.
 * Returns {@code Authentication.getName()}, which itself defaults
 * to the {@code sub} claim for JWT principals.</li>
 * </ul>
 *
 * <p>
 * The claim-name override changes only the <i>value</i> written to
 * the audit columns, not the wiring path: the auto-config picks one
 * of the two variants at startup based on the property. Switching
 * claims at runtime requires a context refresh.
 * </p>
 *
 * <p>
 * The module has no dependency on any store: JPA, Spring Data JDBC and jOOQ read this one bean when they stamp an
 * auditable entity, and the reactive stores read the
 * {@link SpringSecurityReactiveAuditorAwareAutoConfig reactive twin}. It runs after the JPA auditing
 * auto-configuration, when that is present, so the bean appears in the context alongside the
 * {@code @EnableJpaAuditing} wiring.
 * </p>
 *
 * {@snippet :
 * // Wired automatically when spring-security-core is on the
 * // classpath. To override:
 * // @Bean
 * // AuditorAware<String> myAuditor() { ... }
 * //
 * // To select a JWT claim other than `sub`:
 * // application.yaml:
 * //   ultima-nexus:
 * //     security:
 * //       auditor:
 * //         claim: email
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringSecurityAuditorAware
 * @see    JwtClaimAuditorAware
 * @see    SpringSecurityReactiveAuditorAwareAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.jpa.auditing.JpaAuditingAutoConfig")
@ConditionalOnClass(Authentication.class)
@ConditionalOnMissingBean(AuditorAware.class)
@EnableConfigurationProperties(SpringSecurityAuditorAwareProperties.class)
public class SpringSecurityAuditorAwareAutoConfig {

    /**
     * Registers the default Spring-Security-backed auditor when no
     * higher-precedence {@link AuditorAware} bean has been
     * registered (in particular, the
     * {@link JwtClaimConfiguration#jwtClaimAuditorAware
     * JWT-claim variant} when both the {@link Jwt} class is on the
     * classpath and {@code ultima-nexus.security.auditor.claim} is
     * set).
     *
     * @return a {@link SpringSecurityAuditorAware} instance
     */
    @Bean
    @ConditionalOnMissingBean(AuditorAware.class)
    AuditorAware<String> springSecurityAuditorAware() {

        return new SpringSecurityAuditorAware();
    }

    /**
     * Nested configuration gated on the OAuth2 JOSE module being on
     * the classpath. Gating the class — rather than the bean method
     * — avoids a benign-but-noisy
     * {@code MergedAnnotation} introspection warning that fires
     * when {@link Jwt} is referenced from a bean method signature
     * but is absent from the runtime classpath.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Jwt.class)
    @ConditionalOnProperty(prefix = "ultima-nexus.security.auditor", name = "claim")
    static class JwtClaimConfiguration {

        /**
         * Registers the JWT-claim-aware auditor when the OAuth2
         * JOSE module is on the classpath and a non-blank claim is
         * configured.
         *
         * @param  properties the bound auditor configuration
         * @return            a {@link JwtClaimAuditorAware} reading
         *                    the configured claim
         */
        @Bean
        AuditorAware<String> jwtClaimAuditorAware(final SpringSecurityAuditorAwareProperties properties) {

            final String claim = properties.claim();

            if (claim == null || claim.isBlank()) {

                throw new IllegalStateException("ultima-nexus.security.auditor.claim is required but was blank");
            }
            return new JwtClaimAuditorAware(claim);
        }
    }
}
