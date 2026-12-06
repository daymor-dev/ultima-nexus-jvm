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
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.CsrfPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.WebPathProperties;

/**
 * Registers the framework's reactive {@link SecurityWebFilterChain} with
 * the same hardened defaults the servlet chain applies.
 *
 * <p>
 * The reactive peer of {@link SecurityFilterChainAutoConfig}. Spring
 * Security's two stacks are mutually exclusive — a servlet
 * {@code SecurityFilterChain} never runs under WebFlux — so each
 * auto-configuration is scoped to its own application type and only one
 * can ever apply. Both read the same
 * {@link SecurityFilterChainProperties}, so a property set once means the
 * same thing on either stack.
 * </p>
 *
 * <p>
 * Behaviour is deliberately identical to the servlet chain: stateless
 * session handling, the same header hardening, the same per-entity rules
 * from {@code @Secured}, the same contribution-aware catch-all, and the
 * same {@code 401} entry point.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties — the reactive chain reads the same keys
 * ultima-nexus.security.filter-chain.frame-options = SAMEORIGIN
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = ReactiveFederatedLoginConfig.class)
@EnableConfigurationProperties({
    SecurityFilterChainProperties.class, WebPathProperties.class
})
@ConditionalOnClass(ServerHttpSecurity.class)
@ConditionalOnWebApplication(type = Type.REACTIVE)
@Import({
    ReactiveJwtResourceServerConfig.class, PermitAllModeConfig.class
})
@ConditionalOnProperty(
    prefix = "ultima-nexus.security.filter-chain",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableWebFluxSecurity
public class ReactiveSecurityFilterChainAutoConfig {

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
    public ChainCollaborators<ServerHttpSecurityCustomizer> reactiveChainCollaborators(
        final List<EntitySecurityContribution> entityContributions,
        final List<PublicEndpointContribution> publicEndpoints, final List<RoleGatedEndpointContribution> roleGates,
        final ObjectProvider<ServerHttpSecurityCustomizer> customizers,
        final ObjectProvider<InteractiveLoginRequirement> interactiveLogin, final List<CsrfExemption> csrfExemptions) {

        return new ChainCollaborators<>(entityContributions, publicEndpoints, roleGates, customizers, interactiveLogin,
            csrfExemptions);
    }

    /**
     * Registers the framework's reactive filter chain.
     *
     * @param  http                    The reactive Spring Security DSL builder.
     * @param  properties              The bound configuration properties.
     * @param  webPathProperties       The resolved web-path properties supplying
     *                                 the API prefix the routes are mounted
     *                                 under.
     * @param  collaborators           The route contributions, customizers and
     *                                 interactive-login declaration the chain is
     *                                 assembled from.
     * @param  corsConfigurationSource The resolved cross-origin policy, when
     *                                 one is configured; the chain consults it so a
     *                                 credential-less preflight is answered instead
     *                                 of rejected.
     * @param  permitAllMode           Whether the chain permits every exchange
     *                                 ({@code mode=permit-all}); refused under a
     *                                 production profile.
     * @return                         The hardened reactive filter chain.
     */
    @Bean
    @ConditionalOnMissingBean
    public SecurityWebFilterChain ultimaNexusReactiveSecurityFilterChain(
        final ServerHttpSecurity http, final SecurityFilterChainProperties properties,
        final WebPathProperties webPathProperties, final ChainCollaborators<ServerHttpSecurityCustomizer> collaborators,
        final ObjectProvider<CorsConfigurationSource> corsConfigurationSource, final PermitAllMode permitAllMode) {

        final boolean permitAll = permitAllMode.permitAll();
        final String apiPrefix = webPathProperties.resolvedApiPrefix();
        final InteractiveLoginRequirement interactive = collaborators.interactiveLoginOrNull();

        // The no-op repository is right for bearer tokens and fatal for a redirect-based sign-in,
        // which has to remember its authorization request across the round trip to the provider.
        // Left at the WebFlux default — the web session — when an interactive flow is present.
        if (interactive == null) {

            http.securityContextRepository(NoOpServerSecurityContextRepository.getInstance());
        }

        // Without this the chain answers a cross-origin preflight with 401: CorsWebFilter adds the
        // headers, but `anyExchange().authenticated()` rejects the credential-less OPTIONS first, and
        // the browser reports a CORS failure on a policy that is configured correctly.
        final CorsConfigurationSource corsSource = corsConfigurationSource.getIfAvailable();

        if (corsSource != null) {

            http.cors(cors -> cors.configurationSource(corsSource));
        } else {

            http.cors(ServerHttpSecurity.CorsSpec::disable);
        }

        for (final ServerHttpSecurityCustomizer customizer: collaborators.orderedCustomizers()) {

            customizer.customize(http);
        }

        // See the servlet peer: decided after the customizers. Naming the matcher also stops the
        // resource server from substituting its own, which would exempt any request whose token it
        // can read — a cookie included.
        configureCsrf(http, properties.csrf(), interactive, collaborators.csrfExemptPatterns());
        http.authorizeExchange(spec -> {

            if (permitAll) {

                spec.anyExchange().permitAll();

                return;
            }
            ReactiveEntitySecurityRulesApplier.applyAll(spec, collaborators, apiPrefix, properties);
        });

        // A browser sent 401 shows an error instead of the provider's form; an API keeps 401 so a
        // machine client is told to authenticate rather than handed HTML.
        ReactiveProblemResponses.install(http, interactive);
        http.headers(headers -> ReactiveChainHeaders.configure(headers, properties));
        return http.build();
    }

    /**
     * Protects state-changing requests carried by the web session with the
     * anti-forgery token, or switches the protection off.
     *
     * @param http        The reactive Spring Security DSL builder.
     * @param policy      The configured policy.
     * @param interactive The interactive sign-in the chain carries, or
     *                    {@code null} when it keeps no session.
     * @param exempted    The routes declared to carry their own proof.
     */
    private static void configureCsrf(
        final ServerHttpSecurity http, final CsrfPolicy policy, final @Nullable InteractiveLoginRequirement interactive,
        final String... exempted) {

        if (CsrfProtection.applies(policy, interactive)) {

            http.csrf(csrf -> csrf.requireCsrfProtectionMatcher(CsrfProtection.reactiveProtected(exempted)));
        } else {

            http.csrf(ServerHttpSecurity.CsrfSpec::disable);
        }
    }
}
