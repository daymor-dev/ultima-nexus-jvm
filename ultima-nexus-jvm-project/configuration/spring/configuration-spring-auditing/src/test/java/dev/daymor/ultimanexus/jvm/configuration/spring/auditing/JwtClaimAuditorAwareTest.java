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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JwtClaimAuditorAware}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JwtClaimAuditorAwareTest {

    /** Configured claim name under test. */
    private static final String CLAIM_NAME = "email";

    /** Email value carried in the JWT. */
    private static final String EMAIL_VALUE = "alice@example.com";

    /** Subject claim value carried in the JWT. */
    private static final String SUB_VALUE = "alice-subject";

    /** Filler value reused across "ignored claim" assertions. */
    private static final String OTHER_VALUE = "value";

    /** Principal name used for non-JWT authentications. */
    private static final String PRINCIPAL_NAME = "alice";

    /** Required key for an anonymous authentication token. */
    private static final String ANONYMOUS_KEY = "anonymousKey";

    /** Principal value used by the anonymous token. */
    private static final String ANONYMOUS_PRINCIPAL = "anonymousUser";

    /** Stub JWT token value used across builders. */
    private static final String TOKEN_VALUE = "token";

    /** JWT header name for the algorithm. */
    private static final String ALG_HEADER = "alg";

    /** JWT header value for the algorithm. */
    private static final String ALG_NONE = "none";

    /** Standard test role authority. */
    private static final String USER_ROLE = "ROLE_USER";

    /** JWT lifetime in seconds. */
    private static final long JWT_LIFETIME_SECONDS = 60L;

    /** Authorities to make {@link JwtAuthenticationToken} authenticated. */
    private static final List<GrantedAuthority> AUTHORITIES = List.of(new SimpleGrantedAuthority(USER_ROLE));

    /** System under test, configured for the {@code email} claim. */
    private final JwtClaimAuditorAware auditorAware = new JwtClaimAuditorAware(CLAIM_NAME);

    @AfterEach
    void clearSecurityContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnConfiguredClaimWhenPrincipalIsJwt() {

        authenticateWith(jwtBuilder().claim(CLAIM_NAME, EMAIL_VALUE).build());

        assertThat(auditorAware.getCurrentAuditor()).contains(EMAIL_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenClaimMissingFromJwt() {

        authenticateWith(jwtBuilder().claim("other", OTHER_VALUE).build());

        assertThat(auditorAware.getCurrentAuditor()).contains(SUB_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenClaimIsBlankInJwt() {

        authenticateWith(jwtBuilder().claim(CLAIM_NAME, " ").build());

        assertThat(auditorAware.getCurrentAuditor()).contains(SUB_VALUE);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenPrincipalIsNotJwt() {

        final UsernamePasswordAuthenticationToken token
            = UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL_NAME, null, AUTHORITIES);
        SecurityContextHolder.getContext().setAuthentication(token);

        assertThat(auditorAware.getCurrentAuditor()).contains(PRINCIPAL_NAME);
    }

    @Test
    void shouldReturnEmptyWhenAnonymous() {

        final AnonymousAuthenticationToken anonymous
            = new AnonymousAuthenticationToken(ANONYMOUS_KEY, ANONYMOUS_PRINCIPAL, AUTHORITIES);
        SecurityContextHolder.getContext().setAuthentication(anonymous);

        assertThat(auditorAware.getCurrentAuditor()).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenNoAuthentication() {

        assertThat(auditorAware.getCurrentAuditor()).isEmpty();
    }

    @Test
    void shouldRejectBlankClaimAtConstruction() {

        assertThatThrownBy(() -> new JwtClaimAuditorAware(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldFallBackToAuthenticationNameWhenJwtClaimIsNonStringValue() {

        authenticateWith(jwtBuilder().claim(CLAIM_NAME, Map.of("nested", OTHER_VALUE)).build());

        assertThat(auditorAware.getCurrentAuditor()).contains(SUB_VALUE);
    }

    private static Jwt.Builder jwtBuilder() {

        return Jwt.withTokenValue(TOKEN_VALUE)
            .header(ALG_HEADER, ALG_NONE)
            .subject(SUB_VALUE)
            .issuedAt(Instant.EPOCH)
            .expiresAt(Instant.EPOCH.plusSeconds(JWT_LIFETIME_SECONDS));
    }

    private static void authenticateWith(final Jwt jwt) {

        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, AUTHORITIES));
    }
}
