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

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthenticatedReactiveAuthorizationManager;
import org.springframework.security.authorization.AuthorityReactiveAuthorizationManager;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.web.server.ServerHttpSecurity.AuthorizeExchangeSpec;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContributionRules;

/**
 * Installs the per-entity authorisation rules on a reactive
 * {@code SecurityWebFilterChain}.
 *
 * <p>
 * The reactive peer of {@link EntitySecurityRulesApplier}. Spring
 * Security's servlet and reactive stacks share no configuration types —
 * {@code ServerHttpSecurity} and {@code HttpSecurity} are unrelated — so
 * the two appliers cannot share code, only the contribution contract they
 * both read. Keeping the verb-to-role mapping identical between them is
 * what makes {@code @Secured} mean the same thing on either stack.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * SecurityWebFilterChain chain(ServerHttpSecurity http, List<EntitySecurityContribution> contributions) {
 *
 *     return http.authorizeExchange(exchange -> {
 *
 *         ReactiveEntitySecurityRulesApplier.apply(exchange, contributions, "/api");
 *         exchange.anyExchange().authenticated();
 *     }).build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySecurityRulesApplier
 * @since  0.9.0
 */
public final class ReactiveEntitySecurityRulesApplier {

    private ReactiveEntitySecurityRulesApplier() {

        // Not instantiable
    }

    /**
     * Installs the role gates, the public endpoints, the entities' rules and the catch-all, in that order.
     *
     * @param spec          The authorisation spec being configured.
     * @param collaborators The contributions the chain is assembled from: the role requirements of hand-written
     *                      routes, the public routes and the per-entity role matrices.
     * @param apiPrefix     The prefix the REST controllers are mounted under.
     * @param properties    The chain's properties, whose {@code permit-unmatched-exchanges} decides the catch-all.
     *                      "No rules declared yet" is not a statement that the surface is public.
     */
    public static void applyAll(
        final AuthorizeExchangeSpec spec, final ChainCollaborators<?> collaborators, final String apiPrefix,
        final SecurityFilterChainProperties properties) {

        applyRoleGates(spec, collaborators.roleGates(), apiPrefix);
        applyPublicEndpoints(spec, collaborators.publicEndpoints(), apiPrefix);
        apply(spec, collaborators.entityContributions(), apiPrefix);

        if (properties.permitUnmatchedExchanges()) {

            spec.anyExchange().permitAll();
        } else {

            spec.anyExchange().authenticated();
        }
    }

    /**
     * Installs one {@code pathMatchers(verb, apiPrefix + basePath + "/**")}
     * rule per (entity, HTTP verb) pair.
     *
     * @param spec          The authorisation spec being configured.
     * @param contributions The per-entity contributions to install.
     * @param apiPrefix     The API prefix the controllers are mounted
     *                      under, prepended to each matcher so it aligns
     *                      with the filter-visible request path; pass the
     *                      empty string when the API is mounted at the root.
     */
    public static void apply(
        final AuthorizeExchangeSpec spec, final List<EntitySecurityContribution> contributions,
        final String apiPrefix) {

        for (final EntitySecurityContribution contribution: ContributionOrder.mostSpecificFirst(contributions)) {

            applySingleEntityRules(spec, contribution, apiPrefix);
        }
    }

    /**
     * Installs the role requirements contributed for hand-written routes.
     *
     * <p>
     * Must run before {@link #applyPublicEndpoints} and {@link #apply}: matching is in registration order, and a
     * requirement has to out-rank both an entity's broader matcher and a public route naming the same path. It only
     * adds: a route no requirement names is decided exactly as before. A path is matched ignoring case and with or
     * without a trailing slash (the gate parser is deliberately lenient).
     * </p>
     *
     * @param spec          The authorisation spec being configured.
     * @param contributions The role-gate contributions to install.
     * @param apiPrefix     The API prefix the controllers are mounted under.
     */
    public static void applyRoleGates(
        final AuthorizeExchangeSpec spec, final List<RoleGatedEndpointContribution> contributions,
        final String apiPrefix) {

        final PathPatternParser parser = ResolvedRoleGate.parser();

        for (final ResolvedRoleGate gate: ResolvedRoleGate.resolveAll(contributions, apiPrefix)) {

            final String[] roles = gate.roles().toArray(String[]::new);

            for (final String text: gate.patterns()) {

                final PathPattern pattern = parser.parse(text);

                if (gate.methods().isEmpty()) {

                    spec.matchers(matcher(pattern, null)).hasAnyRole(roles);
                }

                for (final HttpMethod method: gate.methods()) {

                    spec.matchers(matcher(pattern, method)).hasAnyRole(roles);
                }
            }
        }
    }

