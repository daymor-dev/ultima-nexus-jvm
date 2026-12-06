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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;

/**
 * Wires broker-mode federated sign-in into the framework's servlet
 * {@link org.springframework.security.web.SecurityFilterChain}: the provider
 * flow ends in a one-time code for an installed client instead of a browser
 * session.
 *
 * <p>
 * Selected with {@code ultima-nexus.security.federated.mode = broker}, for an
 * application whose sign-in happens in a desktop, mobile or single-page client
 * that cannot carry this server's cookie. RFC 8252 describes the flow, and
 * the client drives it with plain OAuth 2.0 parameters:
 * </p>
 * <ol>
 * <li>The client opens {@code GET /oauth2/broker/authorize/{registrationId}}
 * in the system browser with its {@code client_id}, a registered
 * {@code redirect_uri}, a {@code state} and an S256 {@code code_challenge}.
 * The request is kept for the round trip and the browser goes on to the
 * provider, through Spring Security's own authorization request with its own
 * {@code state}, nonce and PKCE.</li>
 * <li>The provider's callback keeps what it vouched for behind a one-time code
 * and sends the browser to the redirect URI with the code and the client's
 * {@code state}. The browser's session ends there; nothing is signed in.</li>
 * <li>The client posts {@code grant_type=authorization_code}, the code, its
 * {@code client_id}, the same {@code redirect_uri} and its
 * {@code code_verifier} to {@code POST /oauth2/broker/token}. Only then is
 * the account resolved, through the {@link FederatedAccountLinker}, and the
 * {@link FederatedBrokerHook} issues the credential the response carries.</li>
 * </ol>
 *
 * <p>
 * Beside the flow, {@code GET /oauth2/broker/providers} lists the providers a
 * client may draw buttons for. When the application supplies a
 * {@link FederatedConnector}, a signed-in client may also attach a provider
 * to its account ({@code POST /oauth2/broker/connect}), list the attached
 * identities ({@code GET /oauth2/broker/connected}) and remove one
 * ({@code DELETE /oauth2/broker/connected/{registrationId}}).
 * </p>
 *
 * <p>
 * Startup fails, with a message naming the missing piece, when broker mode is
 * selected without an account link, without a hook (none is needed when a
 * signing secret is configured, since the framework then issues its own
 * tokens), or without a registered client.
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
 * ultima-nexus.security.federated.broker.clients.desktop.redirect-uris = http://127.0.0.1/callback
 * ultima-nexus.security.filter-chain.jwt.signing-secret = ${JWT_SIGNING_SECRET}
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBrokerConfig
 * @see    FederatedBrokerProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = JwtSigningKeyConfig.class, afterName = FederatedLoginAutoConfigNames.SERVLET_OAUTH2_CLIENT)
@ConditionalOnClass({
    ClientRegistrationRepository.class, OAuth2User.class
})
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnProperty(
    prefix = FederatedBrokerProperties.MODE_PREFIX,
    name = FederatedBrokerProperties.MODE_NAME,
    havingValue = FederatedBrokerProperties.BROKER_MODE)
@ConditionalOnBean(ClientRegistrationRepository.class)
@Import(FederatedBrokerDefaults.class)
public class FederatedBrokerConfig {

    /**
     * Installs broker mode on the chain.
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
    public HttpSecurityCustomizer ultimaNexusFederatedBrokerCustomizer(
        final FederatedBrokerProperties properties, final ClientRegistrationRepository registrations,
        final FederatedHandoffStore store, final ObjectProvider<FederatedAccountLinker> linker,
        final ObjectProvider<FederatedBrokerHook> hook, final ObjectProvider<FederatedConnector> connector) {

        final FederatedRedirectPolicy policy = new FederatedRedirectPolicy(properties);
        final FederatedConnector offered = connector.getIfAvailable();
        final FederatedBroker broker = new FederatedBroker(store, FederatedBrokerRequirements.linker(linker),
            FederatedBrokerRequirements.hook(hook), offered, properties.codeLifetime(), Clock.systemUTC());
        final FederatedBrokerLoginHandler handler = new FederatedBrokerLoginHandler(broker, registrations);

        return http -> {

            // The round trip to the provider is remembered in the browser's session, which a
            // STATELESS chain never creates. Nothing else reads it: the security context and the
            // saved request stay out of it, so every other request remains stateless.
            http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
            http.securityContext(context -> context.securityContextRepository(requestScoped()));
            http.requestCache(cache -> cache.requestCache(new NullRequestCache()));
            http.oauth2Login(login -> login.securityContextRepository(requestScoped())
                .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                .successHandler(handler)
                .failureHandler(handler));
            http.addFilterBefore(new FederatedBrokerFilter(broker, policy, registrations),
                OAuth2AuthorizationRequestRedirectFilter.class);

            if (offered != null) {

                http.addFilterAfter(new FederatedBrokerConnectFilter(broker), AuthorizationFilter.class);
            }
        };
    }

    /**
     * Keeps an authentication for the request that established it only.
     *
     * @return The request-scoped repository.
     */
    private static RequestAttributeSecurityContextRepository requestScoped() {

        return new RequestAttributeSecurityContextRepository();
    }
}
