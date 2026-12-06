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

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;

/**
 * The framework's default {@link ResilienceGate} — a JDK-only bulkhead built on
 * {@link Semaphore}, holding one permit set per named policy.
 *
 * <p>
 * A semaphore bulkhead bounds concurrency without owning any threads: the call
 * runs on the caller's own thread once it holds a permit. That is what makes it
 * the right default on a virtual-thread runtime, where the point of the limit is
 * to protect a downstream resource rather than to ration platform threads — a
 * thread-pool bulkhead would hand the work to a foreign thread, losing the
 * caller's context and capping throughput at the pool size.
 * </p>
 *
 * <p>
 * Permits are fair, so a burst is admitted in arrival order and no caller is
 * starved by a steady stream of newcomers. A call that cannot take a permit
 * within the policy's acquire timeout is shed with
 * {@link OperationOverloadedException} rather than queued indefinitely.
 * </p>
 *
 * <p>
 * The call timeout is enforced without a watchdog thread: the gate records the
 * budget before running the operation and raises
 * {@link OperationTimedOutException} when the call returns late. An
 * <em>already-running</em> imperative call cannot be interrupted safely from
 * outside without risking a half-applied write, so this gate bounds what the
 * caller waits for rather than killing work mid-flight. A reactive pipeline,
 * which is cancellable, is abandoned at the budget by the reactive gate
 * instead.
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
 * @see    ResilienceGate
 * @since  0.9.0
 */
public final class SemaphoreResilienceGate implements ResilienceGate {

    /** One permit set per policy name, created on first use. */
    private final Map<String, Semaphore> permits = new ConcurrentHashMap<>();

    /**
     * Runs the operation under the policy's concurrency bound and time budget.
     *
     * @param  <T>                          the operation's return type
     * @param  policy                       the limits to enforce.
     * @param  operation                    the deferred operation call.
     * @return                              the operation's result, possibly
     *                                      {@code null}
     * @throws OperationOverloadedException when no permit became available in
     *                                      time
     * @throws OperationTimedOutException   when the call outran its budget
     */
    @Override
    public <T extends @Nullable Object> T call(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(operation, "operation");

        if (!policy.bounded()) {

            return runTimed(policy, operation);
        }
        final Semaphore semaphore
            = permits.computeIfAbsent(policy.name(), name -> new Semaphore(policy.maxConcurrent(), true));

        if (!acquire(semaphore, policy)) {

            throw new OperationOverloadedException(policy.name(), policy.acquireTimeout());
        }

        try {

            return runTimed(policy, operation);
        } finally {

            semaphore.release();
        }
    }

    // An interrupted wait is reported as a shed call, not propagated: the caller never
    // held a permit, so "not admitted" is the honest outcome. The flag is restored so
    // the surrounding request can still observe the cancellation.
    private static boolean acquire(final Semaphore semaphore, final ResiliencePolicy policy) {

        final Duration acquireTimeout = policy.acquireTimeout();

        if (acquireTimeout.isZero()) {

            return semaphore.tryAcquire();
        }

        try {

            return semaphore.tryAcquire(acquireTimeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            throw new OperationOverloadedException(policy.name(), acquireTimeout, e);
        }
    }

    private static <
        T extends @Nullable Object> T runTimed(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

        if (!policy.timed()) {

            return operation.call();
        }
        final long startedAt = System.nanoTime();
        final T result = operation.call();

        if (System.nanoTime() - startedAt > policy.callTimeout().toNanos()) {

            throw new OperationTimedOutException(policy.name(), policy.callTimeout());
        }
        return result;
    }
}
