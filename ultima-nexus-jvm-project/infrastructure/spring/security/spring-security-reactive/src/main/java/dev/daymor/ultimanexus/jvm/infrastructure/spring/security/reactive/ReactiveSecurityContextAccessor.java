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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;

/**
 * Reads the acting principal from the Reactor context, so the framework's
 * security seam answers on WebFlux.
 *
 * <p>
 * The servlet adapter reads {@code SecurityContextHolder}, a thread-local. A
 * reactive request is not pinned to a thread, so that holder is empty for the
 * whole request and every reader of the seam — field-level authorization,
 * principal-stamped log records, export naming — silently behaves as though
 * nobody were signed in. Reading the reactive carrier instead is what makes the
 * two stacks agree.
 * </p>
 *
 * <p>
 * The value is taken from the {@code ThreadLocalAccessor} Spring Security
 * registers for {@link SecurityContext}, not by subscribing to
 * {@link ReactiveSecurityContextHolder#getContext()}. Both reach the same
 * context, but only the accessor's value is already resolved on the calling
 * thread: subscribing afresh would start a new subscription whose context is
 * empty, and blocking on it would park a request thread — the two ways this
 * class could look correct and not be. Reactor's automatic context propagation
 * is what puts the value there, and
 * {@link #hasAutomaticContextPropagation()} reports whether it is switched on,
 * because with it off this accessor reads nothing and the caller must know that
 * rather than be told no-one is acting.
 * </p>
 *
 * {@snippet :
 * final SecurityContextAccessor accessor = new ReactiveSecurityContextAccessor();
 *
 * if (accessor.hasRole("ADMIN")) {
 *
 *     // ... privileged path, reached from inside a reactive operator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AuthenticationPrincipals
 * @since  0.9.0
 */
public class ReactiveSecurityContextAccessor implements SecurityContextAccessor {

    @Override
    public Optional<Principal> currentPrincipal() {

        final SecurityContext context = resolvedContext();

        if (context == null) {

            return Optional.empty();
        }
        return AuthenticationPrincipals.toPrincipal(context.getAuthentication());
    }

    @Override
    public boolean hasRole(final String role) {

        return currentPrincipal().map(principal -> principal.hasRole(role)).orElse(false);
    }

    @Override
    public Set<String> currentRoles() {

        return currentPrincipal().map(Principal::roles).orElseGet(Set::of);
    }

    /**
     * Whether the hook that makes this accessor able to see anything is enabled.
     *
     * <p>
     * Exposed so the wiring can refuse to start rather than serve an application
     * whose every request looks anonymous. Without automatic context propagation
     * the Reactor context never reaches the calling thread, and an accessor that
     * always answers "nobody" is indistinguishable from an application with no
     * users.
     * </p>
     *
     * @return {@code true} when a security context can reach this thread.
     */
    public static boolean hasAutomaticContextPropagation() {

        return SecurityContextThreadLocal.isRegistered();
    }

    // Already-resolved or nothing: getNow returns the value the propagation hook placed on this
    // thread and never waits, so a caller on an event loop cannot stall here.
    private static @Nullable SecurityContext resolvedContext() {

        final Mono<SecurityContext> pending = SecurityContextThreadLocal.current();

        if (pending == null) {

            return null;
        }
        final CompletableFuture<SecurityContext> resolved = pending.toFuture();

        if (!resolved.isDone() || resolved.isCompletedExceptionally()) {

            return null;
        }
        return resolved.getNow(null);
    }
}
