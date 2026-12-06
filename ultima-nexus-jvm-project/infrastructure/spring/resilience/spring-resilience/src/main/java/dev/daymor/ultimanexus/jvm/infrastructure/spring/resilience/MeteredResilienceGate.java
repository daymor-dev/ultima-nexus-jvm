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

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.GuardedCallable;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;

/**
 * A {@link ResilienceGate} decorator that records what the guard actually did —
 * admitted a call, shed it, or abandoned it at its budget — so saturation is
 * visible before it becomes an outage.
 *
 * <p>
 * Saturation is the signal that matters operationally: a rising shed count says
 * the limit is now binding, and a rising timeout count says calls are getting
 * slower rather than more numerous. Those are different problems with different
 * fixes, so they are counted separately, each tagged with the policy that made
 * the decision.
 * </p>
 *
 * <p>
 * The decorator delegates the actual admission to any gate — the framework's
 * JDK-only default or an application-supplied one — so metrics compose with a
 * replaced backend rather than being tied to one implementation.
 * </p>
 *
 * {@snippet :
 *
 * ResilienceGate gate = new MeteredResilienceGate(new SemaphoreResilienceGate(), metricsRecorder);
 *
 * Order order = gate.call(policy, () -> service.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceGate
 * @since  0.9.0
 */
public final class MeteredResilienceGate implements ResilienceGate {

    /** Counter incremented once per call the gate admitted. */
    public static final String ADMITTED_METRIC = "ultimanexus.resilience.admitted";

    /** Counter incremented once per call shed because no permit was free. */
    public static final String SHED_METRIC = "ultimanexus.resilience.shed";

    /** Counter incremented once per admitted call abandoned at its budget. */
    public static final String TIMED_OUT_METRIC = "ultimanexus.resilience.timed.out";

    /** Tag key naming the policy that made the decision. */
    private static final String POLICY_TAG = "policy";

    /** The gate performing the actual admission. */
    private final ResilienceGate delegate;

    /** The neutral metrics seam the outcomes are recorded through. */
    private final MetricsRecorder metrics;

    /**
     * Creates a metered gate over the given delegate.
     *
     * @param delegate the gate performing the actual admission.
     * @param metrics  the neutral metrics seam.
     */
    public MeteredResilienceGate(final ResilienceGate delegate, final MetricsRecorder metrics) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    /**
     * Runs the operation under the policy, counting the outcome.
     *
     * @param  <T>                          the operation's return type
     * @param  policy                       the limits to enforce.
     * @param  operation                    the deferred operation call.
     * @return                              the operation's result, possibly
     *                                      {@code null}
     * @throws OperationOverloadedException when the call was shed
     * @throws OperationTimedOutException   when the call outran its budget
     */
    @Override
    public <T extends @Nullable Object> T call(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

        final List<MetricTag> tags = List.of(new MetricTag(POLICY_TAG, policy.name()));

        try {

            final T result = delegate.call(policy, operation);
            metrics.increment(ADMITTED_METRIC, tags);
            return result;
        } catch (final OperationOverloadedException shed) {

            metrics.increment(SHED_METRIC, tags);
            throw shed;
        } catch (final OperationTimedOutException timedOut) {

            metrics.increment(TIMED_OUT_METRIC, tags);
            throw timedOut;
        }
    }
}
