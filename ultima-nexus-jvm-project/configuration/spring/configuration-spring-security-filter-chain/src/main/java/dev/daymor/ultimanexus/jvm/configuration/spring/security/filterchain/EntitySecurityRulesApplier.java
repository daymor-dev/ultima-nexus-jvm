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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.util.pattern.PathPatternParser;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

/**
 * Applies the URL-based authorisation rules collected from
 * {@link EntitySecurityContribution} beans onto a Spring Security
 * {@link AuthorizeHttpRequestsConfigurer.AuthorizationManagerRequestMatcherRegistry}.
 *
 * <p>
 * The framework's {@code SecurityFilterChainAutoConfig} uses this
 * helper to install one {@code requestMatchers(verb, apiPrefix +
 * basePath/**)} rule per (entity, HTTP verb) pair before its
 * {@code anyRequest().authenticated()} catch-all. Applications
 * (or tests) that supply their own
 * {@link org.springframework.security.web.SecurityFilterChain}
 * — and therefore back the framework's auto-config off — may call
 * this helper directly to compose the framework's per-entity rules
 * into their own chain, preserving the
 * {@code @Secured}-derived role matrix without re-implementing
 * the URL-matching logic.
 * </p>
 *
 * <p>
 * The {@code apiPrefix} MUST match the prefix the REST controllers are
 * mounted under ({@code ultima-nexus.web.api-prefix}, default
 * {@code /api}). The security filter runs at the servlet layer, ahead
 * of Spring MVC's handler-mapping prefix, so it sees the full incoming
 * path ({@code /api/notes/…}); the matcher must therefore carry the same
 * prefix or the per-entity rule silently fails to match and the request
 * falls through to the {@code authenticated()} catch-all — losing its
 * role gate. Passing the prefix here keeps the matcher aligned with the
 * live route.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * SecurityFilterChain mySecurityFilterChain(HttpSecurity http, List<EntitySecurityContribution> contributions)
 *     throws Exception {
 *
 *     http.authorizeHttpRequests(reg -> {
 *
 *         EntitySecurityRulesApplier.apply(reg, contributions, "/api");
 *         reg.anyRequest().authenticated();
 *     });
 *     // ... any additional rules
 *     return http.build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainAutoConfig
 * @since  0.9.0
 */
public final class EntitySecurityRulesApplier {

    private EntitySecurityRulesApplier() {

        // Not instantiable
    }

    /**
     * Installs one {@code requestMatchers(verb, apiPrefix + basePath + "/**")}
     * rule per (entity, HTTP verb) pair from each contribution's
     * resolved {@link SecurityContributionRules}.
     *
     * @param registry      the configurer registry to mutate.
     * @param contributions the per-entity contributions to apply;
     *                      iteration order determines rule order.
     * @param apiPrefix     the prefix the REST controllers are mounted
     *                      under, prepended to each matcher so it aligns
     *                      with the filter-visible request path; pass the
     *                      empty string when the API is mounted at the root.
     */
    public static void apply(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final List<EntitySecurityContribution> contributions, final String apiPrefix) {

        for (final EntitySecurityContribution contribution: ContributionOrder.mostSpecificFirst(contributions)) {

            applySingleEntityRules(registry, contribution, apiPrefix);
        }
    }

    /**
     * Installs the role requirements contributed for hand-written routes.
     *
     * <p>
     * Must run before {@link #applyPublicEndpoints} and {@link #apply}: matching
     * is in registration order, and a requirement has to out-rank both an
     * entity's broader matcher and a public route that names the same path (the
     * stricter declaration wins). A path is matched ignoring case and with or
     * without a trailing slash (the gate parser is deliberately lenient). It only adds: a route no requirement names is
     * decided exactly as before, and the chain's catch-all is unchanged.
     * </p>
     *
     * @param registry      The authorisation registry being configured.
     * @param contributions The role-gate contributions to install.
     * @param apiPrefix     The API prefix the controllers are mounted under;
     *                      pass the empty string when the API is mounted at the
     *                      root.
     */
    public static void applyRoleGates(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final List<RoleGatedEndpointContribution> contributions, final String apiPrefix) {

        final PathPatternParser parser = ResolvedRoleGate.parser();

        for (final ResolvedRoleGate gate: ResolvedRoleGate.resolveAll(contributions, apiPrefix)) {

            final String[] roles = gate.roles().toArray(String[]::new);
            final PathPatternRequestMatcher.Builder matchers = PathPatternRequestMatcher.withPathPatternParser(parser);

            for (final String pattern: gate.patterns()) {

                if (gate.methods().isEmpty()) {

                    registry.requestMatchers(matchers.matcher(pattern)).hasAnyRole(roles);
                }

                for (final HttpMethod method: gate.methods()) {

                    registry.requestMatchers(matchers.matcher(method, pattern)).hasAnyRole(roles);
                }
            }
        }
    }

