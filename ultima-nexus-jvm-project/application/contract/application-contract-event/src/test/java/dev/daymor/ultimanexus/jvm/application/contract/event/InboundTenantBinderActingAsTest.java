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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the principal an inbound transport acts as is bound next to the tenant and released in reverse order.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InboundTenantBinderActingAsTest {

    /** The tenant every command is bound for. */
    private static final String TENANT = "acme";

    /** The event recorded when the tenant is bound. */
    private static final String BIND_TENANT = "bind tenant acme";

    /** The event recorded when the tenant is released. */
    private static final String RELEASE_TENANT = "release tenant";

    /** The event recorded when the principal is released. */
    private static final String RELEASE_PRINCIPAL = "release principal";

    /** The event recorded for the command's own work. */
    private static final String WORK = "work";

    /** The configured principal the transport acts as. */
    private static final CliPrincipal OPERATOR = new CliPrincipal("operator", Set.of("PAYROLL"));

    /** What happened, in order. */
    private final List<String> events = new ArrayList<>();

    /** A tenant binder recording its binds and releases. */
    private final InboundTenantBinder tenantBinder = tenant -> {

        events.add("bind tenant " + tenant);
        return () -> events.add(RELEASE_TENANT);
    };

    /** A principal binder recording its binds and releases. */
    private final InboundPrincipalBinder principalBinder = principal -> {

        events.add("bind principal " + principal.name());
        return () -> events.add(RELEASE_PRINCIPAL);
    };

    @Test
    void shouldBindPrincipalAfterTenantAndReleaseItFirst() {

        try (InboundTenantBinder.Scope scope = tenantBinder.actingAs(principalBinder, OPERATOR).bind(TENANT)) {

            assertThat(scope).isNotNull();
            events.add(WORK);
        }

        assertThat(events).containsExactly(BIND_TENANT, "bind principal operator", WORK, RELEASE_PRINCIPAL,
            RELEASE_TENANT);
    }

    @Test
    void shouldBindNothingForUnconfiguredPrincipal() {

        try (InboundTenantBinder.Scope scope
            = tenantBinder.actingAs(principalBinder, CliPrincipal.anonymous()).bind(TENANT)) {

            assertThat(scope).isNotNull();
            events.add(WORK);
        }

        assertThat(events).containsExactly(BIND_TENANT, WORK, RELEASE_TENANT);
    }

    @Test
    void shouldBindRolelessPrincipalThatIsNamed() {

        assertThat(new MessagingPrincipal("ledger", Set.of()).configured()).isTrue();
        assertThat(new MessagingPrincipal("anonymous", Set.of("AUDIT")).configured()).isTrue();
        assertThat(MessagingPrincipal.anonymous().configured()).isFalse();
    }
}
