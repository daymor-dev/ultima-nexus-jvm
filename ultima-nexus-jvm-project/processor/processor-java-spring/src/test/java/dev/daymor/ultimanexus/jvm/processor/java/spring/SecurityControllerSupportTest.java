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
import java.util.Optional;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityControllerSupport} pinning the
 * per-operation {@code @PreAuthorize} emission rules.
 *
 * <p>
 * The framework's primary authorisation mechanism is HTTP-layer
 * URL authorisation contributed by the
 * {@code EntitySecurityContribution} bean — the role matrix
 * never reaches the controller as {@code @PreAuthorize}.
 * {@code SecurityControllerSupport} therefore only emits
 * {@code @PreAuthorize} for operations that carry a non-empty
 * per-operation {@code @PreAuth} SpEL slot (the rare case that
 * cannot be expressed as a URL rule because it depends on runtime
 * handler arguments).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityControllerSupportTest {

    /** Role constant. */
    private static final String ADMIN = "ADMIN";

    /** Test SpEL expression used to exercise the per-op slot. */
    private static final String TENANT_SAVE_SPEL
        = "hasRole('ADMIN') and #body.tenantId == authentication.principal.tenantId";

    /** An expression already in the canonical spelling. */
    private static final String CANONICAL_SPEL = "#body.a == #id";

    /** An expression whose variable merely starts with the deprecated name. */
    private static final String LONGER_NAME_SPEL = "#requestId == 1";

    /** Method name reused across builder-API tests. */
    private static final String SAVE_METHOD = "save";

    /** Annotation FQN fragment used to assert {@code @PreAuthorize} emission. */
    private static final String PRE_AUTHORIZE_FQN = "@org.springframework.security.access.prepost.PreAuthorize";

    /** Substring shared by full and short-form PreAuthorize assertions. */
    private static final String PRE_AUTHORIZE_SHORT = "PreAuthorize";

    private static SecurityConfig securedWith(final SecurityRoleMatrix matrix, final SecurityPreAuthConfig preAuth) {

        return new SecurityConfig(true, matrix, preAuth, false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(),
            Map.of());
    }

    @Nested
    class ResolvePreAuthorize {

        @Test
        void shouldReturnEmptyWhenSecurityDisabled() {

            final Optional<AnnotationSpec> annotation = SecurityControllerSupport
                .resolvePreAuthorize(SecurityConfig.disabled(), SecurityControllerSupport.Operation.SAVE);

            assertThat(annotation).isEmpty();
        }

        @Test
        void shouldReturnEmptyForBareSecuredWithNoPerOpSpel() {

            final Optional<AnnotationSpec> annotation = SecurityControllerSupport
                .resolvePreAuthorize(SecurityConfig.bare(), SecurityControllerSupport.Operation.FIND_BY_ID);

            assertThat(annotation).isEmpty();
        }

        @Test
        void shouldReturnEmptyForRoleMatrixWithNoPerOpSpel() {

            final SecurityConfig config = securedWith(new SecurityRoleMatrix(List.of(), List.of(ADMIN), List.of()),
                SecurityPreAuthConfig.none());

            assertThat(SecurityControllerSupport.resolvePreAuthorize(config, SecurityControllerSupport.Operation.SAVE))
                .isEmpty();
        }

        @Test
        void shouldEmitPerOpSpelWhenSet() {

            final SecurityConfig config = securedWith(new SecurityRoleMatrix(List.of(), List.of(ADMIN), List.of()),
                new SecurityPreAuthConfig("", "", TENANT_SAVE_SPEL, "", "", ""));

            assertThat(SecurityControllerSupport.resolvePreAuthorize(config, SecurityControllerSupport.Operation.SAVE)
                .orElseThrow()
                .toString()).contains(TENANT_SAVE_SPEL);
        }

        @Test
        void shouldReturnEmptyForOpWithoutSlotEvenWhenAnotherSlotIsSet() {

            final SecurityConfig config = securedWith(new SecurityRoleMatrix(List.of(), List.of(ADMIN), List.of()),
                new SecurityPreAuthConfig("", "", TENANT_SAVE_SPEL, "", "", ""));

            assertThat(
                SecurityControllerSupport.resolvePreAuthorize(config, SecurityControllerSupport.Operation.UPDATE_BY_ID))
                .isEmpty();
        }
    }

    @Nested
    class Canonicalise {

        @Test
        void shouldRewriteTheLegacyRequestVariableToBody() {

            assertThat(SecurityControllerSupport.canonicalise("#request.tenantId == principal.tenantId"))
                .isEqualTo("#body.tenantId == principal.tenantId");
        }

        @Test
        void shouldRewriteEveryOccurrence() {

            assertThat(SecurityControllerSupport.canonicalise("#request.a == 1 and #request.b == 2"))
                .isEqualTo("#body.a == 1 and #body.b == 2");
        }

        @Test
        void shouldLeaveTheCanonicalBodyAndTheIdentifierAlone() {

            assertThat(SecurityControllerSupport.canonicalise(CANONICAL_SPEL)).isEqualTo(CANONICAL_SPEL);
        }

        @Test
        void shouldLeaveLongerIdentifiersAlone() {

            assertThat(SecurityControllerSupport.canonicalise(LONGER_NAME_SPEL)).isEqualTo(LONGER_NAME_SPEL);
        }

        @Test
        void shouldLeaveStringLiteralsAlone() {

            assertThat(SecurityControllerSupport.canonicalise("#request.note == '#request'"))
                .isEqualTo("#body.note == '#request'");
        }

        @Test
        void shouldEmitTheCanonicalNameForLegacyExpression() {

            final SecurityConfig config = securedWith(SecurityRoleMatrix.empty(),
                new SecurityPreAuthConfig("", "", "#request.tenantId == 1", "", "", ""));

            assertThat(SecurityControllerSupport.resolvePreAuthorize(config, SecurityControllerSupport.Operation.SAVE)
                .orElseThrow()
                .toString()).contains("#body.tenantId == 1").doesNotContain("#request");
        }
    }

    @Nested
    class ApplyPreAuthorize {

        @Test
        void shouldNoOpWhenNoPerOpSpel() {

            final MethodSpec.Builder method = MethodSpec.methodBuilder(SAVE_METHOD);
            SecurityControllerSupport.applyPreAuthorize(method, SecurityConfig.bare(),
                SecurityControllerSupport.Operation.SAVE);

            assertThat(method.build().toString()).doesNotContain(PRE_AUTHORIZE_SHORT);
        }

        @Test
        void shouldAddAnnotationWhenPerOpSpelSet() {

            final SecurityConfig config = securedWith(SecurityRoleMatrix.empty(),
                new SecurityPreAuthConfig("", "", TENANT_SAVE_SPEL, "", "", ""));
            final MethodSpec.Builder method = MethodSpec.methodBuilder(SAVE_METHOD);
            SecurityControllerSupport.applyPreAuthorize(method, config, SecurityControllerSupport.Operation.SAVE);

            assertThat(method.build().toString()).contains(PRE_AUTHORIZE_FQN).contains(TENANT_SAVE_SPEL);
        }

        @Test
        void shouldNoOpWhenDisabled() {

            final MethodSpec.Builder method = MethodSpec.methodBuilder(SAVE_METHOD);
            SecurityControllerSupport.applyPreAuthorize(method, SecurityConfig.disabled(),
                SecurityControllerSupport.Operation.SAVE);

            assertThat(method.build().toString()).doesNotContain(PRE_AUTHORIZE_SHORT);
        }
    }

    @Nested
    class PreAuthorizeForRoles {

        /** Second role used by the multi-role assertion. */
        private static final String MANAGER = "MANAGER";

        @Test
        void shouldEmitHasAnyRoleForSingleRole() {

            final AnnotationSpec spec = SecurityControllerSupport.preAuthorizeForRoles(List.of(ADMIN));

            assertThat(spec.toString()).contains(PRE_AUTHORIZE_SHORT).contains("hasAnyRole('ADMIN')");
        }

        @Test
        void shouldEmitHasAnyRoleForMultipleRoles() {

            final AnnotationSpec spec = SecurityControllerSupport.preAuthorizeForRoles(List.of(ADMIN, MANAGER));

            assertThat(spec.toString()).contains("hasAnyRole('ADMIN', 'MANAGER')");
        }
    }
}
