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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.CsrfPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.FrameOptionsPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.HstsProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Spring Boot auto-configuration that registers an opt-in
 * {@link SecurityFilterChain} with the framework's hardened
 * defaults: stateless session policy, HSTS, {@code X-Frame-Options:
 * DENY}, a strict {@code Content-Security-Policy}, and CSRF
 * protection wherever the chain keeps a session (see {@link CsrfPolicy}),
 * never asked of a request presenting an {@code Authorization} header.
 *
 * <p>
 * Activation is conditional: the auto-configuration runs when Spring
 * Security's {@code spring-security-config} module is on the
 * classpath ({@link HttpSecurity}), no application-supplied
 * {@link SecurityFilterChain} is already registered, and the runtime
 * toggle {@code ultima-nexus.security.filter-chain.enabled} is not
 * set to {@code false} — it is <em>on by default</em>, so a chain
 * arrives with the module rather than needing to be asked for. An
 * application that wants no chain sets the toggle to {@code false}
 * or supplies its own {@link SecurityFilterChain}.
 * </p>
 *
 * <p>
 * An application that wants no HTTP enforcement, for development or a
 * functional test, sets
 * {@code ultima-nexus.security.filter-chain.mode=permit-all}: the chain
 * stays (CSRF and header policies apply as configured) but ends with
 * {@code anyRequest().permitAll()} and skips the entities' rules. The
 * data-layer security beans are unaffected, and the mode is refused under
 * a {@code prod} or {@code production} profile.
 * </p>
 *
 * <p>
 * The consequence is worth stating plainly, because it is
 * application-wide rather than per-entity: the chain ends with
 * {@code anyRequest().authenticated()}, so enabling it makes
 * <em>every</em> endpoint require a credential — including those of
 * entities that declare no roles at all, and the actuator and OpenAPI
 * endpoints. Tests that drive an unsecured entity in such an
 * application still have to authenticate. A deliberately public
 * surface sets
 * {@code ultima-nexus.security.filter-chain.permit-unmatched-exchanges=true},
 * which is the one way to reach the {@code permitAll} catch-all — it is
 * never inferred from an application not having annotated an entity
 * yet.
 * </p>
 *
 * <p>
 * The generated chain authorises every request via
 * {@code anyRequest().authenticated()} and otherwise leans on the
 * application's {@code AuthenticationManager} / authentication
 * providers (e.g. a JWT resource-server config) to actually
 * validate the principal. The framework does not register the
 * authentication side — that remains the application's
 * responsibility because it is the highest-stakes security
 * decision and must be made consciously.
 * </p>
 *
 * <p>
 * Applications that need finer-grained URL authorisation or extra
 * filter wiring can either (a) override the bean by declaring their
 * own {@link SecurityFilterChain}, or (b) leave this bean in place
 * and register an additional {@link SecurityFilterChain} bean with
 * a higher precedence and a {@code securityMatcher(...)} narrowing
 * it to the URLs they want to specialise.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties — opt in to the hardened defaults
 * ultima-nexus.security.filter-chain.enabled = true
 *
 * # Optional overrides (defaults shown):
 * ultima-nexus.security.filter-chain.csrf                    = AUTO
 * ultima-nexus.security.filter-chain.frame-options           = DENY
 * ultima-nexus.security.filter-chain.content-security-policy = "default-src 'self'"
 * ultima-nexus.security.filter-chain.hsts.enabled            = true
 * ultima-nexus.security.filter-chain.hsts.max-age-seconds    = 31536000
 * ultima-nexus.security.filter-chain.hsts.include-subdomains = true
 * ultima-nexus.security.filter-chain.hsts.preload            = false
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = FederatedLoginConfig.class)
@EnableConfigurationProperties({
    SecurityFilterChainProperties.class, WebPathProperties.class
})
@ConditionalOnClass(HttpSecurity.class)
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnProperty(
    prefix = "ultima-nexus.security.filter-chain",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableWebSecurity
@Import({
    JwtResourceServerConfig.class, PermitAllModeConfig.class
})
public class SecurityFilterChainAutoConfig {

    /**
     * Groups what the chain is assembled from into one value.
     *
     * <p>
     * A record is not a bean Spring can autowire, so the components are
     * resolved here — where each one is an ordinary injected argument — and
     * handed to the chain as a single parameter. That keeps the chain's own
     * signature at a size the next collaborator does not push past the
     * parameter ceiling.
     * </p>
     *
     * @param  entityContributions the per-entity route authorisation
     *                             contributions collected at startup.
     * @param  publicEndpoints     the routes contributed as reachable without
     *                             authentication.
     * @param  roleGates           the role requirements contributed for
     *                             hand-written routes.
     * @param  customizers         extra customizer beans applied before the
     *                             chain is built.
     * @param  interactiveLogin    the declaration, when present, that
     *                             something on the chain performs a
     *                             browser-redirect sign-in.
     * @param  csrfExemptions      the routes declared to carry their own
     *                             proof, not asked for the anti-forgery
     *                             token.
     * @return                     the grouped collaborators.
     */
    @Bean
    @ConditionalOnMissingBean
    public ChainCollaborators<HttpSecurityCustomizer> chainCollaborators(
        final List<EntitySecurityContribution> entityContributions,
        final List<PublicEndpointContribution> publicEndpoints, final List<RoleGatedEndpointContribution> roleGates,
        final ObjectProvider<HttpSecurityCustomizer> customizers,
        final ObjectProvider<InteractiveLoginRequirement> interactiveLogin, final List<CsrfExemption> csrfExemptions) {

        return new ChainCollaborators<>(entityContributions, publicEndpoints, roleGates, customizers, interactiveLogin,
            csrfExemptions);
    }

    /**
     * Registers the framework's opt-in {@link SecurityFilterChain}.
     *
     * <p>
     * Spring Security's DSL {@code HttpSecurity#build()} declares
     * {@code throws Exception} (its internal filter assembly may
     * surface arbitrary checked exceptions from configurer chains).
     * The framework's analyser stack normally forbids
     * {@code throws Exception}; the suppressions below are scoped
     * to this single method and are the documented mechanism for
     * the unavoidable vendor-API boundary.
     * </p>
     *
     * @param  http              The Spring Security DSL builder.
     * @param  properties        The bound configuration properties.
     * @param  webPathProperties The resolved web-path properties
     *                           supplying the API prefix the REST
     *                           controllers are mounted under; the
     *                           per-entity matchers are prefixed with
     *                           it so they align with the
     *                           filter-visible request path.
     * @param  collaborators     The route contributions, customizers and
     *                           interactive-login declaration the chain is
     *                           assembled from. Each entity contribution
     *                           carries the base path + role matrix for a
     *                           single {@code @Secured} entity; the chain
     *                           installs one {@code requestMatchers(...)}
     *                           rule per (entity, HTTP verb) pair, public
     *                           routes first so an open route out-ranks both
     *                           a broader entity matcher and the catch-all,
     *                           and the customizers — for example the JWT
     *                           resource-server wiring contributed by
     *                           {@link JwtResourceServerConfig} — before the
     *                           catch-all is registered.
     * @param  permitAllMode     Whether the chain permits every request
     *                           ({@code mode=permit-all}); resolved once, and
     *                           refused under a production profile.
     * @return                   The hardened filter chain.
     * @throws Exception         Propagated from Spring Security
     *                           DSL {@code build()}; never
     *                           caught here.
     */
    @Bean
    @ConditionalOnMissingBean
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    public SecurityFilterChain ultimaNexusSecurityFilterChain(
        final HttpSecurity http, final SecurityFilterChainProperties properties,
        final WebPathProperties webPathProperties, final ChainCollaborators<HttpSecurityCustomizer> collaborators,
        final PermitAllMode permitAllMode)
        throws Exception {

        final boolean permitAll = permitAllMode.permitAll();
        final String apiPrefix = webPathProperties.resolvedApiPrefix();
        final InteractiveLoginRequirement interactive = collaborators.interactiveLoginOrNull();

        // A redirect-based sign-in cannot be stateless: it has to remember, across the round trip to
        // the provider and back, which authorization request it issued. STATELESS silently drops
        // that, and the callback then fails with "authorization_request_not_found".
        if (interactive == null) {

            http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        } else {

            http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
        }

        // Customizers run BEFORE the catch-all rule. Spring Security rejects any `requestMatchers`
        // registered after `anyRequest`, so a customizer that opens a path — the documented way to
        // extend this chain, and what a sign-in endpoint needs, since it cannot require the token
        // it issues — would otherwise fail the context with "Can't configure requestMatchers after
        // anyRequest".
        for (final HttpSecurityCustomizer customizer: collaborators.orderedCustomizers()) {

            customizer.customize(http);
        }

        // Decided after the customizers, so a customizer's own CSRF settings — an exemption for a
        // frontend carrying its own token — survive when the chain protects, and cannot switch the
        // filter back on when it does not.
        configureCsrf(http, properties.csrf(), interactive, collaborators.csrfExemptPatterns());
        http.authorizeHttpRequests(reg -> {

            if (permitAll) {

                reg.anyRequest().permitAll();

                return;
            }
            EntitySecurityRulesApplier.permitRenderingDispatches(reg);
            EntitySecurityRulesApplier.applyRoleGates(reg, collaborators.roleGates(), apiPrefix);
            EntitySecurityRulesApplier.applyPublicEndpoints(reg, collaborators.publicEndpoints(), apiPrefix);
            EntitySecurityRulesApplier.apply(reg, collaborators.entityContributions(), apiPrefix);
            EntitySecurityRulesApplier.applyUnmatchedRule(reg, properties);
        });

        // A browser sent 401 shows an error page instead of the provider's sign-in form, so an
        // interactive flow redirects. An API keeps 401, with the framework's problem body: redirecting a machine client
        // to HTML
        // turns a clear "authenticate" into a 200 the caller cannot parse.
        final ProblemResponses problems = new ProblemResponses();

        if (interactive == null) {

            http.exceptionHandling(
                handling -> handling.authenticationEntryPoint(problems).accessDeniedHandler(problems));
        } else {

            http.exceptionHandling(handling -> {

                InteractiveLoginEntryPoints.applyServlet(handling, interactive.loginPath());
                handling.accessDeniedHandler(problems);
            });
        }
        http.headers(headers -> configureHeaders(headers, properties));
        return http.build();
    }

    /**
     * Protects state-changing requests carried by the session with the
     * anti-forgery token, or switches the protection off.
     *
     * @param http        The Spring Security DSL builder.
     * @param policy      The configured policy.
     * @param interactive The interactive sign-in the chain carries, or
     *                    {@code null} when it keeps no session.
     * @param exempted    The routes declared to carry their own proof.
     */
    private static void configureCsrf(
        final HttpSecurity http, final CsrfPolicy policy, final @Nullable InteractiveLoginRequirement interactive,
        final String... exempted) {

        if (!CsrfProtection.applies(policy, interactive)) {

            http.csrf(AbstractHttpConfigurer::disable);

            return;
        }
        http.csrf(csrf -> {

            // A request presenting an Authorization header carries its own credential, which a
            // cross-site page cannot forge, so the protection leaves it alone.
            csrf.ignoringRequestMatchers(new RequestHeaderRequestMatcher(HttpHeaders.AUTHORIZATION));

            if (exempted.length > 0) {

                csrf.ignoringRequestMatchers(exempted);
            }
        });
    }

    private static void configureHeaders(
        final HeadersConfigurer<HttpSecurity> headers, final SecurityFilterChainProperties properties) {

        headers.frameOptions(frameOptionsCustomizer(properties.frameOptions()));

        final String csp = properties.contentSecurityPolicy();

        if (csp != null && !csp.isBlank()) {

            headers.contentSecurityPolicy(policy -> policy.policyDirectives(csp));
        }

        final HstsProperties hsts = properties.hsts();

        if (hsts != null && hsts.enabled()) {

            headers.httpStrictTransportSecurity(hstsConfig -> hstsConfig.includeSubDomains(hsts.includeSubdomains())
                .maxAgeInSeconds(hsts.maxAgeSeconds())
                .preload(hsts.preload()));
        } else {

            headers.httpStrictTransportSecurity(HeadersConfigurer.HstsConfig::disable);
        }
    }

    private static Customizer<HeadersConfigurer<HttpSecurity>.FrameOptionsConfig> frameOptionsCustomizer(
        final FrameOptionsPolicy policy) {

        return switch (policy) {

            case DISABLED -> HeadersConfigurer.FrameOptionsConfig::disable;
            case SAMEORIGIN -> HeadersConfigurer.FrameOptionsConfig::sameOrigin;
            case DENY -> HeadersConfigurer.FrameOptionsConfig::deny;
        };
    }
}
