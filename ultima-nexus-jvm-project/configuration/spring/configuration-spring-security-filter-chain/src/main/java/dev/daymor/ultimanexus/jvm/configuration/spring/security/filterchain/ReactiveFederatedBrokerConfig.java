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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.server.WebSessionServerOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;

/**
 * Wires broker-mode federated sign-in into the framework's reactive
 * {@link org.springframework.security.web.server.SecurityWebFilterChain} — the
 * peer of {@link FederatedBrokerConfig}, serving the same routes with the same
 * rules.
 *
 * <p>
 * Every collaborator is taken in its non-blocking form when the application
 * supplies one — {@link ReactiveFederatedAccountLinker},
 * {@link ReactiveFederatedBrokerHook}, {@link ReactiveFederatedHandoffStore},
 * {@link ReactiveFederatedConnector} — and otherwise in its blocking form, run
 * on Reactor's bounded-elastic scheduler and never on the event loop.
 * </p>
 *
 * <p>
 * When the framework's rate-limit module is on the classpath, every broker
 * route is also rate limited per client address — twenty requests a minute by
 * default, tuned or switched off under
 * {@code ultima-nexus.security.federated.broker.rate-limit}. The limit is
 * enforced ahead of the security chain, since the broker's routes are served
 * by filters inside it that no handler-level limit reaches.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.security.federated.mode = broker
 * ultima-nexus.security.federated.broker.clients.mobile.redirect-uris = https://app.example.com/callback
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = JwtSigningKeyConfig.class, afterName = FederatedLoginAutoConfigNames.REACTIVE_OAUTH2_CLIENT)
@ConditionalOnClass({
    ReactiveClientRegistrationRepository.class, OAuth2User.class
})
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnProperty(
    prefix = FederatedBrokerProperties.MODE_PREFIX,
    name = FederatedBrokerProperties.MODE_NAME,
    havingValue = FederatedBrokerProperties.BROKER_MODE)
@ConditionalOnBean(ReactiveClientRegistrationRepository.class)
@Import(FederatedBrokerDefaults.class)
public class ReactiveFederatedBrokerConfig {

    /**
     * The non-blocking store: the application's blocking or in-memory one, run
     * off the event loop, unless it supplies a non-blocking one.
     *
     * @param  blocking The blocking store.
     * @return          The non-blocking store.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveFederatedHandoffStore.class)
    public
        ReactiveFederatedHandoffStore ultimaNexusOffloadedFederatedHandoffStore(final FederatedHandoffStore blocking) {

        return ReactiveFederatedOffloading.store(blocking);
    }

    /**
     * The application's blocking account link, run off the event loop, unless
     * it supplies a non-blocking one.
     *
     * @param  blocking The blocking account link.
     * @return          The non-blocking account link.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveFederatedAccountLinker.class)
    public ReactiveFederatedAccountLinker ultimaNexusOffloadedFederatedAccountLinker(
        final ObjectProvider<FederatedAccountLinker> blocking) {

        return ReactiveFederatedPrincipalMapper.offloading(FederatedBrokerRequirements.linker(blocking));
    }

    /**
     * The blocking hook — the application's, or the framework's signed-token
     * one — run off the event loop, unless the application supplies a
     * non-blocking one.
     *
     * @param  blocking The blocking hook.
     * @return          The non-blocking hook.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveFederatedBrokerHook.class)
    public ReactiveFederatedBrokerHook ultimaNexusOffloadedFederatedBrokerHook(
        final ObjectProvider<FederatedBrokerHook> blocking) {

        return ReactiveFederatedOffloading.hook(FederatedBrokerRequirements.hook(blocking));
    }

    /**
     * The application's blocking connector, run off the event loop, when it
     * supplies one and no non-blocking one.
     *
     * @param  blocking The blocking connector.
     * @return          The non-blocking connector.
     */
    @Bean
    @ConditionalOnBean(FederatedConnector.class)
    @ConditionalOnMissingBean(ReactiveFederatedConnector.class)
    public ReactiveFederatedConnector ultimaNexusOffloadedFederatedConnector(final FederatedConnector blocking) {

        return ReactiveFederatedOffloading.connector(blocking);
    }

    /**
     * Installs broker mode on the reactive chain.
     *
     * @param  properties    The broker configuration.
     * @param  registrations The configured providers.
     * @param  store         Keeps hand-offs until they are redeemed.
     * @param  linker        Resolves an identity to an account.
     * @param  hook          Issues the credential.
     * @param  connector     Attaches, lists and removes the providers of a
     *                       signed-in account, when the application offers it.
     * @return               The broker-mode customizer.
     */
    @Bean
    public ServerHttpSecurityCustomizer ultimaNexusReactiveFederatedBrokerCustomizer(
        final FederatedBrokerProperties properties, final ReactiveClientRegistrationRepository registrations,
        final ReactiveFederatedHandoffStore store, final ReactiveFederatedAccountLinker linker,
        final ReactiveFederatedBrokerHook hook, final ObjectProvider<ReactiveFederatedConnector> connector) {

        final FederatedRedirectPolicy policy = new FederatedRedirectPolicy(properties);
        final ReactiveFederatedConnector offered = connector.getIfAvailable();
        final ReactiveFederatedBroker broker
            = new ReactiveFederatedBroker(store, linker, hook, offered, properties.codeLifetime(), Clock.systemUTC());
        final ReactiveFederatedBrokerLoginHandler handler
            = new ReactiveFederatedBrokerLoginHandler(broker, registrations);

        return http -> {

            http.oauth2Login(login -> login.securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizedClientRepository(new WebSessionServerOAuth2AuthorizedClientRepository())
                .authenticationSuccessHandler(handler)
                .authenticationFailureHandler(handler));
            http.addFilterBefore(new ReactiveFederatedBrokerWebFilter(broker, policy, registrations),
                SecurityWebFiltersOrder.HTTP_BASIC);

            if (offered != null) {

                http.addFilterAfter(new ReactiveFederatedBrokerConnectWebFilter(broker),
                    SecurityWebFiltersOrder.AUTHORIZATION);
            }
        };
    }
}
