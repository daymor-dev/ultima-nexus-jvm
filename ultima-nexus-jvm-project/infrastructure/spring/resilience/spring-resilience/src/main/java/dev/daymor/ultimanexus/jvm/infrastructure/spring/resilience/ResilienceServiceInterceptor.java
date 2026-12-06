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

import java.util.Objects;
import java.util.function.Supplier;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.GuardedCallable;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;

/**
 * The AOP interceptor that runs each call to a guarded service through its
 * {@link ResilienceGate} — the seam that turns a {@code @Resilience} selection
 * into an enforced limit without changing the service's shape.
 *
 * <p>
 * The policy is resolved lazily on the first intercepted call rather than at
 * construction: the registrar wraps service beans while the context is still
 * being built, and reading configuration that early would force the properties
 * bean to initialise out of order. A policy with no limits short-circuits to a
 * plain {@code proceed()}, so an entity whose policy is undefined or inert pays
 * only one no-op hop.
 * </p>
 *
 * <p>
 * A method returning a {@link Mono} or {@link Flux} is guarded differently. Such
 * a method returns as soon as the pipeline is assembled — the work happens when
 * a subscriber arrives — so running assembly through the blocking gate would
 * hold a permit around a no-op and leave the real work unbounded. Those calls are
 * routed to {@link ReactiveResilienceGuard}, which holds the permit for the
 * subscription's lifetime and returns it on completion, error, or cancellation.
 * Both paths key permits on the policy name, so a blocking and a reactive caller
 * of the same policy draw on one shared allowance rather than two.
 * </p>
 *
 * {@snippet :
 * ProxyFactory factory = new ProxyFactory(serviceBean);
 * factory.addAdvice(new ResilienceServiceInterceptor(gate, reactiveGuard, () -> resolver.resolve("strict")));
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceGate
 * @since  0.9.0
 */
public final class ResilienceServiceInterceptor implements MethodInterceptor {

    /** The gate enforcing the policy on a blocking call. */
    private final ResilienceGate gate;

    /** The guard enforcing the policy on a reactive pipeline. */
    private final ReactiveResilienceGuard reactiveGuard;

    /** Supplies the resolved policy on first use. */
    private final Supplier<ResiliencePolicy> policySupplier;

    /** The resolved policy, cached after the first intercepted call. */
    private @Nullable ResiliencePolicy resolvedPolicy;

    /**
     * Creates the interceptor.
     *
     * @param gate           the gate enforcing the policy on a blocking call.
     * @param reactiveGuard  the guard enforcing the policy on a reactive pipeline.
     * @param policySupplier supplies the resolved policy lazily.
     */
    public ResilienceServiceInterceptor(
        final ResilienceGate gate, final ReactiveResilienceGuard reactiveGuard,
        final Supplier<ResiliencePolicy> policySupplier) {

        this.gate = Objects.requireNonNull(gate, "gate");
        this.reactiveGuard = Objects.requireNonNull(reactiveGuard, "reactiveGuard");
        this.policySupplier = Objects.requireNonNull(policySupplier, "policySupplier");
    }

    /**
     * Runs the intercepted call under the resolved policy.
     *
     * @param  invocation the intercepted service call.
     * @return            the service method's result, possibly {@code null}
     * @throws Throwable  the service's own failure, propagated unchanged
     */
    // PreserveStackTrace is suppressed deliberately: the wrapper is an internal transport
    // that exists only to carry a checked failure across the gate's unchecked boundary.
    // Rethrowing the original — not the wrapper — is what keeps the caller's exception
    // exactly what the service threw, which is the contract this interceptor must not break.
    @Override
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.PreserveStackTrace"
    })
    public @Nullable Object invoke(final MethodInvocation invocation) throws Throwable {

        final ResiliencePolicy resolved = policy();

        if (!resolved.hasAnyLimit()) {

            return invocation.proceed();
        }

        if (isReactive(invocation)) {

            return guardReactive(resolved, invocation.proceed());
        }

        try {

            return gate.call(resolved, proceedCallable(invocation));
        } catch (final GuardedInvocationException wrapper) {

            throw wrapper.originalCause();
        }
    }

    // A reactive method returns as soon as the pipeline is ASSEMBLED — the work happens on
    // subscribe. Wrapping assembly in the blocking gate would acquire and release the permit
    // around a no-op and leave the actual work unbounded, so the publisher itself is guarded
    // instead: the permit is held for the subscription's lifetime and returned on completion,
    // error, or cancellation. Both paths key their permits on the policy NAME, so a blocking
    // and a reactive caller of the same policy share one allowance.
    private @Nullable Object guardReactive(final ResiliencePolicy resolved, final @Nullable Object assembled) {

        if (assembled instanceof final Mono<?> mono) {

            return reactiveGuard.guard(resolved, mono);
        }

        if (assembled instanceof final Flux<?> flux) {

            return reactiveGuard.guard(resolved, flux);
        }
        return assembled;
    }

    private static boolean isReactive(final MethodInvocation invocation) {

        final Class<?> returnType = invocation.getMethod().getReturnType();

        return Mono.class.isAssignableFrom(returnType) || Flux.class.isAssignableFrom(returnType);
    }

    private ResiliencePolicy policy() {

        ResiliencePolicy current = resolvedPolicy;

        if (current == null) {

            current = policySupplier.get();
            resolvedPolicy = current;
        }
        return current;
    }

    // The gate's callable declares no checked exception, so a checked failure from the
    // service is wrapped to cross the lambda boundary and unwrapped by the caller-facing
    // proxy; unchecked failures and Errors propagate untouched.
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private static GuardedCallable<@Nullable Object> proceedCallable(final MethodInvocation invocation) {

        return () -> {

            try {

                return invocation.proceed();
            } catch (final RuntimeException | Error rethrow) {

                throw rethrow;
            } catch (final Throwable checked) {

                throw new GuardedInvocationException(checked);
            }
        };
    }
}
