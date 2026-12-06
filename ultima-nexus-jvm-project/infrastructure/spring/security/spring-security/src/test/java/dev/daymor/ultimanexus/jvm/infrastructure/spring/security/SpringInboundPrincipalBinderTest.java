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
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.event.CliPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SpringInboundPrincipalBinder}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringInboundPrincipalBinderTest {

    /** The configured principal's name. */
    private static final String OPERATOR = "operator";

    /** A role the configured principal holds. */
    private static final String PAYROLL = "PAYROLL";

    /** The binder under test. */
    private final SpringInboundPrincipalBinder binder = new SpringInboundPrincipalBinder();

    /** Reads back who is acting. */
    private final SpringSecurityContextAccessor accessor = new SpringSecurityContextAccessor();

    @AfterEach
    void clearContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldMakeConfiguredPrincipalTheActingOneForTheScope() {

        final Principal acting;

        try (InboundTenantBinder.Scope scope = binder.bind(new CliPrincipal(OPERATOR, Set.of(PAYROLL)))) {

            assertThat(scope).isNotNull();
            acting = accessor.currentPrincipal().orElseThrow();
        }

        assertThat(acting.name()).isEqualTo(OPERATOR);
        assertThat(acting.roles()).containsExactly(PAYROLL);
    }

    @Test
    void shouldLeaveNobodyActingOnceTheScopeCloses() {

        try (InboundTenantBinder.Scope scope = binder.bind(new CliPrincipal(OPERATOR, Set.of()))) {

            assertThat(scope).isNotNull();
            assertThat(accessor.currentPrincipal()).isPresent();
        }

        assertThat(accessor.currentPrincipal()).isEmpty();
    }

    @Test
    void shouldRestoreTheAuthenticationTheThreadAlreadyHeld() {

        final UsernamePasswordAuthenticationToken signedIn
            = UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of());
        SecurityContextHolder.getContext().setAuthentication(signedIn);

        final String acting;

        try (InboundTenantBinder.Scope scope = binder.bind(new CliPrincipal(OPERATOR, Set.of()))) {

            assertThat(scope).isNotNull();
            acting = accessor.currentPrincipal().orElseThrow().name();
        }

        assertThat(acting).isEqualTo(OPERATOR);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(signedIn);
    }

    @Test
    void shouldRestoreContextWhenTheCommandFails() {

        assertThatThrownBy(() -> {

            try (InboundTenantBinder.Scope scope = binder.bind(new CliPrincipal(OPERATOR, Set.of()))) {

                assertThat(scope).isNotNull();
                throw new IllegalStateException("refused");
            }
        }).isInstanceOf(IllegalStateException.class);

        assertThat(accessor.currentPrincipal()).isEmpty();
    }
}
