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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security;

import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.EntitySecurityRulesApplier;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Functional-test {@link TestConfiguration} that registers a
 * {@link SecurityFilterChain} consulting the
 * {@link HeaderRolePrincipalFilter} for the active principal.
 *
 * <p>
 * It lets role-gated endpoints — the route rules {@code @Secured}
 * contributes, and the {@code @PreAuthorize} it emits, which the
 * framework's method-security auto-configuration evaluates in every
 * application — be exercised over a real Tomcat server through
 * {@code RestTestClient} without configuring an HTTP-level auth
 * mechanism. Each test sets the {@code X-Test-Role} request header
 * to switch principals between scenarios; absence of the header
 * routes the request to the chain's
 * {@code anyRequest().authenticated()} rule and yields HTTP 401.
 * </p>
 *
 * <p>
 * This {@code @TestConfiguration} overrides the framework's
 * {@code SecurityFilterChainAutoConfig} by supplying its own
 * {@link SecurityFilterChain} bean — the framework's auto-config
 * backs off via
 * {@code @ConditionalOnMissingBean(SecurityFilterChain.class)} the
 * moment any test-supplied chain registers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestConfiguration
public class HeaderRoleSecurityTestConfig {

    /**
     * Registers the header-driven principal filter <em>only</em>
     * as a bean for the security chain to consume — it is NOT
     * registered as a global servlet filter (otherwise it would
     * run twice and reset {@code SecurityContextHolder} on the
     * second pass).
     *
     * @param  filter the header-driven principal filter
     * @return        the registration bean disabling auto-registration
     */
    @Bean
    FilterRegistrationBean<HeaderRolePrincipalFilter>
        headerRolePrincipalFilterRegistration(final HeaderRolePrincipalFilter filter) {

        final FilterRegistrationBean<HeaderRolePrincipalFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    /**
     * Registers the header-driven principal filter as a Spring
     * bean (separate from the registration bean above) so the
     * {@link SecurityFilterChain} below can consume it.
     *
     * @return the filter bean
     */
    @Bean
    HeaderRolePrincipalFilter headerRolePrincipalFilter() {

        return new HeaderRolePrincipalFilter();
    }

    /**
     * Registers a {@link SecurityFilterChain} that places the
     * test-only header filter before
     * {@link UsernamePasswordAuthenticationFilter}, composes the
     * framework's per-entity URL rules via
     * {@link EntitySecurityRulesApplier}, requires every other
     * request to be authenticated, and surfaces unauthenticated
     * requests as HTTP 401.
     *
     * @param  http              the Spring Security DSL builder
     * @param  filter            the header-driven principal filter
     * @param  webPathProperties the framework's web path settings, which supply the API prefix the
     *                           chain matches on
     * @param  contributions     every per-entity security contribution
     *                           collected at startup; the chain applies
     *                           one matcher per (entity, HTTP verb)
     *                           pair before falling back to
     *                           {@code anyRequest().authenticated()}.
     * @return                   the configured chain
     * @throws Exception         propagated from Spring Security DSL
     *                           {@code build()}; never caught here
     */
    @Bean
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings("THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION")
    SecurityFilterChain testSecurityFilterChain(
        final HttpSecurity http, final HeaderRolePrincipalFilter filter, final WebPathProperties webPathProperties,
        final List<EntitySecurityContribution> contributions)
        throws Exception {

        http.csrf(AbstractHttpConfigurer::disable);
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.addFilterBefore(filter, AuthorizationFilter.class);
        final String apiPrefix = webPathProperties.resolvedApiPrefix();
        http.authorizeHttpRequests(reg -> {

            reg.requestMatchers("/error").permitAll();
            EntitySecurityRulesApplier.apply(reg, contributions, apiPrefix);
            reg.anyRequest().authenticated();
        });
        http.exceptionHandling(
            handling -> handling.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }
}
