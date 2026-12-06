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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;

/**
 * Wires federated sign-in — OAuth2 / OIDC authorization-code with PKCE — into
 * the framework's opt-in {@link org.springframework.security.web.SecurityFilterChain}.
 *
 * <p>
 * The framework is a resource server by default: it validates tokens and issues
 * none. Federated sign-in is the other half, and it stays opt-in for a reason
 * worth stating — it is the only feature here that hands authentication to a
 * third party, so it activates on evidence rather than availability. Three
 * things must all hold: the OAuth2 client library is on the classpath, at least
 * one provider is registered, and the application supplies a
 * {@link FederatedAccountLinker} saying which of its accounts an outside
 * identity corresponds to. Miss the linker and the flow would authenticate
 * successfully and then have to guess at authority, which is the one thing it
 * must never do.
 * </p>
 *
 * <p>
 * Providers are configured entirely through Spring Boot's own properties, so
 * this class registers no provider of its own and invents no parallel
 * configuration surface. Well-known providers need only two values each.
 * </p>
 *
 * <p>
 * PKCE is not configured here because it needs no configuring: Spring Security
 * applies it to public clients automatically, and it is what makes the flow
 * safe for an installed application that cannot keep a secret.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties — two values per provider
 * spring.security.oauth2.client.registration.google.client-id     = <id>
 * spring.security.oauth2.client.registration.google.client-secret  = <secret>
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedAccountLinker
 * @see    ReactiveFederatedLoginConfig
 * @since  0.9.0
 */
@AutoConfiguration(afterName = FederatedLoginAutoConfigNames.SERVLET_OAUTH2_CLIENT)
@ConditionalOnClass({
    ClientRegistrationRepository.class, OAuth2User.class
})
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnProperty(
    prefix = FederatedBrokerProperties.MODE_PREFIX,
    name = FederatedBrokerProperties.MODE_NAME,
    havingValue = FederatedBrokerProperties.SESSION_MODE,
    matchIfMissing = true)
@ConditionalOnBean({
    ClientRegistrationRepository.class, FederatedAccountLinker.class
})
public class FederatedLoginConfig {

    /**
     * Opens the two routes the flow occupies.
     *
     * <p>
     * Neither can require a credential: one is where a sign-in starts and the
     * other is where the provider returns the person, so closing them would
     * close the only path to obtaining the credential in the first place.
     * Both are opened at the application root, where Spring Security serves
     * them, whatever the API prefix is.
     * </p>
     *
     * @return The contribution opening the federated routes.
     */
    @Bean
    public PublicEndpointContribution ultimaNexusFederatedLoginIsPublic() {

        return FederatedLoginPaths.publicEndpoints();
    }

    /**
     * States that the chain now carries a browser-redirect sign-in, so it
     * creates sessions on demand and redirects instead of answering
     * {@code 401}.
     *
     * <p>
     * Declared rather than inferred: the chain must not widen itself because a
     * library happens to be present, and this bean exists only once federated
     * login is genuinely configured.
     * </p>
     *
     * @param  registrations The configured client registrations, used to decide
     *                       whether a provider-chooser page is worth showing.
     * @return               The interactive-login requirement.
     */
    @Bean
    public InteractiveLoginRequirement ultimaNexusFederatedLoginIsInteractive(
        final ClientRegistrationRepository registrations) {

        final List<String> ids = FederatedRegistrations.registrationIds(registrations);

        return () -> FederatedLoginPaths.loginPathFor(ids);
    }

    /**
     * Installs {@code oauth2Login} on the chain, mapping the provider's
     * identity to the application's own account.
     *
     * @param  linker       Resolves an outside identity to an account.
     * @param  userServices The user service that loads the provider's claims,
     *                      when the OIDC/OAuth2 user-service types are present.
     * @return              The federated-login customizer.
     */
    @Bean
    public HttpSecurityCustomizer ultimaNexusFederatedLoginCustomizer(
        final FederatedAccountLinker linker, final ObjectProvider<FederatedPrincipalMapper> userServices) {

        final FederatedPrincipalMapper mapper = userServices.getIfAvailable(() -> new FederatedPrincipalMapper(linker));

        return http -> http.oauth2Login(login -> login.userInfoEndpoint(
            userInfo -> userInfo.userService(mapper.oauth2UserService()).oidcUserService(mapper.oidcUserService())));
    }

    /**
     * The mapper turning a provider's user into a framework principal, exposed
     * as a bean so an application can replace the mapping without replacing the
     * chain.
     *
     * @param  linker Resolves an outside identity to an account.
     * @return        The principal mapper.
     */
    @Bean
    @ConditionalOnMissingBean
    public FederatedPrincipalMapper ultimaNexusFederatedPrincipalMapper(final FederatedAccountLinker linker) {

        return new FederatedPrincipalMapper(linker);
    }
}
