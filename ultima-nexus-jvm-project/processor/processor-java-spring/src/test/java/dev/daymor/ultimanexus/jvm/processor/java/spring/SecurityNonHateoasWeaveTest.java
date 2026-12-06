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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityNonHateoasWeave#needsPerMethodEmission}
 * — the predicate that decides whether non-HATEOAS controllers need
 * per-method {@code @PreAuthorize} overrides instead of relying on
 * a single class-level annotation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityNonHateoasWeaveTest {

    /** Role constant. */
    private static final String USER = "USER";

    /** Role constant. */
    private static final String ADMIN = "ADMIN";

    /** Test SpEL expression. */
    private static final String TENANT_SAVE_SPEL
        = "hasRole('ADMIN') and #body.tenantId == authentication.principal.tenantId";

    private static SecurityConfig securedWith(final SecurityRoleMatrix matrix, final SecurityPreAuthConfig preAuth) {

        return new SecurityConfig(true, matrix, preAuth, false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(),
            Map.of());
    }

    @Test
    void shouldReturnFalseWhenSecurityDisabled() {

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(SecurityConfig.disabled())).isFalse();
    }

    @Test
    void shouldReturnFalseForBareSecured() {

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(SecurityConfig.bare())).isFalse();
    }

    @Test
    void shouldReturnFalseForUniformRoleMatrix() {

        final SecurityConfig config = securedWith(
            new SecurityRoleMatrix(List.of(ADMIN), List.of(ADMIN), List.of(ADMIN)), SecurityPreAuthConfig.none());

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(config)).isFalse();
    }

    @Test
    void shouldReturnFalseWhenReadAndWriteRolesDifferBecauseUrlBasedHandlesIt() {

        final SecurityConfig config = securedWith(new SecurityRoleMatrix(List.of(USER), List.of(ADMIN), List.of()),
            SecurityPreAuthConfig.none());

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(config)).isFalse();
    }

    @Test
    void shouldReturnFalseWhenDeleteRolesDifferExplicitlyBecauseUrlBasedHandlesIt() {

        final SecurityConfig config = securedWith(new SecurityRoleMatrix(List.of(ADMIN), List.of(ADMIN), List.of(USER)),
            SecurityPreAuthConfig.none());

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(config)).isFalse();
    }

    @Test
    void shouldReturnTrueWhenAnyPreAuthSlotIsSet() {

        final SecurityConfig config
            = securedWith(SecurityRoleMatrix.empty(), new SecurityPreAuthConfig("", "", TENANT_SAVE_SPEL, "", "", ""));

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(config)).isTrue();
    }

    @Test
    void shouldReturnTrueWhenPreAuthSlotAndUniformMatrixCoexist() {

        final SecurityConfig config
            = securedWith(new SecurityRoleMatrix(List.of(ADMIN), List.of(ADMIN), List.of(ADMIN)),
                new SecurityPreAuthConfig(TENANT_SAVE_SPEL, "", "", "", "", ""));

        assertThat(SecurityNonHateoasWeave.needsPerMethodEmission(config)).isTrue();
    }
}
