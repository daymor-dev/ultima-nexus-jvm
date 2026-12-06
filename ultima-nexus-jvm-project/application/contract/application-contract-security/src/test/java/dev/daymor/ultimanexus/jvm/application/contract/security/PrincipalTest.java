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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Principal}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrincipalTest {

    /** Sample id. */
    private static final String ID = "user-123";

    /** Sample display name. */
    private static final String NAME = "Alice";

    /** Sample role. */
    private static final String USER_ROLE = "USER";

    /** Sample role. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** Sample claim key. */
    private static final String TENANT_CLAIM = "tenantId";

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullId() {

            assertThatThrownBy(() -> new Principal(null, NAME, Set.of(), Map.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("id");
        }

        @Test
        void shouldRejectNullName() {

            assertThatThrownBy(() -> new Principal(ID, null, Set.of(), Map.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("name");
        }

        @Test
        void shouldRejectNullRoles() {

            assertThatThrownBy(() -> new Principal(ID, NAME, null, Map.of())).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("roles");
        }

        @Test
        void shouldRejectNullClaims() {

            assertThatThrownBy(() -> new Principal(ID, NAME, Set.of(), null)).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("claims");
        }

        @Test
        void shouldPreserveRolesInsertionOrder() {

            final Set<String> source = new LinkedHashSet<>();
            source.add(USER_ROLE);
            source.add(ADMIN_ROLE);

            final Principal principal = new Principal(ID, NAME, source, Map.of());

            assertThat(principal.roles()).containsExactly(USER_ROLE, ADMIN_ROLE);
        }

        @Test
        void shouldPreserveClaimsInsertionOrder() {

            final Map<String, Object> source = new LinkedHashMap<>();
            source.put(TENANT_CLAIM, "acme-corp");
            source.put("sub", ID);

            final Principal principal = new Principal(ID, NAME, Set.of(), source);

            assertThat(principal.claims().keySet()).containsExactly(TENANT_CLAIM, "sub");
        }

        @Test
        void shouldDefensivelyCopyRoles() {

            final Set<String> source = new LinkedHashSet<>();
            source.add(USER_ROLE);
            final Principal principal = new Principal(ID, NAME, source, Map.of());

            source.add(ADMIN_ROLE);

            assertThat(principal.roles()).containsExactly(USER_ROLE);
        }

        @Test
        void shouldRejectAttemptsToMutateExposedRoles() {

            final Principal principal = new Principal(ID, NAME, Set.of(USER_ROLE), Map.of());

            assertThatThrownBy(() -> principal.roles().add(ADMIN_ROLE))
                .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class HasRole {

        @Test
        void shouldReturnTrueWhenRolePresent() {

            final Principal principal = new Principal(ID, NAME, Set.of(USER_ROLE, ADMIN_ROLE), Map.of());

            assertThat(principal.hasRole(ADMIN_ROLE)).isTrue();
        }

        @Test
        void shouldReturnFalseWhenRoleAbsent() {

            final Principal principal = new Principal(ID, NAME, Set.of(USER_ROLE), Map.of());

            assertThat(principal.hasRole(ADMIN_ROLE)).isFalse();
        }
    }
}
