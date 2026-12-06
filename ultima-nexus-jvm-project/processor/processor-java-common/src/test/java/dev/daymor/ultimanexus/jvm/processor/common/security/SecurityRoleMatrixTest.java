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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SecurityRoleMatrix}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityRoleMatrixTest {

    /** Sample user role. */
    private static final String USER = "USER";

    /** Sample admin role. */
    private static final String ADMIN = "ADMIN";

    /** Sample ops role. */
    private static final String OPS = "OPS";

    @Nested
    class FactoryDefaults {

        @Test
        void shouldReturnEmptyListsWhenEmpty() {

            final SecurityRoleMatrix matrix = SecurityRoleMatrix.empty();

            assertThat(matrix.readRoles()).isEmpty();
            assertThat(matrix.writeRoles()).isEmpty();
            assertThat(matrix.deleteRoles()).isEmpty();
            assertThat(matrix.isEmpty()).isTrue();
        }

        @Test
        void shouldReturnSameEmptyInstanceAcrossCalls() {

            assertThat(SecurityRoleMatrix.empty()).isSameAs(SecurityRoleMatrix.empty());
        }
    }

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullReadRoles() {

            assertThatThrownBy(() -> new SecurityRoleMatrix(null, List.of(), List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("readRoles");
        }

        @Test
        void shouldDefensivelyCopyWriteRoles() {

            final List<String> source = new ArrayList<>(List.of(ADMIN));
            final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(), source, List.of());

            source.add(OPS);

            assertThat(matrix.writeRoles()).containsExactly(ADMIN);
        }
    }

    @Nested
    class EffectiveDeleteRolesFallback {

        @Test
        void shouldFallBackToWriteRolesWhenDeleteRolesEmpty() {

            final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(USER), List.of(ADMIN), List.of());

            assertThat(matrix.effectiveDeleteRoles()).containsExactly(ADMIN);
        }

        @Test
        void shouldUseExplicitDeleteRolesWhenNonEmpty() {

            final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(USER), List.of(ADMIN), List.of(OPS));

            assertThat(matrix.effectiveDeleteRoles()).containsExactly(OPS);
        }
    }
}
