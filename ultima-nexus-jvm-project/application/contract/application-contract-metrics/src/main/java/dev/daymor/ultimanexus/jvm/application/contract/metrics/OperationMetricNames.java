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

/**
 * Canonical names for the per-operation business metrics the
 * generated stack records through {@link MetricsRecorder}.
 *
 * <p>
 * Every name is namespaced under {@code ultima-nexus.operation.*} so
 * the framework's business metrics are easy to select alongside (and
 * distinct from) the generic {@code ultima-nexus.crud} observation
 * timer and Spring's own {@code http.server.requests}. The entity and
 * operation ride as {@link MetricTag tag dimensions}, never baked into
 * the name, so one dashboard query spans every entity.
 * </p>
 *
 * {@snippet :
 *
 * String created = OperationMetricNames.OPERATION_COUNT;       // ultima-nexus.operation.count
 *
 * String batch = OperationMetricNames.BULK_BATCH_SIZE;         // ultima-nexus.operation.bulk.size
 *
 * String async = OperationMetricNames.ASYNC_JOB_DURATION;      // ultima-nexus.operation.async.duration
 * }
 *
 * @author Malcolm Rozé
 * @see    MetricsRecorder
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class OperationMetricNames {

    /**
     * Counter incremented once per successful write operation
     * (save / update / patch / delete / restore). The
     * {@code operation} and {@code entity} tags distinguish the
     * dimensions; the {@code outcome} tag carries success/failure.
     */
    public static final String OPERATION_COUNT = "ultima-nexus.operation.count";

    /**
     * Distribution summary of the row count handled by each bulk
     * operation, so batch sizes can be charted as a histogram.
     */
    public static final String BULK_BATCH_SIZE = "ultima-nexus.operation.bulk.size";

    /**
     * Timer recording the wall-clock duration of an asynchronous job
     * from acceptance to completion, tagged by entity and operation.
     */
    public static final String ASYNC_JOB_DURATION = "ultima-nexus.operation.async.duration";

    /**
     * Timer recording the wall-clock duration of a single store
     * round-trip at the output-port boundary — the persistence call
     * itself, measured distinctly from the use-case timing
     * {@code @Observed} produces. Tagged by {@code entity}, the
     * read/write {@code kind}, and the {@code outcome}
     * (success/failure), so a slow database can be told apart from a
     * slow use case. Recorded by the framework's port-boundary metrics
     * persistence behavior when an entity opts in via
     * {@code @PersistencePolicy(portMetrics = true)}.
     */
    public static final String PORT_DURATION = "ultima-nexus.persistence.port.duration";

    private OperationMetricNames() {

        // Not instantiable
    }
}
