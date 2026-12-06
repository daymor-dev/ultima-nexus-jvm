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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringSecurityContextAccessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityContextAccessorTest {

    /** Sample principal name. */
    private static final String ALICE = "alice";

    /** Sample authority constant. */
    private static final String ROLE_USER = "ROLE_USER";

    /** Sample authority constant. */
    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    /** Sample non-prefixed authority. */
    private static final String SCOPE_READ = "SCOPE_read";

    /** Stripped role name corresponding to {@link #ROLE_USER}. */
    private static final String USER = "USER";

    /** Stripped role name corresponding to {@link #ROLE_ADMIN}. */
    private static final String ADMIN = "ADMIN";

    /** Accessor under test. */
    private final SecurityContextAccessor accessor = new SpringSecurityContextAccessor();

    @AfterEach
    void clearContext() {

        SecurityContextHolder.clearContext();
    }

    private static void authenticate(final String name, final List<SimpleGrantedAuthority> authorities) {

        final UsernamePasswordAuthenticationToken token
            = new UsernamePasswordAuthenticationToken(name, "credentials", authorities);
        SecurityContextHolder.getContext().setAuthentication(token);
    }

    @Nested
    class CurrentPrincipal {

        @Test
        void shouldReturnEmptyWhenNoAuthenticationBound() {

            assertThat(accessor.currentPrincipal()).isEmpty();
        }

        @Test
        void shouldReturnEmptyForAnonymousAuthenticationToken() {

            SecurityContextHolder.getContext()
                .setAuthentication(new AnonymousAuthenticationToken("key", "anonymousUser",
                    List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

            assertThat(accessor.currentPrincipal()).isEmpty();
        }

        @Test
        void shouldExposePrincipalWithStrippedRolePrefix() {

            authenticate(ALICE, List.of(new SimpleGrantedAuthority(ROLE_USER), new SimpleGrantedAuthority(ROLE_ADMIN)));

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.id()).isEqualTo(ALICE);
            assertThat(principal.name()).isEqualTo(ALICE);
            assertThat(principal.roles()).containsExactly(USER, ADMIN);
            assertThat(principal.claims()).isEmpty();
        }

        @Test
        void shouldKeepAuthorityVerbatimWhenWithoutRolePrefix() {

            authenticate(ALICE, List.of(new SimpleGrantedAuthority(SCOPE_READ)));

            final Principal principal = accessor.currentPrincipal().orElseThrow();

            assertThat(principal.roles()).containsExactly(SCOPE_READ);
        }
    }

    @Nested
    class HasRoleAndCurrentRoles {

        @Test
        void shouldReturnFalseWhenNoPrincipal() {

            assertThat(accessor.hasRole(USER)).isFalse();
            assertThat(accessor.currentRoles()).isEmpty();
        }

        @Test
        void shouldReturnTrueWhenPrincipalCarriesRole() {

            authenticate(ALICE, List.of(new SimpleGrantedAuthority(ROLE_USER)));

            assertThat(accessor.hasRole(USER)).isTrue();
            assertThat(accessor.currentRoles()).containsExactly(USER);
        }

        @Test
        void shouldReturnFalseWhenPrincipalLacksRole() {

            authenticate(ALICE, List.of(new SimpleGrantedAuthority(ROLE_USER)));

            assertThat(accessor.hasRole(ADMIN)).isFalse();
        }
    }
}
