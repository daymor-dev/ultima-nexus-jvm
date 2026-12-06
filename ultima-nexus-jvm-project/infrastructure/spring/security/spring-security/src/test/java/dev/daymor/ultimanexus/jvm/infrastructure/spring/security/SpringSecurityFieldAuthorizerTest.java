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

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SpringSecurityFieldAuthorizer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityFieldAuthorizerTest {

    /** Sample field name. */
    private static final String SALARY = "salary";

    /** Sample role. */
    private static final String PAYROLL = "PAYROLL";

    /** Sample role. */
    private static final String ADMIN = "ADMIN";

    /** Sample model — opaque to the authorizer. */
    private static final Object MODEL = new Object();

    @Test
    void shouldRejectNullAccessor() {

        assertThatThrownBy(() -> new SpringSecurityFieldAuthorizer<>(null)).isInstanceOf(NullPointerException.class)
            .hasMessageContaining("accessor");
    }

    private static SecurityContextAccessor stubAccessor(final Set<String> grantedRoles) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                return Optional.of(new Principal("id", "name", grantedRoles, java.util.Map.of()));
            }

            @Override
            public boolean hasRole(final String role) {

                return grantedRoles.contains(role);
            }

            @Override
            public Set<String> currentRoles() {

                return grantedRoles;
            }
        };
    }

    @Nested
    class CanRead {

        @Test
        void shouldReturnTrueWhenAccessorReportsAnyRequiredRole() {

            final FieldAuthorizer<Object> authorizer
                = new SpringSecurityFieldAuthorizer<>(stubAccessor(Set.of(PAYROLL)));

            assertThat(authorizer.canRead(MODEL, SALARY, Set.of(PAYROLL, ADMIN))).isTrue();
        }

        @Test
        void shouldReturnFalseWhenAccessorReportsNoMatchingRole() {

            final FieldAuthorizer<Object> authorizer
                = new SpringSecurityFieldAuthorizer<>(stubAccessor(Set.of("USER")));

            assertThat(authorizer.canRead(MODEL, SALARY, Set.of(PAYROLL, ADMIN))).isFalse();
        }

        @Test
        void shouldReturnFalseWhenRequiredRolesEmpty() {

            final FieldAuthorizer<Object> authorizer
                = new SpringSecurityFieldAuthorizer<>(stubAccessor(Set.of(PAYROLL)));

            assertThat(authorizer.canRead(MODEL, SALARY, Set.of())).isFalse();
        }
    }

    @Nested
    class CanWrite {

        @Test
        void shouldDelegateToSameRoleCheckAsRead() {

            final FieldAuthorizer<Object> authorizer = new SpringSecurityFieldAuthorizer<>(stubAccessor(Set.of(ADMIN)));

            assertThat(authorizer.canWrite(MODEL, SALARY, Set.of(ADMIN))).isTrue();
            assertThat(authorizer.canWrite(MODEL, SALARY, Set.of(PAYROLL))).isFalse();
        }
    }
}
