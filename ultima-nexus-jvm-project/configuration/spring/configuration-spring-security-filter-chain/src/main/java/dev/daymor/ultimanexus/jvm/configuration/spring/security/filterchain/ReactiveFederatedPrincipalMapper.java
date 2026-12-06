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

import java.util.Objects;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcReactiveOAuth2UserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.DefaultReactiveOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.ReactiveOAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Applies the account link on the reactive stack, the peer of
 * {@link FederatedPrincipalMapper}.
 *
 * <p>
 * The decision it applies is shared rather than reimplemented: both stacks read
 * the provider's claims the same way, refuse the same people, grant the same
 * authorities and name the authentication after the linked account, so a role
 * and an owner resolve the same way whichever stack serves the request.
 * </p>
 *
 * <p>
 * The link itself is a {@link ReactiveFederatedAccountLinker}: the provider
 * callback runs on an event-loop thread, where a linker reading its accounts
 * over R2DBC must answer with a publisher. A linker backed by a blocking store
 * is adapted with {@link #offloading(FederatedAccountLinker)}, which runs it on
 * a thread meant for blocking work instead of on the event loop.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> userService(ReactiveFederatedAccountLinker linker) {
 *
 *     return new ReactiveFederatedPrincipalMapper(linker).oauth2UserService();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedPrincipalMapper
 * @see    ReactiveFederatedAccountLinker
 * @since  0.9.0
 */
public class ReactiveFederatedPrincipalMapper {

    /** Resolves an outside identity to one of the application's accounts. */
    private final ReactiveFederatedAccountLinker linker;

    /** Loads the claims for a plain OAuth2 provider. */
    private final ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2Loader;

    /** Loads the claims for an OIDC provider. */
    private final ReactiveOAuth2UserService<OidcUserRequest, OidcUser> oidcLoader;

    /**
     * Creates the mapper over Spring Security's own reactive claim loaders.
     *
     * {@snippet :
     *
     * ReactiveFederatedPrincipalMapper mapper = new ReactiveFederatedPrincipalMapper(linker);
     * }
     *
     * @param accountLinker Resolves an outside identity to an account.
     */
    public ReactiveFederatedPrincipalMapper(final ReactiveFederatedAccountLinker accountLinker) {

        this(accountLinker, new DefaultReactiveOAuth2UserService(), new OidcReactiveOAuth2UserService());
    }

    /**
     * Creates the mapper over the given reactive claim loaders.
     *
     * {@snippet :
     *
     * ReactiveFederatedPrincipalMapper mapper
     *     = new ReactiveFederatedPrincipalMapper(linker, gitHubUserService, new OidcReactiveOAuth2UserService());
     * }
     *
     * @param accountLinker Resolves an outside identity to an account.
     * @param oauth2Loader  Loads the claims for a plain OAuth2 provider.
     * @param oidcLoader    Loads the claims for an OIDC provider.
     */
    public ReactiveFederatedPrincipalMapper(
        final ReactiveFederatedAccountLinker accountLinker,
        final ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2Loader,
        final ReactiveOAuth2UserService<OidcUserRequest, OidcUser> oidcLoader) {

        this.linker = Objects.requireNonNull(accountLinker, "accountLinker");
        this.oauth2Loader = Objects.requireNonNull(oauth2Loader, "oauth2Loader");
        this.oidcLoader = Objects.requireNonNull(oidcLoader, "oidcLoader");
    }

    /**
     * Adapts a blocking linker to the reactive stack.
     *
     * <p>
     * The linker runs on Reactor's bounded-elastic scheduler, which exists for
     * blocking work, so a lookup over JDBC or JPA never occupies the event loop
     * serving other requests. A linker whose store is itself non-blocking
     * should implement {@link ReactiveFederatedAccountLinker} directly instead.
     * </p>
     *
     * {@snippet :
     *
     * ReactiveFederatedAccountLinker linker = ReactiveFederatedPrincipalMapper.offloading(jpaBackedLinker);
     * }
     *
     * @param  blocking The blocking linker.
     * @return          A reactive linker running it off the event loop.
     */
    public static ReactiveFederatedAccountLinker offloading(final FederatedAccountLinker blocking) {

        Objects.requireNonNull(blocking, "blocking");

        return identity -> ReactorFlow
            .toFlow(Mono.fromCallable(() -> blocking.link(identity)).subscribeOn(Schedulers.boundedElastic()));
    }

    /**
     * The reactive user service for a plain OAuth2 provider.
     *
     * {@snippet :
     *
     * ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> service = mapper.oauth2UserService();
     * }
     *
     * @return The reactive OAuth2 user service applying the account link; the
     *         user it answers is a {@link FederatedAccountUser}.
     */
    public ReactiveOAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2UserService() {

        return request -> oauth2Loader.loadUser(request).flatMap(user -> {

            final ClientRegistration registration = request.getClientRegistration();

            return link(registration, user).map(account -> oauth2User(account, user, registration));
        });
    }

    /**
     * The reactive user service for an OIDC provider, keeping the id token the
     * provider signed.
     *
     * {@snippet :
     *
     * ReactiveOAuth2UserService<OidcUserRequest, OidcUser> service = mapper.oidcUserService();
     * }
     *
     * @return The reactive OIDC user service applying the account link; the
     *         user it answers is a {@link FederatedAccountOidcUser}.
     */
    public ReactiveOAuth2UserService<OidcUserRequest, OidcUser> oidcUserService() {

        return request -> oidcLoader.loadUser(request).flatMap(user -> {

            final ClientRegistration registration = request.getClientRegistration();

            return link(registration, user).map(account -> oidcUser(account, user, registration));
        });
    }

    /**
     * Resolves the loaded user to an account, or fails the authentication.
     *
     * <p>
     * Deferred so the identity is read when the chain subscribes, and a
     * provider that returned no usable subject fails the publisher rather
     * than the thread assembling it.
     * </p>
     *
     * @param  registration The registration the person signed in through.
     * @param  user         The user the provider returned.
     * @return              The linked account's principal, or an error when
     *                      the linker refused.
     */
    private Mono<Principal> link(final ClientRegistration registration, final OAuth2User user) {

        return Mono.defer(() -> ReactorFlow.toMono(linker.link(FederatedAccountLink.identityOf(registration, user))))
            .map(LinkedAccount::principal)
            .switchIfEmpty(Mono.error(() -> FederatedAccountLink.notLinked(registration.getRegistrationId())));
    }

    /**
     * The authenticated OAuth2 user for a linked account.
     *
     * @param  account      The linked account.
     * @param  user         The user the provider returned.
     * @param  registration The registration the person signed in through.
     * @return              The authenticated user.
     */
    private static
        OAuth2User oauth2User(final Principal account, final OAuth2User user, final ClientRegistration registration) {

        return new FederatedAccountUser(account, user, FederatedRegistrations.subjectClaimOf(registration));
    }

    /**
     * The authenticated OIDC user for a linked account.
     *
     * @param  account      The linked account.
     * @param  user         The OIDC user the provider returned.
     * @param  registration The registration the person signed in through.
     * @return              The authenticated user.
     */
    private static
        OidcUser oidcUser(final Principal account, final OidcUser user, final ClientRegistration registration) {

        return new FederatedAccountOidcUser(account, user, FederatedRegistrations.subjectClaimOf(registration));
    }
}
