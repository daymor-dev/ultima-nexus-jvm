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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedPrincipalMapper}, driving its user services
 * over hand-built provider users so the account link is exercised without a
 * provider.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedPrincipalMapperTest {

    /** The mapper under test, over loaders answering the fixture users and an accepting linker. */
    private final FederatedPrincipalMapper mapper = mapperOver(identity -> FederatedLoginFixtures.LINKED_ACCOUNT);

    /**
     * The authentication is named after the linked account, not the provider's
     * subject, so ownership and auditing record the account.
     */
    @Test
    void shouldNameAuthenticationAfterLinkedAccountWhenOauth2ProviderSignsIn() {

        final OAuth2User user = mapper.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest());

        assertThat(user.getName()).isEqualTo(FederatedLoginFixtures.ACCOUNT_ID);
    }

    /** The OIDC path names the authentication after the linked account too. */
    @Test
    void shouldNameAuthenticationAfterLinkedAccountWhenOidcProviderSignsIn() {

        final OidcUser user = mapper.oidcUserService().loadUser(FederatedLoginFixtures.googleRequest());

        assertThat(user.getName()).isEqualTo(FederatedLoginFixtures.ACCOUNT_ID);
    }

    /** The OIDC path keeps the id token the provider signed. */
    @Test
    void shouldKeepIdTokenWhenOidcProviderSignsIn() {

        final OidcUser user = mapper.oidcUserService().loadUser(FederatedLoginFixtures.googleRequest());

        assertThat(user.getIdToken().getSubject()).isEqualTo(FederatedLoginFixtures.GOOGLE_SUBJECT);
    }

    /** The provider's own identifier stays readable beside the account's. */
    @Test
    void shouldKeepProviderSubjectWhenAccountIsLinked() {

        final FederatedAccountUser user
            = (FederatedAccountUser) mapper.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest());

        assertThat(user.getProviderSubject()).isEqualTo(Long.toString(FederatedLoginFixtures.GITHUB_ID));
    }

    /** The linked account's roles are granted with Spring Security's role prefix. */
    @Test
    void shouldGrantLinkedRolesWhenProviderSignsIn() {

        final OAuth2User user = mapper.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest());

        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
            .containsExactly("ROLE_" + FederatedLoginFixtures.ROLE);
    }

    /**
     * A numeric subject reaches the linker as the provider-qualified key,
     * rather than failing the sign-in.
     */
    @Test
    void shouldHandLinkerNumericSubjectWhenProviderIdentifiesByNumber() {

        final List<FederatedIdentity> asked = new ArrayList<>();
        final FederatedPrincipalMapper recording = mapperOver(identity -> {

            asked.add(identity);

            return FederatedLoginFixtures.LINKED_ACCOUNT;
        });

        recording.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest());

        assertThat(asked).extracting(FederatedIdentity::key)
            .containsExactly(FederatedLoginFixtures.GITHUB + ":" + FederatedLoginFixtures.GITHUB_ID);
    }

    /** A refusal from the linker fails the authentication instead of admitting nobody-in-particular. */
    @Test
    void shouldFailAuthenticationWhenLinkerRefuses() {

        final FederatedPrincipalMapper refusing = mapperOver(identity -> null);

        assertThatThrownBy(() -> refusing.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest()))
            .isInstanceOf(OAuth2AuthenticationException.class);
    }

    /**
     * A mapper over loaders answering the fixture users.
     *
     * @param  linker The account link under test.
     * @return        The mapper.
     */
    private static FederatedPrincipalMapper mapperOver(final FederatedAccountLinker linker) {

        return new FederatedPrincipalMapper(linker, request -> FederatedLoginFixtures.gitHubUser(),
            request -> FederatedLoginFixtures.googleUser());
    }
}
