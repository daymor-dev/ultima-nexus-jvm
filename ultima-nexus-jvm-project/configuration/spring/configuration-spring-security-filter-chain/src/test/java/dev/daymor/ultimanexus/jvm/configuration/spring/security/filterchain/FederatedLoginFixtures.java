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

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * Provider registrations, requests and users shared by the federated sign-in
 * tests, built by hand so no test reaches a real provider.
 *
 * <p>
 * GitHub stands for a plain OAuth2 provider identifying people by a JSON
 * number; Google for an OIDC provider identifying them by the id token's
 * {@code sub}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedLoginFixtures {

    /** GitHub's registration id. */
    static final String GITHUB = "github";

    /** Google's registration id. */
    static final String GOOGLE = "google";

    /** The claim GitHub identifies people by. */
    static final String GITHUB_SUBJECT_CLAIM = "id";

    /** GitHub's identifier for the person, a JSON number. */
    static final long GITHUB_ID = 583_231L;

    /** Google's identifier for the person. */
    static final String GOOGLE_SUBJECT = "104397823409128374";

    /** The linked account's identifier. */
    static final String ACCOUNT_ID = "42";

    /** The linked account's display name. */
    static final String ACCOUNT_NAME = "Alice";

    /** The role the linked account carries. */
    static final String ROLE = "USER";

    /** The account every accepting linker resolves the person to. */
    static final Principal ACCOUNT = new Principal(ACCOUNT_ID, ACCOUNT_NAME, Set.of(ROLE), Map.of());

    /** What every accepting linker answers: the fixture account, with no account object attached. */
    static final LinkedAccount LINKED_ACCOUNT = LinkedAccount.of(ACCOUNT);

    /** When every token in these tests was issued. */
    private static final Instant ISSUED = Instant.parse("2026-01-01T00:00:00Z");

    /** How long every token in these tests lives, in seconds. */
    private static final long LIFETIME_SECONDS = 3_600L;

    private FederatedLoginFixtures() {

        // Not instantiable
    }

    /**
     * GitHub's registration, naming its numeric {@code id} as the subject.
     *
     * @return The registration.
     */
    static ClientRegistration gitHubRegistration() {

        return registration(GITHUB).userNameAttributeName(GITHUB_SUBJECT_CLAIM).build();
    }

    /**
     * Google's registration, naming no subject claim so OIDC's {@code sub}
     * applies.
     *
     * @return The registration.
     */
    static ClientRegistration googleRegistration() {

        return registration(GOOGLE).scope("openid").build();
    }

    /**
     * The request Spring Security hands a user service after a GitHub sign-in.
     *
     * @return The request.
     */
    static OAuth2UserRequest gitHubRequest() {

        return new OAuth2UserRequest(gitHubRegistration(), accessToken());
    }

    /**
     * The request Spring Security hands a user service after a Google sign-in.
     *
     * @return The request.
     */
    static OidcUserRequest googleRequest() {

        return new OidcUserRequest(googleRegistration(), accessToken(), idToken());
    }

    /**
     * The user GitHub's user-info endpoint describes, with its numeric id.
     *
     * @return The provider's user.
     */
    static OAuth2User gitHubUser() {

        final Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(GITHUB_SUBJECT_CLAIM, GITHUB_ID);
        attributes.put("login", "alice");

        return new DefaultOAuth2User(Set.of(), attributes, GITHUB_SUBJECT_CLAIM);
    }

    /**
     * The user Google's id token describes.
     *
     * @return The provider's OIDC user.
     */
    static OidcUser googleUser() {

        return new DefaultOidcUser(Set.of(), idToken());
    }

    /**
     * A client registration builder with the values every provider needs.
     *
     * @param  registrationId The registration id.
     * @return                The builder.
     */
    private static ClientRegistration.Builder registration(final String registrationId) {

        return ClientRegistration.withRegistrationId(registrationId)
            .clientId("client")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
            .authorizationUri("https://provider.example/authorize")
            .tokenUri("https://provider.example/token");
    }

    /**
     * An access token as the provider issued it.
     *
     * @return The access token.
     */
    private static OAuth2AccessToken accessToken() {

        return new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "access-token", ISSUED,
            ISSUED.plusSeconds(LIFETIME_SECONDS));
    }

    /**
     * The id token Google signed for the person.
     *
     * @return The id token.
     */
    private static OidcIdToken idToken() {

        return OidcIdToken.withTokenValue("id-token")
            .subject(GOOGLE_SUBJECT)
            .issuedAt(ISSUED)
            .expiresAt(ISSUED.plusSeconds(LIFETIME_SECONDS))
            .build();
    }
}
