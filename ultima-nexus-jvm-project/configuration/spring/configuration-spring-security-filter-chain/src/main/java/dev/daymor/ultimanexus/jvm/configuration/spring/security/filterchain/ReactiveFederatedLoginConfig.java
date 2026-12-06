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
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.ReactiveOAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.server.ui.DefaultResourcesWebFilter;
import org.springframework.security.web.server.ui.LoginPageGeneratingWebFilter;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;

/**
 * Wires federated sign-in into the framework's opt-in reactive
 * {@link org.springframework.security.web.server.SecurityWebFilterChain}, the
 * peer of {@link FederatedLoginConfig} for a WebFlux application.
 *
 * <p>
 * A reactive chain resolves a {@link ReactiveClientRegistrationRepository} and
 * never the servlet {@code ClientRegistrationRepository}, so an application
 * wired only by the servlet configuration would offer no sign-in at all while
 * appearing configured — the same asymmetry the reactive JWT decoder exists to
 * avoid. Both halves therefore ship together.
 * </p>
 *
 * <p>
 * The account link is a {@link ReactiveFederatedAccountLinker}, because the
 * provider callback runs on an event-loop thread where a linker reading its
 * accounts over R2DBC must answer with a publisher. An application that
 * supplies only the blocking {@link FederatedAccountLinker} — its accounts in
 * a blocking store — still gets federated sign-in: the linker is run on a
 * scheduler meant for blocking work rather than on the event loop. When both
 * are present the reactive one is used.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties — identical to the servlet stack
 * spring.security.oauth2.client.registration.google.client-id     = <id>
 * spring.security.oauth2.client.registration.google.client-secret = <secret>
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedLoginConfig
 * @see    ReactiveFederatedAccountLinker
 * @since  0.9.0
 */
@AutoConfiguration(afterName = FederatedLoginAutoConfigNames.REACTIVE_OAUTH2_CLIENT)
@ConditionalOnClass({
    ReactiveClientRegistrationRepository.class, OAuth2User.class
})
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnProperty(
    prefix = FederatedBrokerProperties.MODE_PREFIX,
    name = FederatedBrokerProperties.MODE_NAME,
    havingValue = FederatedBrokerProperties.SESSION_MODE,
    matchIfMissing = true)
@ConditionalOnBean(ReactiveClientRegistrationRepository.class)
@Conditional(OnFederatedAccountLinkerCondition.class)
public class ReactiveFederatedLoginConfig {

    /**
     * Opens the two routes the flow occupies, neither of which can require the
     * credential it exists to obtain. Both are opened at the application root,
     * where Spring Security serves them, whatever the API prefix is.
     *
     * @return The contribution opening the federated routes.
     */
    @Bean
    public PublicEndpointContribution ultimaNexusReactiveFederatedLoginIsPublic() {

        return FederatedLoginPaths.publicEndpoints();
    }

    /**
     * States that the reactive chain now carries a browser-redirect sign-in, so
     * it keeps a web session and redirects rather than answering {@code 401}.
     *
     * @param  registrations The configured client registrations.
     * @return               The interactive-login requirement.
     */
    @Bean
    public InteractiveLoginRequirement ultimaNexusReactiveFederatedLoginIsInteractive(
        final ReactiveClientRegistrationRepository registrations) {

        final List<String> ids = FederatedRegistrations.reactiveRegistrationIds(registrations);

        return () -> FederatedLoginPaths.loginPathFor(ids);
    }

    /**
     * Installs {@code oauth2Login} on the reactive chain, with the sign-in page
     * listing the configured providers.
     *
     * <p>
     * The account link is applied by the two user-service beans below rather
     * than here: the reactive DSL resolves those from the context, so the
     * customizer only has to switch the flow on.
     * </p>
     *
     * <p>
     * The sign-in page is installed explicitly because the chain sets its own
     * entry point, and WebFlux generates that page only for a chain that sets
     * none. Without it, {@code /login} — where a browser is sent when several
     * providers are configured, and where every failed sign-in lands as
     * {@code /login?error} — answered with a redirect back to the provider, a
     * loop the person could not leave.
     * </p>
     *
     * @param  registrations The configured client registrations the page
     *                       lists.
     * @return               The federated-login customizer.
     */
    @Bean
    public ServerHttpSecurityCustomizer ultimaNexusReactiveFederatedLoginCustomizer(
        final ReactiveClientRegistrationRepository registrations) {

        final Map<String, String> links = FederatedRegistrations.reactiveSignInLinks(registrations);

        return http -> {

            http.oauth2Login(Customizer.withDefaults());
            http.addFilterAt(signInPage(links), SecurityWebFiltersOrder.LOGIN_PAGE_GENERATING);
            http.addFilterBefore(DefaultResourcesWebFilter.css(), SecurityWebFiltersOrder.LOGIN_PAGE_GENERATING);
        };
    }

    /**
     * Spring Security's generated sign-in page, offering each provider.
     *
     * @param  links The path starting each sign-in, mapped to the provider's
     *               name.
     * @return       The page filter.
     */
    private static LoginPageGeneratingWebFilter signInPage(final Map<String, String> links) {

        final LoginPageGeneratingWebFilter page = new LoginPageGeneratingWebFilter();
        page.setOauth2AuthenticationUrlToClientName(links);

        return page;
    }

    /**
     * The mapper turning a provider's user into the application's account,
     * exposed as a bean so an application can replace the mapping without
     * replacing the chain.
     *
     * @param  reactiveLinker The non-blocking account link, when the
     *                        application supplies one.
     * @param  blockingLinker The blocking account link, used off the event
     *                        loop when no non-blocking one is supplied.
     * @return                The reactive principal mapper.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveFederatedPrincipalMapper ultimaNexusReactiveFederatedPrincipalMapper(
        final ObjectProvider<ReactiveFederatedAccountLinker> reactiveLinker,
        final ObjectProvider<FederatedAccountLinker> blockingLinker) {

        return new ReactiveFederatedPrincipalMapper(reactiveLinker.getIfAvailable(() -> offloaded(blockingLinker)));
    }

    /**
     * The blocking account link, run off the event loop.
     *
     * @param  blockingLinker The blocking account link; present whenever no
     *                        non-blocking one is, by this configuration's
     *                        condition.
     * @return                The reactive account link.
     */
    private static
        ReactiveFederatedAccountLinker offloaded(final ObjectProvider<FederatedAccountLinker> blockingLinker) {

        return ReactiveFederatedPrincipalMapper.offloading(blockingLinker.getObject());
    }

    /**
     * Applies the account link for a plain OAuth2 provider.
     *
     * <p>
     * Registered as a bean of the interface type because that is how the
     * reactive DSL discovers a user service — there is no
     * {@code userInfoEndpoint} hook to hand it to, unlike the servlet stack.
     * </p>
     *
     * @param  mapper Applies the account link.
     * @return        The reactive OAuth2 user service.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> ultimaNexusReactiveOauth2UserService(
        final ReactiveFederatedPrincipalMapper mapper) {

        return mapper.oauth2UserService();
    }

    /**
     * Applies the account link for an OIDC provider, keeping the id token the
     * provider signed.
     *
     * @param  mapper Applies the account link.
     * @return        The reactive OIDC user service.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveOAuth2UserService<OidcUserRequest, OidcUser> ultimaNexusReactiveOidcUserService(
        final ReactiveFederatedPrincipalMapper mapper) {

        return mapper.oidcUserService();
    }
}
