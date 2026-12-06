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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.GuardedCallable;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.SemaphoreResilienceGate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MeteredResilienceGate} proving each outcome is counted
 * under its own metric and tagged with the deciding policy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MeteredResilienceGateTest {

    /** The policy name used across the tests. */
    private static final String STRICT = "strict";

    /** The result returned by the guarded operation. */
    private static final String RESULT = "ok";

    /** Records every metric the gate emits. */
    private final RecordingMetrics metrics = new RecordingMetrics();

    @Test
    void shouldCountTheAdmittedCallWhenTheOperationSucceeds() {

        final ResilienceGate gate = new MeteredResilienceGate(new SemaphoreResilienceGate(), metrics);

        final String result = gate.call(ResiliencePolicy.inert(), () -> RESULT);

        assertThat(result).isEqualTo(RESULT);
        assertThat(metrics.names()).containsExactly(MeteredResilienceGate.ADMITTED_METRIC);
    }

    @Test
    void shouldTagTheOutcomeWithTheDecidingPolicy() {

        final ResilienceGate gate = new MeteredResilienceGate(new SemaphoreResilienceGate(), metrics);
        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);

        gate.call(policy, () -> RESULT);

        assertThat(metrics.tags()).containsExactly(new MetricTag("policy", STRICT));
    }

    @Test
    void shouldCountTheShedCallWhenTheDelegateRejects() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ZERO);
        final ResilienceGate gate = new MeteredResilienceGate(new AlwaysShedGate(), metrics);

        assertThatThrownBy(() -> gate.call(policy, () -> RESULT)).isInstanceOf(OperationOverloadedException.class);

        assertThat(metrics.names()).containsExactly(MeteredResilienceGate.SHED_METRIC);
    }

    @Test
    void shouldCountTheTimedOutCallWhenTheDelegateAbandonsIt() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, 1, Duration.ZERO, Duration.ofSeconds(1));
        final ResilienceGate gate = new MeteredResilienceGate(new AlwaysTimeOutGate(), metrics);

        assertThatThrownBy(() -> gate.call(policy, () -> RESULT)).isInstanceOf(OperationTimedOutException.class);

        assertThat(metrics.names()).containsExactly(MeteredResilienceGate.TIMED_OUT_METRIC);
    }

    @Test
    void shouldNotCountAnyOutcomeWhenTheOperationItselfFails() {

        final ResilienceGate gate = new MeteredResilienceGate(new SemaphoreResilienceGate(), metrics);

        assertThatThrownBy(() -> gate.call(ResiliencePolicy.inert(), () -> {

            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(metrics.names()).isEmpty();
    }

    /**
     * A gate that always sheds, standing in for a saturated bulkhead.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class AlwaysShedGate implements ResilienceGate {

        @Override
        public <T> T call(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

            throw new OperationOverloadedException(policy.name(), policy.acquireTimeout());
        }
    }

    /**
     * A gate that always reports a timeout, standing in for a slow call.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class AlwaysTimeOutGate implements ResilienceGate {

        @Override
        public <T> T call(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

            throw new OperationTimedOutException(policy.name(), policy.callTimeout());
        }
    }

    /**
     * Captures the metric names and tags the gate records.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class RecordingMetrics implements MetricsRecorder {

        /** The recorded metric names, in emission order. */
        private final List<String> recordedNames = new ArrayList<>();

        /** The recorded tags, in emission order. */
        private final List<MetricTag> recordedTags = new ArrayList<>();

        @Override
        public void increment(final String name, final List<MetricTag> metricTags) {

            recordedNames.add(name);
            recordedTags.addAll(metricTags);
        }

        @Override
        public void increment(final String name, final double amount, final List<MetricTag> metricTags) {

            increment(name, metricTags);
        }

        @Override
        public void summary(final String name, final double value, final List<MetricTag> metricTags) {

            increment(name, metricTags);
        }

        @Override
        public void record(final String name, final Duration duration, final List<MetricTag> metricTags) {

            increment(name, metricTags);
        }

        List<String> names() {

            return List.copyOf(recordedNames);
        }

        List<MetricTag> tags() {

            return List.copyOf(recordedTags);
        }
    }
}
