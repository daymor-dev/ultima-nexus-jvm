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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

/**
 * The port-boundary metrics {@link PersistenceBehavior} backend — times each
 * store round-trip at the output-port boundary and records it on the neutral
 * {@link MetricsRecorder}, so the database call's latency can be charted
 * distinctly from the use-case latency {@code @Observed} produces.
 *
 * <p>
 * Every wrapped call emits one {@link OperationMetricNames#PORT_DURATION} timer
 * sample tagged with the {@code port} bean name, the read/write {@code kind}, and
 * the {@code outcome} — {@code success} when the port returns, {@code failure}
 * when it throws (the duration is still recorded, then the exception propagates
 * unchanged). Tag values stay low-cardinality (a stable bean name, two kinds, two
 * outcomes), so the exported series count is bounded. The behavior is added to a
 * port's chain only when the entity opts in with
 * {@code @PersistencePolicy(portMetrics = true)} and a metrics backend is present;
 * otherwise the framework wires the {@code NoOpMetricsRecorder} and this behavior
 * is not constructed.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceBehavior metrics = new PortMetricsPersistenceBehavior(metricsRecorder);
 *
 * Company found = metrics.around(PersistenceOperationKind.READ, "companyOutputPort", () -> repository.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    MetricsRecorder
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
public final class PortMetricsPersistenceBehavior implements PersistenceBehavior {

    /** Tag key for the wrapped output-port bean name. */
    private static final String PORT_TAG = "port";

    /** Tag key for the read/write kind. */
    private static final String KIND_TAG = "kind";

    /** Tag key for the call outcome. */
    private static final String OUTCOME_TAG = "outcome";

    /** Outcome tag value for a port call that returned. */
    private static final String OUTCOME_SUCCESS = "success";

    /** Outcome tag value for a port call that threw. */
    private static final String OUTCOME_FAILURE = "failure";

    /** The neutral metrics recorder the samples are written to. */
    private final MetricsRecorder metricsRecorder;

    /**
     * Creates a port-metrics behavior writing to the given recorder.
     *
     * @param metricsRecorder the neutral metrics recorder (never the framework's
     *                        no-op when this behavior is constructed).
     */
    public PortMetricsPersistenceBehavior(final MetricsRecorder metricsRecorder) {

        this.metricsRecorder = Objects.requireNonNull(metricsRecorder, "metricsRecorder");
    }

    @Override
    @SuppressWarnings("checkstyle:IllegalThrows")
    public <T extends @Nullable Object> T around(
        final PersistenceOperationKind kind, final String portName, final PersistenceCallable<T> call)
        throws Exception {

        try (Sample sample = new Sample(portName, kind)) {

            final T result = call.call();
            sample.succeeded();
            return result;
        }
    }

    private void record(
        final String portName, final PersistenceOperationKind kind, final String outcome, final Duration elapsed) {

        final List<MetricTag> tags = List.of(MetricTag.of(PORT_TAG, portName),
            MetricTag.of(KIND_TAG, kind.name().toLowerCase(Locale.ROOT)), MetricTag.of(OUTCOME_TAG, outcome));
        metricsRecorder.record(OperationMetricNames.PORT_DURATION, elapsed, tags);
    }

    /**
     * A single timed port call — records the elapsed duration and outcome on
     * {@link #close()}, so try-with-resources measures the whole attempt whether
     * it returns or throws without a {@code finally} block.
     */
    private final class Sample implements AutoCloseable {

        /** The wrapped output-port bean name. */
        private final String portName;

        /** The read/write kind of the timed call. */
        private final PersistenceOperationKind kind;

        /** The start timestamp in nanoseconds. */
        private final long startNanos = System.nanoTime();

        /** The outcome, flipped to success only when the call returns. */
        private String outcome = OUTCOME_FAILURE;

        Sample(final String portName, final PersistenceOperationKind kind) {

            this.portName = portName;
            this.kind = kind;
        }

        void succeeded() {

            outcome = OUTCOME_SUCCESS;
        }

        @Override
        public void close() {

            record(portName, kind, outcome, Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }
}
