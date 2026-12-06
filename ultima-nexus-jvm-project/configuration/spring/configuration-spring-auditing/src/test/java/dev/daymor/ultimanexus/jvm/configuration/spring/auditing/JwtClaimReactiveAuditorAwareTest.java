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

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JwtClaimReactiveAuditorAware}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JwtClaimReactiveAuditorAwareTest {

    /** Configured claim name under test. */
    private static final String CLAIM_NAME = "email";

    /** Email value carried in the JWT. */
    private static final String EMAIL_VALUE = "alice@example.com";

    /** Subject claim value carried in the JWT. */
    private static final String SUB_VALUE = "alice-subject";

    /** Filler value of a claim the auditor ignores. */
    private static final String OTHER_VALUE = "value";

    /** Principal name of a non-JWT authentication. */
    private static final String PRINCIPAL_NAME = "alice";

    /** Authorities making the token authenticated. */
    private static final List<GrantedAuthority> AUTHORITIES = List.of(new SimpleGrantedAuthority("ROLE_USER"));

    /** JWT lifetime in seconds. */
    private static final long JWT_LIFETIME_SECONDS = 60L;

    /** System under test, configured for the email claim. */
    private final JwtClaimReactiveAuditorAware auditorAware = new JwtClaimReactiveAuditorAware(CLAIM_NAME);

    @Test
    void shouldReturnConfiguredClaimWhenPrincipalIsJwt() {

        assertThat(inContextOf(jwtAuthentication(jwtBuilder().claim(CLAIM_NAME, EMAIL_VALUE).build())))
            .isEqualTo(EMAIL_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenClaimIsMissingFromJwt() {

        assertThat(inContextOf(jwtAuthentication(jwtBuilder().claim("other", OTHER_VALUE).build())))
            .isEqualTo(SUB_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenClaimIsBlankInJwt() {

        assertThat(inContextOf(jwtAuthentication(jwtBuilder().claim(CLAIM_NAME, " ").build()))).isEqualTo(SUB_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenClaimIsNotText() {

        assertThat(
            inContextOf(jwtAuthentication(jwtBuilder().claim(CLAIM_NAME, Map.of("nested", OTHER_VALUE)).build())))
            .isEqualTo(SUB_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenPrincipalIsNotJwt() {

        assertThat(inContextOf(UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL_NAME, null, AUTHORITIES)))
            .isEqualTo(PRINCIPAL_NAME);
    }

    @Test
    void shouldReturnEmptyWhenAnonymous() {

        assertThat(inContextOf(new AnonymousAuthenticationToken("anonymousKey", "anonymousUser", AUTHORITIES)))
            .isNull();
    }

    @Test
    void shouldReturnEmptyWhenTheReactorContextHoldsNothing() {

        assertThat(auditorAware.getCurrentAuditor().block()).isNull();
    }

    @Test
    void shouldRejectBlankClaimAtConstruction() {

        assertThatThrownBy(() -> new JwtClaimReactiveAuditorAware(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    private String inContextOf(final Authentication authentication) {

        return auditorAware.getCurrentAuditor()
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication))
            .block();
    }

    private static Jwt.Builder jwtBuilder() {

        return Jwt.withTokenValue("token")
            .header("alg", "none")
            .subject(SUB_VALUE)
            .issuedAt(Instant.EPOCH)
            .expiresAt(Instant.EPOCH.plusSeconds(JWT_LIFETIME_SECONDS));
    }

    private static Authentication jwtAuthentication(final Jwt jwt) {

        return new JwtAuthenticationToken(jwt, AUTHORITIES);
    }
}
