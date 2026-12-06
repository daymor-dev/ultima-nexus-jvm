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

package dev.daymor.ultimanexus.jvm.application.contract.metrics;

import java.time.Duration;
import java.util.List;

/**
 * Vendor-neutral port for recording per-operation business metrics —
 * the counts, batch sizes, and durations that the generated hexagonal
 * stack emits so a production deployment can chart created/updated/
 * deleted rates, bulk batch sizes, and async-job latency.
 *
 * <p>
 * This is the metrics peer of the framework's tracing/observation
 * pillar: {@code @Observed} produces a generic per-method span+timer,
 * whereas {@code MetricsRecorder} records the <em>business</em> event
 * ("a company was created", "a bulk of 250 rows was saved"). The
 * contract carries no Micrometer import; the Spring binding adapts
 * it to a {@code MeterRegistry}, and a future non-Spring base supplies
 * its own binding. When no metrics backend is present the framework
 * wires a no-op implementation so generated code never branches on
 * nullability.
 * </p>
 *
 * <p>
 * Tag <strong>values</strong> must stay low-cardinality (entity,
 * operation, outcome) — never an entity id — so the exported time
 * series count remains bounded.
 * </p>
 *
 * {@snippet :
 * MetricsRecorder metrics = injectedBean;
 *
 * metrics.increment(OperationMetricNames.OPERATION_COUNT,
 *     List.of(MetricTag.of("entity", "company"), MetricTag.of("operation", "save")));
 *
 * metrics.record(OperationMetricNames.ASYNC_JOB_DURATION, Duration.ofMillis(42),
 *     List.of(MetricTag.of("entity", "company"), MetricTag.of("operation", "save")));
 * }
 *
 * @author Malcolm Rozé
 * @see    OperationMetricNames
 * @see    MetricTag
 * @since  0.9.0
 */
public interface MetricsRecorder {

    /**
     * Increments the named counter by one.
     *
     * @param name the metric name (see
     *             {@link OperationMetricNames}).
     * @param tags the low-cardinality dimensions to attach.
     */
    void increment(String name, List<MetricTag> tags);

    /**
     * Increments the named counter by the given amount — used for
     * batch sizes (e.g. add the row count of a bulk save).
     *
     * @param name   the metric name.
     * @param amount the amount to add; may be zero, never negative.
     * @param tags   the low-cardinality dimensions to attach.
     */
    void increment(String name, double amount, List<MetricTag> tags);

    /**
     * Records a duration sample on the named timer.
     *
     * @param name     the metric name.
     * @param duration the elapsed time to record.
     * @param tags     the low-cardinality dimensions to attach.
     */
    void record(String name, Duration duration, List<MetricTag> tags);

    /**
     * Records a numeric distribution sample on the named summary —
     * used for batch sizes when a distribution (not a running total)
     * is wanted.
     *
     * @param name  the metric name.
     * @param value the sample value to record.
     * @param tags  the low-cardinality dimensions to attach.
     */
    void summary(String name, double value, List<MetricTag> tags);
}
