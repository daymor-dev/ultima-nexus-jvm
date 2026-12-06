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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.jwt;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link SpringJwtSecurityContextAccessor} covering
 * JWT-aware claim hydration and non-JWT pass-through.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringJwtSecurityContextAccessorTest {

    /** Subject claim value used across the JWT tests. */
    private static final String SUBJECT = "user-42";

    /** Tenant claim key used across the JWT tests. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** Tenant claim value used across the JWT tests. */
    private static final String TENANT_VALUE = "acme";

    /** Non-JWT principal username used in the pass-through test. */
    private static final String ALICE = "alice";

    /** Role authority constant. */
    private static final String ROLE_USER = "ROLE_USER";

    /** Stripped role name corresponding to {@link #ROLE_USER}. */
    private static final String USER = "USER";

    /** JWT validity window in seconds. */
    private static final long JWT_VALIDITY_SECONDS = 3600L;

    /** Opaque token value reused across the JWT builder fixtures. */
    private static final String TOKEN_VALUE = "token";

    /** Algorithm header value reused across the JWT builder fixtures. */
    private static final String NONE_ALG = "none";

    /** JWT subject claim name. */
    private static final String SUB = "sub";

    /** Accessor under test. */
    private final SecurityContextAccessor accessor = new SpringJwtSecurityContextAccessor();

    @AfterEach
    void clearContext() {

        SecurityContextHolder.clearContext();
    }

    private static void bindJwt(final Map<String, Object> claims) {

        final Jwt jwt = Jwt.withTokenValue(TOKEN_VALUE)
            .header("alg", NONE_ALG)
            .issuedAt(Instant.EPOCH)
            .expiresAt(Instant.EPOCH.plusSeconds(JWT_VALIDITY_SECONDS))
            .claims(c -> c.putAll(claims))
            .build();
        final JwtAuthenticationToken auth
            = new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(ROLE_USER)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Nested
    class WithJwtPrincipal {

        @Test
        void shouldHydrateClaimsAndUseSubAsId() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUB, SUBJECT);
            claims.put(TENANT_CLAIM, TENANT_VALUE);
            bindJwt(claims);

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.id()).isEqualTo(SUBJECT);
            assertThat(principal.name()).isEqualTo(SUBJECT);
            assertThat(principal.roles()).containsExactly(USER);
            assertThat(principal.claims()).containsEntry(SUB, SUBJECT).containsEntry(TENANT_CLAIM, TENANT_VALUE);
        }

        @Test
        void shouldFallBackToAuthenticationNameWhenSubClaimMissing() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(TENANT_CLAIM, TENANT_VALUE);
            bindJwt(claims);

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.id()).isEqualTo(principal.name());
            assertThat(principal.claims()).containsEntry(TENANT_CLAIM, TENANT_VALUE);
        }
    }

    @Nested
    class WithoutJwtPrincipal {

        @Test
        void shouldFallBackToPlainAccessorBehaviour() {

            final UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(ALICE,
                "credentials", List.of(new SimpleGrantedAuthority(ROLE_USER)));
            SecurityContextHolder.getContext().setAuthentication(token);

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.id()).isEqualTo(ALICE);
            assertThat(principal.name()).isEqualTo(ALICE);
            assertThat(principal.roles()).containsExactly(USER);
            assertThat(principal.claims()).isEmpty();
        }

        @Test
        void shouldReturnEmptyForAnonymousToken() {

            SecurityContextHolder.getContext()
                .setAuthentication(new AnonymousAuthenticationToken("key", "anonymousUser",
                    List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

            assertThat(accessor.currentPrincipal()).isEmpty();
        }

        @Test
        void shouldReturnEmptyWhenNoAuthenticationBound() {

            assertThat(accessor.currentPrincipal()).isEmpty();
        }
    }

    @Nested
    class RoleQueries {

        @Test
        void shouldReportHasRoleAgainstJwtPrincipal() {

            bindJwt(Map.of(SUB, SUBJECT));

            assertThat(accessor.hasRole(USER)).isTrue();
            assertThat(accessor.hasRole("ADMIN")).isFalse();
            assertThat(accessor.currentRoles()).containsExactly(USER);
        }
    }

    /**
     * Pins the {@code resolveName} fallback ladder when both
     * {@code authentication.getName()} and the {@code sub} claim are
     * absent or blank.
     *
     * <p>
     * The defensive fallback flows through
     * {@link java.util.Objects#toString(Object, String)} on the
     * {@code authentication.getPrincipal()}, ultimately yielding the
     * literal {@code "anonymous"} string when the principal itself is
     * null. Regression here would silently propagate a blank
     * {@link Principal#name()} into downstream audit log fields and
     * tenant filters.
     * </p>
     */
    @Nested
    class ResolveNameFallback {

        @Test
        void shouldFallBackToPrincipalToStringWhenNameBlankAndNoSubClaim() {

            final Authentication authentication = mock(Authentication.class);
            final Jwt jwt = Jwt.withTokenValue(TOKEN_VALUE)
                .header("alg", NONE_ALG)
                .issuedAt(Instant.EPOCH)
                .expiresAt(Instant.EPOCH.plusSeconds(JWT_VALIDITY_SECONDS))
                .claim(TENANT_CLAIM, TENANT_VALUE)
                .build();
            given(authentication.isAuthenticated()).willReturn(true);
            given(authentication.getPrincipal()).willReturn(jwt);
            given(authentication.getName()).willReturn("");
            given(authentication.getAuthorities())
                .willAnswer(invocation -> List.of(new SimpleGrantedAuthority(ROLE_USER)));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.name()).isEqualTo(jwt.toString());
            assertThat(principal.id()).isEqualTo(principal.name());
        }

        @Test
        void shouldPreferBlankSubAndFallToPrincipalToStringWhenSubIsBlank() {

            final Authentication authentication = mock(Authentication.class);
            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUB, "");
            claims.put(TENANT_CLAIM, TENANT_VALUE);
            final Jwt jwt = Jwt.withTokenValue(TOKEN_VALUE)
                .header("alg", NONE_ALG)
                .issuedAt(Instant.EPOCH)
                .expiresAt(Instant.EPOCH.plusSeconds(JWT_VALIDITY_SECONDS))
                .claims(c -> c.putAll(claims))
                .build();
            given(authentication.isAuthenticated()).willReturn(true);
            given(authentication.getPrincipal()).willReturn(jwt);
            given(authentication.getName()).willReturn(null);
            given(authentication.getAuthorities())
                .willAnswer(invocation -> List.of(new SimpleGrantedAuthority(ROLE_USER)));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.name()).isEqualTo(jwt.toString());
        }
    }
}
