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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ReactiveFederatedPrincipalMapper}: the non-blocking
 * account link, and the adapter running a blocking one off the event loop.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedPrincipalMapperTest {

    /** The identity the adapter tests hand a linker. */
    private static final FederatedIdentity IDENTITY
        = new FederatedIdentity(FederatedLoginFixtures.GITHUB, "583231", null, false, null, Map.of());

    /** The mapper under test, over an accepting non-blocking linker. */
    private final ReactiveFederatedPrincipalMapper mapper
        = mapperOver(identity -> ReactorFlow.toFlow(Mono.just(FederatedLoginFixtures.LINKED_ACCOUNT)));

    /**
     * The authentication is named after the linked account, not the provider's
     * subject, on the reactive stack as on the servlet one.
     */
    @Test
    void shouldNameAuthenticationAfterLinkedAccountWhenOauth2ProviderSignsIn() {

        final OAuth2User user = mapper.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest()).block();

        assertThat(user).extracting(OAuth2User::getName).isEqualTo(FederatedLoginFixtures.ACCOUNT_ID);
    }

    /** The OIDC path names the authentication after the linked account too. */
    @Test
    void shouldNameAuthenticationAfterLinkedAccountWhenOidcProviderSignsIn() {

        final OidcUser user = mapper.oidcUserService().loadUser(FederatedLoginFixtures.googleRequest()).block();

        assertThat(user).extracting(OidcUser::getName).isEqualTo(FederatedLoginFixtures.ACCOUNT_ID);
    }

    /** A linker completing empty refuses the sign-in with an authentication failure. */
    @Test
    void shouldFailAuthenticationWhenReactiveLinkerCompletesEmpty() {

        final ReactiveFederatedPrincipalMapper refusing = mapperOver(identity -> ReactorFlow.toFlow(Mono.empty()));

        assertThatThrownBy(() -> refusing.oauth2UserService().loadUser(FederatedLoginFixtures.gitHubRequest()).block())
            .isInstanceOf(OAuth2AuthenticationException.class);
    }

    /** A blocking linker adapted for the reactive stack answers what it resolved. */
    @Test
    void shouldEmitLinkedAccountWhenOffloadedLinkerAccepts() {

        final ReactiveFederatedAccountLinker offloaded
            = ReactiveFederatedPrincipalMapper.offloading(identity -> FederatedLoginFixtures.LINKED_ACCOUNT);

        final LinkedAccount linked = ReactorFlow.toMono(offloaded.link(IDENTITY)).block();

        assertThat(linked).isEqualTo(FederatedLoginFixtures.LINKED_ACCOUNT);
    }

    /** A blocking linker returning {@code null} completes empty, which refuses the sign-in. */
    @Test
    void shouldCompleteEmptyWhenOffloadedLinkerRefuses() {

        final ReactiveFederatedAccountLinker offloaded = ReactiveFederatedPrincipalMapper.offloading(identity -> null);

        final Boolean emitted = ReactorFlow.toMono(offloaded.link(IDENTITY)).hasElement().block();

        assertThat(emitted).isFalse();
    }

    /** The blocking linker runs off the calling thread, on the scheduler meant for blocking work. */
    @Test
    void shouldRunBlockingLinkerOffCallingThreadWhenOffloaded() {

        final ReactiveFederatedAccountLinker offloaded = ReactiveFederatedPrincipalMapper.offloading(identity -> {

            final String thread = Thread.currentThread().getName();

            return LinkedAccount.of(new Principal(thread, thread, FederatedLoginFixtures.ACCOUNT.roles(), Map.of()));
        });

        final LinkedAccount linked = ReactorFlow.toMono(offloaded.link(IDENTITY)).block();

        assertThat(linked).extracting(account -> account.principal().id()).asString().startsWith("boundedElastic");
    }

    /**
     * A mapper over loaders answering the fixture users.
     *
     * @param  linker The account link under test.
     * @return        The mapper.
     */
    private static ReactiveFederatedPrincipalMapper mapperOver(final ReactiveFederatedAccountLinker linker) {

        return new ReactiveFederatedPrincipalMapper(linker, request -> Mono.just(FederatedLoginFixtures.gitHubUser()),
            request -> Mono.just(FederatedLoginFixtures.googleUser()));
    }
}
