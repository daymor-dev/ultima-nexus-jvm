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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Vendor-neutral representation of an authenticated principal.
 *
 * <p>
 * Carries the identifier, the display name, the granted role set,
 * and a free-form claims map. The framework's
 * {@link SecurityContextAccessor} returns instances of this record
 * regardless of the runtime backing — Spring Security's
 * {@code Authentication}, a JWT, a session cookie, or any other
 * mechanism. Application code that needs current-principal data
 * (authorization checks, audit fields, multi-tenancy filtering)
 * works against this record rather than the backing-framework
 * type.
 * </p>
 *
 * <p>
 * Roles and claims are defensively copied to immutable views in
 * the canonical constructor. Iteration order is preserved for
 * both — {@link LinkedHashSet} backs the role set,
 * {@link LinkedHashMap} backs the claims map.
 * </p>
 *
 * {@snippet :
 *
 * Principal principal = new Principal("user-123", "Alice", Set.of("USER", "AUDITOR"), Map.of("tenantId", "acme-corp"));
 *
 * if (principal.roles().contains("AUDITOR")) {
 *
 *     // ... reveal audit-only fields
 * }
 * }
 *
 * @param  id     the principal's unique identifier (e.g. JWT
 *                {@code sub} claim, OIDC user-id). Never empty.
 * @param  name   the principal's display name. Never empty.
 * @param  roles  the granted role set (insertion-ordered).
 * @param  claims the free-form claim map (insertion-ordered).
 * @author        Malcolm Rozé
 * @see           SecurityContextAccessor
 * @since         0.9.0
 */
public record Principal(String id, String name, Set<String> roles, Map<String, Object> claims) {

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the role set and claim map to
     * order-preserving immutable views.
     *
     * @param id     the principal's unique identifier
     * @param name   the principal's display name
     * @param roles  the granted roles
     * @param claims the principal's claims
     */
    public Principal {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(claims, "claims");
        roles = Collections.unmodifiableSet(new LinkedHashSet<>(roles));
        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    /**
     * Returns whether the principal carries the named role.
     *
     * @param  role the role to check
     * @return      {@code true} when the role is present
     */
    public boolean hasRole(final String role) {

        return roles.contains(role);
    }
}
