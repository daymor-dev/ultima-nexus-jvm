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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * A caller whose validated claims are fixed, {@code null} for nobody authenticated.
 *
 * @param  claims the caller's claims, {@code null} for nobody authenticated.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record FixedCaller(@Nullable Map<String, Object> claims) implements SecurityContextAccessor {

    @Override
    public Optional<Principal> currentPrincipal() {

        return Optional.ofNullable(claims).map(values -> new Principal("alice", "Alice", Set.of(), values));
    }

    @Override
    public boolean hasRole(final String role) {

        return false;
    }

    @Override
    public Set<String> currentRoles() {

        return Set.of();
    }
}
