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

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * Turns the user a provider returned into the application's own account.
 *
 * <p>
 * This is where a federated sign-in stops being special. The account comes
 * from the application's {@link FederatedAccountLinker}: its identifier
 * becomes the authentication's name and its roles are granted as
 * {@code ROLE_*} authorities, so the {@code hasAnyRole(...)} rules emitted
 * from {@code @Secured} and everything keyed on the acting person — row
 * ownership, auditing — resolve exactly as they do for a bearer token.
 * Nothing downstream can tell, or needs to, how the person signed in.
 * </p>
 *
 * <p>
 * A refusal from the linker is turned into a failed authentication rather than
 * an empty-authority success. Those differ in a way that matters: an
 * authenticated principal with no roles passes {@code authenticated()} and is
 * stopped only by a role check, so an application whose rules are per-entity
 * would let an unknown person reach everything not covered by one.
 * </p>
 *
 * {@snippet :
 *
 * FederatedPrincipalMapper mapper = new FederatedPrincipalMapper(linker);
 * http.oauth2Login(login -> login.userInfoEndpoint(info -> info.userService(mapper.oauth2UserService())));
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedAccountLinker
 * @see    FederatedAccountUser
 * @see    ReactiveFederatedPrincipalMapper
 * @since  0.9.0
 */
public class FederatedPrincipalMapper {

    /** Resolves an outside identity to one of the application's accounts. */
    private final FederatedAccountLinker linker;

    /** Loads the claims for a plain OAuth2 provider. */
    private final OAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2Loader;

    /** Loads the claims for an OIDC provider. */
    private final OAuth2UserService<OidcUserRequest, OidcUser> oidcLoader;

    /**
     * Creates the mapper over Spring Security's own claim loaders.
     *
     * {@snippet :
     *
     * FederatedPrincipalMapper mapper = new FederatedPrincipalMapper(linker);
     * }
     *
     * @param accountLinker Resolves an outside identity to an account.
     */
    public FederatedPrincipalMapper(final FederatedAccountLinker accountLinker) {

        this(accountLinker, new DefaultOAuth2UserService(), new OidcUserService());
    }

    /**
     * Creates the mapper over the given claim loaders.
     *
     * <p>
     * For an application whose provider needs a customised loader — a
     * different user-info request, extra claims fetched from a second
     * endpoint — while keeping the framework's account link on top.
     * </p>
     *
     * {@snippet :
     *
     * FederatedPrincipalMapper mapper = new FederatedPrincipalMapper(linker, gitHubUserService, new OidcUserService());
     * }
     *
     * @param accountLinker Resolves an outside identity to an account.
     * @param oauth2Loader  Loads the claims for a plain OAuth2 provider.
     * @param oidcLoader    Loads the claims for an OIDC provider.
     */
    public FederatedPrincipalMapper(
        final FederatedAccountLinker accountLinker, final OAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2Loader,
        final OAuth2UserService<OidcUserRequest, OidcUser> oidcLoader) {

        this.linker = Objects.requireNonNull(accountLinker, "accountLinker");
        this.oauth2Loader = Objects.requireNonNull(oauth2Loader, "oauth2Loader");
        this.oidcLoader = Objects.requireNonNull(oidcLoader, "oidcLoader");
    }

    /**
     * The user service for a plain OAuth2 provider.
     *
     * {@snippet :
     *
     * http.oauth2Login(login -> login.userInfoEndpoint(info -> info.userService(mapper.oauth2UserService())));
     * }
     *
     * @return The OAuth2 user service applying the account link; the user it
     *         answers is a {@link FederatedAccountUser}.
     */
    public OAuth2UserService<OAuth2UserRequest, OAuth2User> oauth2UserService() {

        return request -> {

            final OAuth2User user = oauth2Loader.loadUser(request);
            final ClientRegistration registration = request.getClientRegistration();

            return new FederatedAccountUser(link(registration, user), user,
                FederatedRegistrations.subjectClaimOf(registration));
        };
    }

    /**
     * The user service for an OIDC provider.
     *
     * <p>
     * Separate from the OAuth2 one because an OIDC sign-in must keep its id
     * token: it is what the provider signed, and discarding it would leave the
     * principal unable to prove anything it asserts.
     * </p>
     *
     * {@snippet :
     *
     * http.oauth2Login(login -> login.userInfoEndpoint(info -> info.oidcUserService(mapper.oidcUserService())));
     * }
     *
     * @return The OIDC user service applying the account link; the user it
     *         answers is a {@link FederatedAccountOidcUser}.
     */
    public OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService() {

        return request -> {

            final OidcUser user = oidcLoader.loadUser(request);
            final ClientRegistration registration = request.getClientRegistration();

            return new FederatedAccountOidcUser(link(registration, user), user,
                FederatedRegistrations.subjectClaimOf(registration));
        };
    }

    /**
     * Resolves the loaded user to an account, or fails the authentication.
     *
     * @param  registration The registration the person signed in through.
     * @param  user         The user the provider returned.
     * @return              The linked account.
     */
    private Principal link(final ClientRegistration registration, final OAuth2User user) {

        return FederatedAccountLink.requireLinked(linker.link(FederatedAccountLink.identityOf(registration, user)),
            registration.getRegistrationId());
    }
}
