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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InboundOwnershipScope}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InboundOwnershipScopeTest {

    /** The subject the principal is known by. */
    private static final String IMPORTER = "importer";

    /** The role the principal holds. */
    private static final String COURIER = "COURIER";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** A policy owning rows by an {@code owner} property, shared rows readable by everyone. */
    private static final OwnershipPolicy POLICY = OwnershipPolicy.direct(OWNER, OWNER, List.of("DISPATCHER"), true, "");

    @Test
    void shouldResolveTheConfiguredPrincipalsOwnScope() {

        final OwnershipScope scope
            = InboundOwnershipScope.of(POLICY, new MessagingPrincipal(IMPORTER, Set.of(COURIER)));

        assertThat(scope).isEqualTo(POLICY.scopeFor(IMPORTER, Set.of(COURIER)));
        assertThat(scope.boundOwner()).contains(IMPORTER);
    }

    @Test
    void shouldResolveTheAnonymousScopeWhenNoPrincipalIsConfigured() {

        final OwnershipScope scope = InboundOwnershipScope.of(POLICY, MessagingPrincipal.anonymous());

        assertThat(scope).isEqualTo(POLICY.anonymousScope());
    }
}
