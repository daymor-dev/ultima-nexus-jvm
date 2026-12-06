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

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;

/**
 * Applies a {@link ResiliencePolicy} to a reactive pipeline — the peer of the
 * imperative gate for the WebFlux stack.
 *
 * <p>
 * The reactive path needs its own guard rather than reusing the blocking one:
 * an event-loop thread must never block waiting for a permit, so the wait is
 * modelled as a deferred acquisition on a bounded-elastic worker and the
 * pipeline is composed around it. Crucially, a reactive call that outruns its
 * budget is genuinely <em>cancelled</em> — unlike the imperative case, where an
 * in-flight call cannot be interrupted safely — so the permit is released and
 * the downstream work actually stops.
 * </p>
 *
 * <p>
 * The permit is acquired and released through {@code usingWhen}, whose cleanup
 * runs on completion, error, <em>and</em> cancellation alike. That matters most
 * for the timeout and client-disconnect cases: those cancel the pipeline, and a
 * permit leaked there would shrink the bulkhead on every occurrence until it
 * admitted nothing.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveResilienceGuard guard = new ReactiveResilienceGuard();
 *
 * Mono<Order> guarded = guard.guard(policy, orderService.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    ResiliencePolicy
 * @since  0.9.0
 */
public final class ReactiveResilienceGuard {

    /** Null-check message for the policy argument. */
    private static final String POLICY = "policy";

    /** Null-check message for the guarded pipeline argument. */
    private static final String SOURCE = "source";

    /** One permit set per policy name, created on first use. */
    private final Map<String, Semaphore> permits = new ConcurrentHashMap<>();

    /**
     * Guards a single-valued pipeline with the policy's limits.
     *
     * @param  <T>    the emitted type.
     * @param  policy the limits to enforce.
     * @param  source the pipeline to guard.
     * @return        the guarded pipeline.
     */
    public <T> Mono<T> guard(final ResiliencePolicy policy, final Mono<T> source) {

        Objects.requireNonNull(policy, POLICY);
        Objects.requireNonNull(source, SOURCE);

        if (!policy.bounded()) {

            return timed(policy, source);
        }
        return Mono.usingWhen(acquire(policy), permit -> timed(policy, source),
            permit -> Mono.fromRunnable(() -> release(policy)));
    }

    /**
     * Guards a multi-valued pipeline with the policy's limits.
     *
     * @param  <T>    the emitted type.
     * @param  policy the limits to enforce.
     * @param  source the pipeline to guard.
     * @return        the guarded pipeline.
     */
    public <T> Flux<T> guard(final ResiliencePolicy policy, final Flux<T> source) {

        Objects.requireNonNull(policy, POLICY);
        Objects.requireNonNull(source, SOURCE);

        if (!policy.bounded()) {

            return timed(policy, source);
        }
        return Flux.usingWhen(acquire(policy), permit -> timed(policy, source),
            permit -> Mono.fromRunnable(() -> release(policy)));
    }

    private Mono<Boolean> acquire(final ResiliencePolicy policy) {

        return Mono.fromCallable(() -> acquireBlocking(policy)).subscribeOn(Schedulers.boundedElastic());
    }

    private Boolean acquireBlocking(final ResiliencePolicy policy) {

        final Semaphore semaphore = semaphoreFor(policy);
        final Duration acquireTimeout = policy.acquireTimeout();

        try {

            final boolean acquired;

            if (acquireTimeout.isZero()) {

                acquired = semaphore.tryAcquire();
            } else {

                acquired = semaphore.tryAcquire(acquireTimeout.toNanos(), TimeUnit.NANOSECONDS);
            }

            if (!acquired) {

                throw new OperationOverloadedException(policy.name(), acquireTimeout);
            }
            return Boolean.TRUE;
        } catch (final InterruptedException e) {

            Thread.currentThread().interrupt();
            throw new OperationOverloadedException(policy.name(), acquireTimeout, e);
        }
    }

    private void release(final ResiliencePolicy policy) {

        semaphoreFor(policy).release();
    }

    private Semaphore semaphoreFor(final ResiliencePolicy policy) {

        return permits.computeIfAbsent(policy.name(), name -> new Semaphore(policy.maxConcurrent(), true));
    }

    private static <T> Mono<T> timed(final ResiliencePolicy policy, final Mono<T> source) {

        if (!policy.timed()) {

            return source;
        }
        return source.timeout(policy.callTimeout(),
            Mono.error(() -> new OperationTimedOutException(policy.name(), policy.callTimeout())));
    }

    private static <T> Flux<T> timed(final ResiliencePolicy policy, final Flux<T> source) {

        if (!policy.timed()) {

            return source;
        }
        return source.timeout(policy.callTimeout(),
            Flux.error(() -> new OperationTimedOutException(policy.name(), policy.callTimeout())));
    }
}
