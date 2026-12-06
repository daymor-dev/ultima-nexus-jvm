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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience;

import java.io.Serial;
import java.util.Objects;

/**
 * Carries a guarded call's <em>checked</em> failure across the gate boundary,
 * which declares none.
 *
 * <p>
 * Purely an internal transport: {@link ResilienceServiceInterceptor} unwraps it
 * immediately and rethrows the original cause, so a caller never observes this
 * type. It exists because a service method may declare a checked exception the
 * neutral {@code GuardedCallable} deliberately does not — the gate guards
 * admission, and should not widen its own contract just to relay a failure it
 * has no opinion about.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     return gate.call(policy, callable);
 * } catch (GuardedInvocationException wrapper) {
 *
 *     throw wrapper.getCause();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceServiceInterceptor
 * @since  0.9.0
 */
public final class GuardedInvocationException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 5_128_774_930_611_845_206L;

    /** Null-check message for the wrapped cause. */
    private static final String CAUSE = "cause";

    /**
     * Wraps the guarded call's checked failure.
     *
     * @param cause the original checked failure; never {@code null}.
     */
    public GuardedInvocationException(final Throwable cause) {

        super(Objects.requireNonNull(cause, CAUSE));
    }

    /**
     * Returns the original failure this wrapper relays, never {@code null} —
     * the constructor rejects a null cause.
     *
     * @return the wrapped cause.
     */
    public Throwable originalCause() {

        return Objects.requireNonNull(super.getCause(), CAUSE);
    }
}
