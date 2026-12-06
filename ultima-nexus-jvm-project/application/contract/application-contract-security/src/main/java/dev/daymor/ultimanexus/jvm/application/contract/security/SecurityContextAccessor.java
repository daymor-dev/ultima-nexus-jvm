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

import java.util.Optional;
import java.util.Set;

/**
 * Vendor-neutral SPI exposing the currently-authenticated
 * principal to the application layer.
 *
 * <p>
 * Implementations bridge the backing security framework — Spring
 * Security's {@code SecurityContextHolder}, a JWT decoder, a
 * session store, or a test stub — to a stable {@link Principal}
 * record. Application code requiring the current principal
 * resolves a single bean of this type via constructor injection
 * rather than reaching into Spring Security directly. The
 * indirection keeps the hexagonal-architecture inward-dependency
 * rule intact (the application layer never imports
 * {@code org.springframework.*}).
 * </p>
 *
 * <p>
 * {@link #currentPrincipal()} returns {@link Optional#empty()}
 * when no principal is bound to the current thread — typically on
 * the framework's public unauthenticated endpoints (actuator
 * {@code /health}, an anonymous read API, or a test that did not
 * configure a security context).
 * </p>
 *
 * {@snippet :
 *
 * SecurityContextAccessor accessor = injectedBean;
 *
 * if (accessor.hasRole("ADMIN")) {
 *
 *     // ... privileged path
 * }
 * accessor.currentPrincipal().ifPresent(principal -> log.info("Acting as {}", principal.name()));
 * }
 *
 * @author Malcolm Rozé
 * @see    Principal
 * @since  0.9.0
 */
public interface SecurityContextAccessor {

    /**
     * Returns the current principal, or {@link Optional#empty()}
     * when the request is anonymous.
     *
     * @return the current principal
     */
    Optional<Principal> currentPrincipal();

    /**
     * Returns whether the current principal carries the named
     * role. Returns {@code false} when no principal is bound.
     *
     * @param  role the role to check
     * @return      {@code true} when the principal is authenticated and
     *              carries the role
     */
    boolean hasRole(String role);

    /**
     * Returns the current principal's role set, or an empty set
     * when no principal is bound.
     *
     * @return the granted roles
     */
    Set<String> currentRoles();
}
