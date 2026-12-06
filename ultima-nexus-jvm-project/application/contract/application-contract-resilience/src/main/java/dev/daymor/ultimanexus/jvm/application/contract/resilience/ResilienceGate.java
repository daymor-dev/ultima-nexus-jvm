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
 * The vendor-neutral seam that admits, sheds, or times out a call to a guarded
 * operation — the inbound peer of the persistence-behavior SPI, applied at the
 * operation boundary rather than around the store.
 *
 * <p>
 * A gate enforces one {@link ResiliencePolicy}: it admits a call while the
 * bulkhead has room, waits up to the policy's acquire timeout when it does not,
 * sheds the call with {@link OperationOverloadedException} once that wait
 * expires, and abandons an admitted call with
 * {@link OperationTimedOutException} when it outruns its budget. Because the
 * gate sits at the operation boundary — not inside a transport — one
 * implementation protects every input transport uniformly: REST, messaging,
 * CLI, and the reactive stack all reach the same guarded operation.
 * </p>
 *
 * <p>
 * This interface is plain Java with no framework dependency, so an application
 * can guard a call without Spring on the classpath, and a backend is free to
 * implement it over whatever primitive it prefers — a JDK semaphore, a
 * container's managed pool, or a dedicated fault-tolerance library. The
 * framework ships a JDK-only implementation as the default; naming a different
 * gate bean replaces it wholesale.
 * </p>
 *
 * {@snippet :
 *
 * ResilienceGate gate = new SemaphoreResilienceGate();
 *
 * ResiliencePolicy policy = new ResiliencePolicy("strict", 8, Duration.ofMillis(50), Duration.ofSeconds(2));
 *
 * Order order = gate.call(policy, () -> service.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    ResiliencePolicy
 * @see    GuardedCallable
 * @since  0.9.0
 */
public interface ResilienceGate {

    /**
     * Runs the operation under the policy's limits.
     *
     * <p>
     * The guarded operation is an already-dispatched application call, so it
     * signals failure with unchecked exceptions and this method declares no
     * checked exception — a caller writes
     * {@code gate.call(policy, () -> service.findById(id))} with no
     * {@code try}. An interruption while waiting for a permit surfaces as
     * {@link OperationOverloadedException} with the thread's interrupt flag
     * restored: from the caller's point of view the call was never admitted.
     * </p>
     *
     * @param  <T>                          the operation's return type
     * @param  policy                       the limits to enforce; never
     *                                      {@code null}
     * @param  operation                    the deferred operation call; never
     *                                      {@code null}
     * @return                              the operation's result, which may
     *                                      be {@code null}
     * @throws OperationOverloadedException when no permit became available
     *                                      within the policy's acquire timeout
     * @throws OperationTimedOutException   when the admitted call outran the
     *                                      policy's call timeout
     */
    <T extends @Nullable Object> T call(ResiliencePolicy policy, GuardedCallable<T> operation);
}
