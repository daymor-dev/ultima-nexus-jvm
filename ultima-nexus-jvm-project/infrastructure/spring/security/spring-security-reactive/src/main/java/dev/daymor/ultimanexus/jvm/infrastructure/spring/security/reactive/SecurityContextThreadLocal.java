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

import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ThreadLocalAccessor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.SecurityContext;
import reactor.core.publisher.Mono;

/**
 * Finds the security context Reactor's propagation hook left on this thread.
 *
 * <p>
 * Spring Security registers a {@link ThreadLocalAccessor} keyed on
 * {@link SecurityContext} that holds a {@code Mono<SecurityContext>}, and
 * Reactor's automatic context propagation populates it around each operator.
 * Reading it back is the only way to answer "who is acting" synchronously on a
 * reactive stack; the accessor's own thread-local field is private, so it is
 * reached through the registry that owns it.
 * </p>
 *
 * <p>
 * Looked up on every call rather than cached, because the registry is global and
 * mutable: a later registration replaces the accessor for a key, and a cached
 * reference would go on reading a holder nothing writes to any more.
 * </p>
 *
 * {@snippet :
 *
 * final Mono<SecurityContext> pending = SecurityContextThreadLocal.current();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSecurityContextAccessor
 * @since  0.9.0
 */
final class SecurityContextThreadLocal {

    private SecurityContextThreadLocal() {

        // Not instantiable
    }

    /**
     * Whether an accessor for the security context is registered at all.
     *
     * @return {@code true} when the propagation machinery is present.
     */
    static boolean isRegistered() {

        return accessor() != null;
    }

    /**
     * The security context bound to this thread, or {@code null} when none is.
     *
     * @return the pending context, or {@code null}.
     */
    @SuppressWarnings("unchecked")
    static @Nullable Mono<SecurityContext> current() {

        final ThreadLocalAccessor<?> accessor = accessor();

        if (accessor == null) {

            return null;
        }

        if (accessor.getValue() instanceof final Mono<?> pending) {

            return (Mono<SecurityContext>) pending;
        }
        return null;
    }

    private static @Nullable ThreadLocalAccessor<?> accessor() {

        for (final ThreadLocalAccessor<?> candidate: ContextRegistry.getInstance().getThreadLocalAccessors()) {

            if (SecurityContext.class.equals(candidate.key())) {

                return candidate;
            }
        }
        return null;
    }
}
