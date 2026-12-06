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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Test-only {@link SecurityContextAccessor} that lets a test
 * programmatically switch the active principal's role set between
 * scenarios.
 *
 * <p>
 * Registered as a {@link Primary @Primary @Component} so it takes
 * precedence over the framework's default
 * {@code SpringSecurityContextAccessor} on the functional-test
 * classpath. The accessor stores the active role set in an
 * {@link AtomicReference} so each test method can assign a
 * caller-controlled role set without touching Spring Security's
 * thread-bound context.
 * </p>
 *
 * <p>
 * This is the right shape for proving the
 * {@code @RestrictedField} serializer-side wiring end-to-end
 * without requiring the application to opt in to a real
 * {@code SecurityFilterChain} or JWT decoder. It does not exercise
 * the authentication boundary itself — anonymous-rejection (401)
 * tests need the opt-in {@code SecurityFilterChain} module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RoleSwitchingSecurityContextAccessor implements SecurityContextAccessor {

    /** Sentinel principal name returned to consumers that ask. */
    private static final String TEST_PRINCIPAL = "test-principal";

    /** Active role set, mutated between scenarios via {@link #setRoles(Set)}. */
    private final AtomicReference<Set<String>> roles = new AtomicReference<>(Set.of());

    /**
     * Replaces the active role set for subsequent calls.
     *
     * @param newRoles the role names to grant
     */
    public void setRoles(final Set<String> newRoles) {

        roles.set(Set.copyOf(newRoles));
    }

    @Override
    public Optional<Principal> currentPrincipal() {

        return Optional.of(new Principal(TEST_PRINCIPAL, TEST_PRINCIPAL, roles.get(), Map.of()));
    }

    @Override
    public boolean hasRole(final String role) {

        return roles.get().contains(role);
    }

    @Override
    public Set<String> currentRoles() {

        return roles.get();
    }
}
