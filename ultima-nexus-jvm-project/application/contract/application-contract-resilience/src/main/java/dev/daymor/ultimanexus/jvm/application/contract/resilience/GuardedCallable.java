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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import org.jspecify.annotations.Nullable;

/**
 * A single guarded operation invocation a {@link ResilienceGate} admits — a
 * deferred call to the real operation that the gate may run, shed, or abandon
 * at its time budget.
 *
 * <p>
 * It is the neutral equivalent of a {@link java.util.function.Supplier} whose
 * {@code call} yields the operation's return value (which may be {@code null} —
 * a {@code findById} legitimately returns {@code null} for a missing row).
 * </p>
 *
 * <p>
 * It deliberately declares no checked exception. The operation it defers is an
 * already-dispatched application call, which signals failure with unchecked
 * exceptions; the gate propagates those unchanged, so a caller sees the
 * original failure rather than a resilience wrapper — and neither the gate nor
 * its callers need a {@code try} that catches a type broad enough to hide a
 * real bug.
 * </p>
 *
 * {@snippet :
 *
 * GuardedCallable<Order> call = () -> service.findById(id);
 *
 * Order result = gate.call(policy, call);
 * }
 *
 * @param  <T> the operation's return type
 * @author     Malcolm Rozé
 * @see        ResilienceGate
 * @since      0.9.0
 */
@FunctionalInterface
public interface GuardedCallable<T extends @Nullable Object> {

    /**
     * Invokes the guarded operation.
     *
     * @return the operation's result, which may be {@code null}
     */
    T call();
}
