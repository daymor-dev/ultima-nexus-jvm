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

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.Authentication;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;

/**
 * Refuses to start an application whose entities declare authorisation
 * rules that nothing will enforce.
 *
 * <p>
 * A {@code @Secured} entity contributes an
 * {@link EntitySecurityContribution} carrying its role matrix, and
 * {@link SecurityFilterChainAutoConfig} turns those into the filter chain
 * that applies them — but only when
 * {@code ultima-nexus.security.filter-chain.enabled} is set. An
 * application that adds {@code @Secured} and nothing else therefore
 * generates {@code @PreAuthorize} annotations that are never evaluated,
 * and serves every endpoint unauthenticated.
 * </p>
 *
 * <p>
 * That failure is silent in the worst way: the generated functional tests
 * authenticate on every request, so they pass whether or not
 * authentication is required. The application looks secured, tests green,
 * and is open. This turns it into a startup failure naming the property,
 * which is the only signal that arrives before deployment.
 * </p>
 *
 * <p>
 * The check is skipped when a {@link org.springframework.security.web.SecurityFilterChain} bean is present
 * from any source, so an application supplying its own chain — the
 * documented way to opt out of the framework's — is unaffected.
 * </p>
 *
 * <p>
 * A second check covers the same class of silent failure one layer down.
 * An application that registers a {@code JwtDecoder} has declared it
 * authenticates bearer tokens, but the decoder's own module supplies only
 * the JWT types — the filter that reads the {@code Authorization} header
 * ships separately. With the decoder present and that filter absent the
 * chain never inspects a token: every request arrives unauthenticated and
 * a perfectly valid token yields 401 with nothing in the logs. Both the
 * decoder and the filter are looked up by name, because each lives in a
 * module that is optional here and a direct reference would stop this
 * guard from loading in precisely the case it reports.
 * </p>
 *
 * {@snippet :
 * // Enabling the framework's chain satisfies the guard:
 * // ultima-nexus.security.filter-chain.enabled = true
 * }
 *
 * @author Malcolm Rozé
 * @see    SecurityFilterChainAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = SecurityFilterChainAutoConfig.class)
@ConditionalOnClass(Authentication.class)
public class UnenforcedSecurityGuard {

    /**
     * Registers the startup check.
     *
     * <p>
     * An {@link InitializingBean} rather than a condition, because the
     * question is whether a chain bean exists <em>after</em> every
     * auto-configuration has run — which no bean condition can ask
     * without depending on configuration order.
     * </p>
     *
     * @param  contributions the entities' contributed role matrices.
     * @param  beanFactory   the bean factory, asked by name whether a JWT
     *                       decoder is registered; a decoder's presence is
     *                       what makes a missing bearer-token filter a
     *                       misconfiguration rather than a deliberate
     *                       choice.
     * @return               the startup check.
     */
    @Bean
    @ConditionalOnMissingBean
    public EnforcementCheck unenforcedSecurityGuard(
        final List<EntitySecurityContribution> contributions, final ConfigurableListableBeanFactory beanFactory) {

        return new EnforcementCheck(contributions, beanFactory);
    }

    /**
     * The startup check itself.
     *
     * <p>
     * A dedicated type rather than a bare {@code InitializingBean}: the
     * {@link ConditionalOnMissingBean} guarding its registration matches
     * on the bean method's return type, and a context always holds other
     * {@code InitializingBean}s — so declaring that interface would back
     * the check off in every real application, which is exactly the
     * silent failure it exists to prevent.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class EnforcementCheck implements InitializingBean {

        /**
         * The decoder type, named rather than imported: its module is
         * optional here, so a direct reference would stop this guard from
         * loading at all.
         */
        private static final String JWT_DECODER = "org.springframework.security.oauth2.jwt.JwtDecoder";

        /**
         * The servlet chain type, named rather than imported.
         *
         * <p>
         * Injecting {@code List<SecurityFilterChain>} is what this replaced, and the
         * parameter was the defect: a servlet type in a bean signature cannot resolve
         * on a reactive-only classpath, so the guard that reports an unenforced
         * application could not load for the WebFlux half of the applications it
         * covers. Named here, both stacks are probed the same way and neither has to
         * be on the classpath for the other to be checked.
         * </p>
         */
        private static final String SERVLET_CHAIN = "org.springframework.security.web.SecurityFilterChain";

        /**
         * The reactive chain type, named for the same reason. A WebFlux application
         * enforces rules with a {@code SecurityWebFilterChain} and never has a servlet
         * chain, so counting only the servlet type would report every secured reactive
         * application as unenforced.
         */
        private static final String REACTIVE_CHAIN = "org.springframework.security.web.server.SecurityWebFilterChain";

        /**
         * The bearer-token filter, named for the same reason: it lives in
         * the very module whose absence is being detected, so referencing
         * the type directly would make this guard vanish in exactly the
         * case it exists to report.
         */
        private static final String BEARER_TOKEN_FILTER
            = "org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter";

        /**
         * The reactive bearer-token converter, for the same reason the
         * reactive chain type is named: the servlet filter above extends a
         * servlet base class, so it is absent from a WebFlux application
         * even when its module is on the classpath. Probing only the
         * servlet type would report every secured reactive application as
         * missing the module it actually has.
         */
        private static final String REACTIVE_BEARER_CONVERTER
            = "org.springframework.security.oauth2.server.resource.web.server.authentication"
                + ".ServerBearerTokenAuthenticationConverter";

        /**
         * The bean the framework's reactive resource-server configuration
         * contributes. That configuration is {@code @ConditionalOnClass} on
         * the resource-server module, so the bean exists exactly when the
         * module does — a fact a native image can answer, unlike a
         * reflective class lookup for a type nothing references.
         */
        private static final String REACTIVE_JWT_CONVERTER_BEAN = "ultimaNexusReactiveJwtAuthenticationConverter";

        /** The entities' contributed role matrices. */
        private final List<EntitySecurityContribution> contributions;

        /** The bean factory, queried by name for a JWT decoder. */
        private final ConfigurableListableBeanFactory beanFactory;

        /**
         * Creates the check over the context's security beans.
         *
         * @param securityContributions the contributed role matrices.
         * @param factory               the context's bean factory.
         */
        EnforcementCheck(
            final List<EntitySecurityContribution> securityContributions,
            final ConfigurableListableBeanFactory factory) {

            this.contributions = List.copyOf(securityContributions);
            this.beanFactory = factory;
        }

        @Override
        public void afterPropertiesSet() {

            if (!contributions.isEmpty() && !isServletChainPresent() && !isReactiveChainPresent()) {

                throw new IllegalStateException(contributions.size()
                    + " entities declare authorisation rules, but no security filter chain is present to enforce "
                    + "them — every endpoint would be served unauthenticated. The framework's chain installs "
                    + "itself by default, so it has been switched off with "
                    + "'ultima-nexus.security.filter-chain.enabled = false'; remove that, or define a "
                    + "SecurityFilterChain bean of your own.");
            }

            if (isDecoderPresent() && !isBearerFilterPresent()) {

                throw new IllegalStateException(
                    "A JwtDecoder bean is present, but spring-security-oauth2-resource-server is not on the "
                        + "classpath, so nothing reads the Authorization header — every request arrives "
                        + "unauthenticated and a valid token yields 401 with nothing in the logs. The decoder's own "
                        + "module (spring-security-oauth2-jose) supplies the JWT types but not the bearer-token "
                        + "filter; add the 'spring-boot-starter-oauth2-resource-server' dependency (WebFlux "
                        + "applications included — the same module carries both the servlet filter and the "
                        + "reactive converter).");
            }
        }

        private boolean isServletChainPresent() {

            return isChainPresent(SERVLET_CHAIN);
        }

        private boolean isReactiveChainPresent() {

            return isChainPresent(REACTIVE_CHAIN);
        }

        private boolean isChainPresent(final String chainType) {

            final ClassLoader loader = beanFactory.getBeanClassLoader();

            return ClassUtils.isPresent(chainType, loader)
                && beanFactory.getBeanNamesForType(ClassUtils.resolveClassName(chainType, loader), true, false).length
                    > 0;
        }

        private boolean isDecoderPresent() {

            final ClassLoader loader = beanFactory.getBeanClassLoader();

            return ClassUtils.isPresent(JWT_DECODER, loader)
                && beanFactory.getBeanNamesForType(ClassUtils.resolveClassName(JWT_DECODER, loader), true, false).length
                    > 0;
        }

        private boolean isBearerFilterPresent() {

            final ClassLoader loader = beanFactory.getBeanClassLoader();

            return ClassUtils.isPresent(BEARER_TOKEN_FILTER, loader)
                || ClassUtils.isPresent(REACTIVE_BEARER_CONVERTER, loader)
                || isReactiveResourceServerWired();
        }

        // A native image drops a class nothing references, and both bearer types above are named
        // only as strings -- so Class.forName reports them absent in an image where the module is
        // present and working, and this guard then refuses to start a correctly secured
        // application. The framework's own reactive resource-server configuration is
        // @ConditionalOnClass on that same module, so the bean it contributes is present exactly
        // when the module is. Looked up BY NAME rather than by type: naming the type here would
        // need a class from the optional module the guard exists to detect the absence of, which
        // is the same trap in the other direction.
        private boolean isReactiveResourceServerWired() {

            return beanFactory.containsBean(REACTIVE_JWT_CONVERTER_BEAN);
        }
    }
}
