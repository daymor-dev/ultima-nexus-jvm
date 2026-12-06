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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Resolves the ownership scope a reactive message consumer acts in from its configured principal.
 *
 * <p>
 * The reactive web transport resolves the scope per request from the authenticated caller. A broker message carries
 * no caller, so the scope comes from the configured {@link InboundPrincipal}, which never changes while the
 * application runs and is therefore resolved once. A principal that was never configured owns nothing and reaches
 * only what the policy shares, as an anonymous caller would.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipScope scope = InboundOwnershipScope.of(policy, new MessagingPrincipal("importer", Set.of("COURIER")));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class InboundOwnershipScope {

    private InboundOwnershipScope() {

        // Not instantiable
    }

    /**
     * Returns the scope the principal acts in on the entity declaring the policy.
     *
     * @param  policy    what the entity declared, never {@code null}.
     * @param  principal the configured principal, never {@code null}.
     * @return           the principal's scope, or the anonymous one when the principal is not configured.
     */
    public static OwnershipScope of(final OwnershipPolicy policy, final InboundPrincipal principal) {

        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(principal, "principal");

        if (!principal.configured()) {

            return policy.anonymousScope();
        }
        return policy.scopeFor(principal.name(), principal.roles());
    }
}
