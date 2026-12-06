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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;

/**
 * Counts what a saga does, through the framework's neutral metrics port.
 *
 * <p>
 * A saga is exactly the kind of process worth watching: its failures are
 * ordinary, its compensations are not, and the difference between a saga
 * that unwound cleanly and one that could not is the difference between
 * a normal business outcome and inconsistent state someone has to fix.
 * The counters are named so that last case stands out rather than
 * blending into a generic failure rate.
 * </p>
 *
 * <p>
 * Every measurement goes through {@link MetricsRecorder}, so the saga
 * stays free of any metrics library and the counts land in whichever
 * backend the application already exports to.
 * </p>
 *
 * {@snippet :
 *
 * SagaListener listener = new MetricsSagaListener(metricsRecorder);
 *
 * SagaCoordinatorPort coordinator = new DefaultSagaCoordinator(log, listener, idGenerator, clock);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaListener
 * @see    MetricsRecorder
 * @since  0.9.0
 */
public final class MetricsSagaListener implements SagaListener {

    /** The counter incremented once per committed step. */
    private static final String STEP_COMMITTED = "saga.step.committed";

    /** The counter incremented once per failed step. */
    private static final String STEP_FAILED = "saga.step.failed";

    /** The counter incremented once per compensated step. */
    private static final String STEP_COMPENSATED = "saga.step.compensated";

    /**
     * The counter incremented when a compensation itself fails.
     *
     * <p>
     * The one saga metric worth alerting on: it means a step's effect
     * stands that was meant to be undone.
     * </p>
     */
    private static final String COMPENSATION_FAILED = "saga.compensation.failed";

    /** The counter incremented once per finished saga. */
    private static final String SAGA_FINISHED = "saga.finished";

    /** The tag naming the saga. */
    private static final String SAGA_TAG = "saga";

    /** The tag naming the step. */
    private static final String STEP_TAG = "step";

    /** The tag naming the saga's terminal status. */
    private static final String STATUS_TAG = "status";

    /** Where measurements are routed. */
    private final MetricsRecorder recorder;

    /**
     * Creates a listener recording through the given port.
     *
     * @param recorder where measurements are routed, never {@code null}.
     */
    public MetricsSagaListener(final MetricsRecorder recorder) {

        this.recorder = Objects.requireNonNull(recorder, "recorder");
    }

    @Override
    public void onStepCommitted(final SagaRecord record, final String stepName) {

        count(STEP_COMMITTED, record, stepName);
    }

    @Override
    public void onStepFailed(final SagaRecord record, final String stepName, final Throwable cause) {

        count(STEP_FAILED, record, stepName);
    }

    @Override
    public void onStepCompensated(final SagaRecord record, final String stepName) {

        count(STEP_COMPENSATED, record, stepName);
    }

    @Override
    public void onCompensationFailed(final SagaRecord record, final String stepName, final Throwable cause) {

        count(COMPENSATION_FAILED, record, stepName);
    }

    @Override
    public void onSagaFinished(final SagaResult result) {

        recorder.increment(SAGA_FINISHED, List.of(new MetricTag(SAGA_TAG, result.record().sagaName()),
            new MetricTag(STATUS_TAG, result.status().name())));
    }

    /**
     * Increments a per-step counter tagged with the saga and step.
     *
     * @param name     the counter's name.
     * @param record   the saga's record.
     * @param stepName the step's name.
     */
    private void count(final String name, final SagaRecord record, final String stepName) {

        recorder.increment(name,
            List.of(new MetricTag(SAGA_TAG, record.sagaName()), new MetricTag(STEP_TAG, stepName)));
    }
}
