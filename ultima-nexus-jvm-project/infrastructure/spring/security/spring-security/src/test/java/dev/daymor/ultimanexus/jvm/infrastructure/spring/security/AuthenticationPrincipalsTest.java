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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AuthenticationPrincipals}: a token-carrying principal exposes the token's claims on every
 * accessor that maps through it, and a token can never claim to be the system actor.
 *
 * @author Malcolm Rozé
 */
class AuthenticationPrincipalsTest {

    /** The tenant claim a token carries. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** The tenant the token names. */
    private static final String TENANT = "acme";

    /** The token subject. */
    private static final String SUBJECT = "alice";

    /** How long a test token lives, in seconds. */
    private static final long TOKEN_TTL_SECONDS = 60L;

    @Test
    void shouldExposeTokenClaimsWhenPrincipalIsToken() {

        final Jwt jwt = jwt().claim(TENANT_CLAIM, TENANT).build();

        final Principal principal = AuthenticationPrincipals.toPrincipal(authenticated(jwt)).orElseThrow();

        assertThat(principal.claims()).containsEntry(TENANT_CLAIM, TENANT).containsEntry("sub", SUBJECT);
    }

    @Test
    void shouldExposeNoClaimsWhenThePrincipalCarriesNoToken() {

        final UsernamePasswordAuthenticationToken authentication
            = UsernamePasswordAuthenticationToken.authenticated(SUBJECT, "secret", List.of());

        final Principal principal = AuthenticationPrincipals.toPrincipal(authentication).orElseThrow();

        assertThat(principal.claims()).isEmpty();
    }

    // The system-actor marker grants the unconfined scope of a background job; an identity provider that lets a
    // user set a custom claim must not be able to hand a caller that scope.
    @Test
    void shouldDropSystemActorMarkerWhenTokenCarriesIt() {

        final Jwt jwt = jwt().claim(SystemActor.CLAIM, Boolean.TRUE).build();

        final Principal principal = AuthenticationPrincipals.toPrincipal(authenticated(jwt)).orElseThrow();

        assertThat(principal.claims()).doesNotContainKey(SystemActor.CLAIM).containsEntry("sub", SUBJECT);
    }

    private static Jwt.Builder jwt() {

        final Instant now = Instant.now();
        return Jwt.withTokenValue("token")
            .header("alg", "none")
            .subject(SUBJECT)
            .issuedAt(now)
            .expiresAt(now.plusSeconds(TOKEN_TTL_SECONDS));
    }

    private static TestingAuthenticationToken authenticated(final Jwt jwt) {

        final TestingAuthenticationToken authentication
            = new TestingAuthenticationToken(jwt, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        authentication.setAuthenticated(true);
        return authentication;
    }
}