    /**
     * Opens the contributed public routes.
     *
     * <p>
     * Spring Security matches in registration order, so this must run
     * before {@link #apply} and before the catch-all: a route opened here
     * has to out-rank both a broader entity matcher that would otherwise
     * cover it and {@code anyRequest()}. Registering a matcher after
     * {@code anyRequest()} is rejected outright.
     * </p>
     *
     * <p>
     * Each contribution's paths are resolved against its
     * {@link PublicEndpointContribution#root() root}: the API prefix by
     * default, the application root for a contribution declared with
     * {@link PublicEndpointContribution#atApplicationRoot(List)}.
     * </p>
     *
     * @param registry      The authorisation registry being configured.
     * @param contributions The public-route contributions to install.
     * @param apiPrefix     The API prefix the controllers are mounted
     *                      under, prepended to the matchers of every
     *                      contribution relative to it; pass the empty
     *                      string when the API is mounted at the root.
     */
    public static void applyPublicEndpoints(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final List<PublicEndpointContribution> contributions, final String apiPrefix) {

        for (final PublicEndpointContribution contribution: contributions) {

            final String prefix = contribution.root().prefix(apiPrefix);

            for (final String path: contribution.publicPaths()) {

                registry.requestMatchers(prefix + path).permitAll();
            }
        }
    }

    /**
     * Opens the error and forward dispatches that render a response the
     * original request was already authorized for.
     *
     * <p>
     * Spring Security authorizes every dispatch. An anonymous caller's error
     * dispatch would otherwise be denied, so a {@code 403} or {@code 404} the
     * chain or a handler sent would reach the client as {@code 401} instead.
     * </p>
     *
     * {@snippet :
     *
     * http.authorizeHttpRequests(registry -> EntitySecurityRulesApplier.permitRenderingDispatches(registry));
     * }
     *
     * @param registry The authorisation registry being configured.
     */
    public static void permitRenderingDispatches(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry) {

        registry.dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll();
    }

    /**
     * Decides what the chain does with a request no rule named.
     *
     * <p>
     * A chain that is switched on denies what it was not told about. Inferring
     * "open" from "no rules yet" made the safe state depend on whether an
     * entity happened to be annotated: an application that enabled the chain
     * before annotating anything was fully open — hand-written controllers
     * included — and adding the first {@code @Secured} entity, an unrelated
     * change, silently closed it. Opening a surface is something an application
     * says out loud.
     * </p>
     *
     * {@snippet :
     *
     * EntitySecurityRulesApplier.applyUnmatchedRule(registry, properties);
     * }
     *
     * @param registry   The authorisation registry being configured.
     * @param properties The chain's properties, whose
     *                   {@code permit-unmatched-exchanges} decides.
     */
    public static void applyUnmatchedRule(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final SecurityFilterChainProperties properties) {

        if (properties.permitUnmatchedExchanges()) {

            registry.anyRequest().permitAll();
        } else {

            registry.anyRequest().authenticated();
        }
    }

    private static void applySingleEntityRules(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final EntitySecurityContribution contribution, final String apiPrefix) {

        final SecurityContributionRules rules = contribution.rules();
        final String pattern = apiPrefix + contribution.basePath() + "/**";
        applyVerbRule(registry, HttpMethod.GET, pattern, rules.readRoles(), rules.requiresAuthentication());
        applyVerbRule(registry, HttpMethod.HEAD, pattern, rules.readRoles(), rules.requiresAuthentication());
        applyVerbRule(registry, HttpMethod.OPTIONS, pattern, rules.readRoles(), rules.requiresAuthentication());
        final List<String> alsoRequired = contribution.writeAlsoRequires();
        applyWriteRule(registry, HttpMethod.POST, pattern, rules, alsoRequired);
        applyWriteRule(registry, HttpMethod.PUT, pattern, rules, alsoRequired);
        applyWriteRule(registry, HttpMethod.PATCH, pattern, rules, alsoRequired);
        applyVerbRule(registry, HttpMethod.DELETE, pattern, rules.deleteRoles(), rules.requiresAuthentication());
    }

    private static void applyWriteRule(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final HttpMethod method, final String pattern, final SecurityContributionRules rules,
        final List<String> alsoRequired) {

        if (alsoRequired.isEmpty()) {

            applyVerbRule(registry, method, pattern, rules.writeRoles(), rules.requiresAuthentication());
            return;
        }

        final AuthorizationManager<RequestAuthorizationContext> writer;

        if (rules.writeRoles().isEmpty()) {

            writer = AuthenticatedAuthorizationManager.authenticated();
        } else {

            writer = AuthorityAuthorizationManager.hasAnyRole(rules.writeRoles().toArray(String[]::new));
        }
        registry.requestMatchers(method, pattern)
            .access(AuthorizationManagers.allOf(writer,
                AuthorityAuthorizationManager.hasAnyRole(alsoRequired.toArray(String[]::new))));
    }

    private static void applyVerbRule(
        final AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry,
        final HttpMethod method, final String pattern, final List<String> roles, final boolean requiresAuth) {

        if (roles.isEmpty()) {

            if (requiresAuth) {

                registry.requestMatchers(method, pattern).authenticated();
            }
            return;
        }
        registry.requestMatchers(method, pattern).hasAnyRole(roles.toArray(String[]::new));
    }
}