    private static ServerWebExchangeMatcher matcher(final PathPattern pattern, final @Nullable HttpMethod method) {

        if (method == null) {

            return new PathPatternParserServerWebExchangeMatcher(pattern);
        }
        return new PathPatternParserServerWebExchangeMatcher(pattern, method);
    }

    /**
     * Opens the contributed public routes.
     *
     * <p>
     * Must run before {@link #apply} and before {@code anyExchange()}:
     * matching is in registration order, so an opened route has to
     * out-rank both a broader entity matcher and the catch-all.
     * </p>
     *
     * <p>
     * Each contribution's paths are resolved against its
     * {@link PublicEndpointContribution#root() root}: the API prefix by
     * default, the application root for a contribution declared with
     * {@link PublicEndpointContribution#atApplicationRoot(List)}.
     * </p>
     *
     * @param spec          The authorisation spec being configured.
     * @param contributions The public-route contributions to install.
     * @param apiPrefix     The API prefix the controllers are mounted under,
     *                      prepended to the matchers of every contribution
     *                      relative to it.
     */
    public static void applyPublicEndpoints(
        final AuthorizeExchangeSpec spec, final List<PublicEndpointContribution> contributions,
        final String apiPrefix) {

        for (final PublicEndpointContribution contribution: contributions) {

            final String prefix = contribution.root().prefix(apiPrefix);

            for (final String path: contribution.publicPaths()) {

                spec.pathMatchers(prefix + path).permitAll();
            }
        }
    }

    private static void applySingleEntityRules(
        final AuthorizeExchangeSpec spec, final EntitySecurityContribution contribution, final String apiPrefix) {

        final SecurityContributionRules rules = contribution.rules();
        final String pattern = apiPrefix + contribution.basePath() + "/**";
        applyVerbRule(spec, HttpMethod.GET, pattern, rules.readRoles(), rules.requiresAuthentication());
        applyVerbRule(spec, HttpMethod.HEAD, pattern, rules.readRoles(), rules.requiresAuthentication());
        applyVerbRule(spec, HttpMethod.OPTIONS, pattern, rules.readRoles(), rules.requiresAuthentication());
        final List<String> alsoRequired = contribution.writeAlsoRequires();
        applyWriteRule(spec, HttpMethod.POST, pattern, rules, alsoRequired);
        applyWriteRule(spec, HttpMethod.PUT, pattern, rules, alsoRequired);
        applyWriteRule(spec, HttpMethod.PATCH, pattern, rules, alsoRequired);
        applyVerbRule(spec, HttpMethod.DELETE, pattern, rules.deleteRoles(), rules.requiresAuthentication());
    }

    private static void applyWriteRule(
        final AuthorizeExchangeSpec spec, final HttpMethod method, final String pattern,
        final SecurityContributionRules rules, final List<String> alsoRequired) {

        if (alsoRequired.isEmpty()) {

            applyVerbRule(spec, method, pattern, rules.writeRoles(), rules.requiresAuthentication());
            return;
        }

        final ReactiveAuthorizationManager<AuthorizationContext> writer;

        if (rules.writeRoles().isEmpty()) {

            writer = AuthenticatedReactiveAuthorizationManager.authenticated();
        } else {

            writer = AuthorityReactiveAuthorizationManager.hasAnyRole(rules.writeRoles().toArray(String[]::new));
        }
        spec.pathMatchers(method, pattern)
            .access(new AllOfReactiveAuthorizationManager(List.of(writer,
                AuthorityReactiveAuthorizationManager.hasAnyRole(alsoRequired.toArray(String[]::new)))));
    }

    private static void applyVerbRule(
        final AuthorizeExchangeSpec spec, final HttpMethod method, final String pattern, final List<String> roles,
        final boolean requiresAuth) {

        if (roles.isEmpty()) {

            if (requiresAuth) {

                spec.pathMatchers(method, pattern).authenticated();
            }
            return;
        }
        spec.pathMatchers(method, pattern).hasAnyRole(roles.toArray(String[]::new));
    }
}
