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

import java.time.Clock;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

/**
 * The beans broker mode needs on either stack: the open routes, the
 * anti-forgery exemption of the redemption, the default hand-off store, the
 * rate limit on the broker's routes — when the rate-limit module is on the
 * classpath — and, when the application signs its own tokens, the default
 * hook.
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerConfig
 * @see    ReactiveFederatedBrokerConfig
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SecurityFilterChainProperties.class)
class FederatedBrokerDefaults {

    /**
     * Opens the start, redemption and provider-list routes: none can require
     * the credential a client is about to obtain.
     *
     * @return The contribution opening the broker routes.
     */
    @Bean
    PublicEndpointContribution ultimaNexusFederatedBrokerIsPublic() {

        return FederatedBrokerPaths.publicEndpoints();
    }

    /**
     * Opens Spring Security's own two routes the round trip passes through:
     * where it goes to the provider and where the provider sends the browser
     * back.
     *
     * @return The contribution opening the provider routes.
     */
    @Bean
    PublicEndpointContribution ultimaNexusFederatedBrokerProviderRoutesArePublic() {

        return FederatedLoginPaths.publicEndpoints();
    }

    /**
     * Exempts the redemption from the anti-forgery token.
     *
     * <p>
     * The redemption is proved by the code and its verifier, which another
     * site never holds, and the installed client that sends it has no page to
     * carry a token in. The connect route needs no exemption: it presents a
     * bearer token, which the chain already exempts.
     * </p>
     *
     * @return The exemption.
     */
    @Bean
    CsrfExemption ultimaNexusFederatedBrokerRedemptionCarriesItsOwnProof() {

        return () -> List.of(FederatedBrokerPaths.TOKEN);
    }

    /**
     * Keeps hand-offs in this instance's memory, unless the application
     * supplies a shared store.
     *
     * <p>
     * On WebFlux an application's {@code ReactiveFederatedHandoffStore} is
     * used in preference, and this one is then never called.
     * </p>
     *
     * @return The in-memory store.
     */
    // Backs off for either stack's store: an application that supplies only a reactive one has no use for
    // the in-memory default, which would otherwise be built and never read.
    @Bean
    @ConditionalOnMissingBean({
        FederatedHandoffStore.class, ReactiveFederatedHandoffStore.class
    })
    InMemoryFederatedHandoffStore ultimaNexusFederatedHandoffStore() {

        return new InMemoryFederatedHandoffStore(Clock.systemUTC(), InMemoryFederatedHandoffStore.DEFAULT_CAPACITY);
    }

    /**
     * The default hook, issuing tokens signed with the chain's own key.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(JwtEncoder.class)
    static class SignedTokenHookConfig {

        /**
         * Issues a signed bearer token naming the linked account, when the
         * application signs its own tokens and supplies no hook.
         *
         * <p>
         * On WebFlux an application's {@code ReactiveFederatedBrokerHook} is
         * used in preference, and this one is then never called.
         * </p>
         *
         * @param  encoder    Signs with the chain's key.
         * @param  properties The broker configuration.
         * @param  chain      The chain's configuration, naming the roles
         *                    claim.
         * @return            The default hook.
         */
        @Bean
        @ConditionalOnBean(JwtEncoder.class)
        @ConditionalOnMissingBean({
            FederatedBrokerHook.class, ReactiveFederatedBrokerHook.class
        })
        FederatedBrokerHook ultimaNexusSignedTokenFederatedBrokerHook(
            final JwtEncoder encoder, final FederatedBrokerProperties properties,
            final SecurityFilterChainProperties chain) {

            return new JwtFederatedBrokerHook(encoder, chain.jwt().rolesClaim(), properties.tokenLifetime(),
                Clock.systemUTC(), chain.jwt().bearerTokenCookie(), properties.browserClientIds());
        }
    }

    /**
     * The rate limit on the broker's routes, contributed to the rate-limit
     * module when it is on the classpath.
     *
     * <p>
     * The broker's routes are served by filters inside the security chain,
     * never by a handler, so a handler-level limit cannot reach them; a route
     * limit, checked ahead of the chain, can. Every broker route is counted
     * per client address: a start opens a browser session and a redemption
     * may create an account, both on behalf of a caller nobody has
     * authenticated yet.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RouteRateLimit.class)
    @ConditionalOnProperty(
        prefix = FederatedBrokerProperties.RATE_LIMIT_PREFIX,
        name = "enabled",
        matchIfMissing = true)
    static class BrokerRateLimitConfig {

        /** The name the broker's route limit is counted and overridden under. */
        static final String ROUTE_NAME = "federated-broker";

        /**
         * Limits every broker route per client address.
         *
         * @param  properties            The broker configuration.
         * @return                       The route limit.
         * @throws IllegalStateException When the configured limit is not a
         *                               rate expression.
         */
        @Bean
        RouteRateLimit ultimaNexusFederatedBrokerRateLimit(final FederatedBrokerProperties properties) {

            final FederatedBrokerProperties.RateLimit rateLimit = properties.rateLimit();
            final RateLimitPolicy policy = RateLimitPolicy.parse(rateLimit.limit(), rateLimit.burst(), null);

            if (policy == null) {

                throw new IllegalStateException(FederatedBrokerProperties.RATE_LIMIT_PREFIX
                    + ".limit '"
                    + rateLimit.limit()
                    + "' is not a rate: use <count>/<window>, such as 20/minute, with a window of"
                    + " second, minute, hour or day");
            }
            return new RouteRateLimit(ROUTE_NAME, List.of(FederatedBrokerPaths.ALL), policy);
        }
    }
}
