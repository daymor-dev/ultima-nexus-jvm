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

import java.time.Clock;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Writes a saga's transitions to the log and tells the listener about
 * them.
 *
 * <p>
 * Both coordinators record identically — the blocking one and the
 * reactive one differ in how they sequence steps, not in what a
 * committed or compensated step means. Sharing the recording keeps that
 * true by construction, rather than by two implementations happening to
 * agree.
 * </p>
 *
 * <p>
 * Every method writes before it notifies, so the durable record is never
 * behind what an observer has already been told.
 * </p>
 *
 * {@snippet :
 *
 * SagaLogRecorder recorder = new SagaLogRecorder(log, listener, Clock.systemUTC());
 *
 * SagaRecord committed = recorder.stepCommitted(record, "reserve-stock", 0);
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaLogPort
 * @see    SagaListener
 * @since  0.9.0
 */
public final class SagaLogRecorder {

    /** Where execution records are written. */
    private final SagaLogPort log;

    /** What observes the run. */
    private final SagaListener listener;

    /** Where timestamps come from. */
    private final Clock clock;

    /**
     * Creates a recorder over the given log and listener.
     *
     * @param log      where to record progress, never {@code null}.
     * @param listener what observes the run, never {@code null}.
     * @param clock    where timestamps come from, never {@code null}.
     */
    public SagaLogRecorder(final SagaLogPort log, final SagaListener listener, final Clock clock) {

        this.log = Objects.requireNonNull(log, "log");
        this.listener = Objects.requireNonNull(listener, "listener");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Records a saga as started.
     *
     * @param  record the saga's initial record, never {@code null}.
     * @return        the recorded value, never {@code null}.
     */
    public SagaRecord sagaStarted(final SagaRecord record) {

        log.save(record);
        listener.onSagaStarted(record);
        return record;
    }

    /**
     * Records a step as running.
     *
     * @param  record   the record as it stands, never {@code null}.
     * @param  stepName the step's name, never {@code null}.
     * @param  index    the step's position.
     * @return          the updated record, never {@code null}.
     */
    public SagaRecord stepStarted(final SagaRecord record, final String stepName, final int index) {

        final SagaRecord running = record.withStep(index, record.steps().get(index).withStatus(StepStatus.RUNNING));
        log.save(running);
        listener.onStepStarted(running, stepName);
        return running;
    }

    /**
     * Records a step as committed.
     *
     * @param  record   the record as it stands, never {@code null}.
     * @param  stepName the step's name, never {@code null}.
     * @param  index    the step's position.
     * @return          the updated record, never {@code null}.
     */
    public SagaRecord stepCommitted(final SagaRecord record, final String stepName, final int index) {

        final SagaRecord committed = record.withStep(index, record.steps().get(index).withStatus(StepStatus.COMMITTED));
        log.save(committed);
        listener.onStepCommitted(committed, stepName);
        return committed;
    }

    /**
     * Records a step as failed.
     *
     * @param  record   the record as it stands, never {@code null}.
     * @param  stepName the step's name, never {@code null}.
     * @param  index    the step's position.
     * @param  failure  why the step failed, never {@code null}.
     * @return          the updated record, never {@code null}.
     */
    public SagaRecord stepFailed(
        final SagaRecord record, final String stepName, final int index, final Throwable failure) {

        final SagaRecord failed
            = record.withStep(index, record.steps().get(index).withFailure(StepStatus.FAILED, failure));
        log.save(failed);
        listener.onStepFailed(failed, stepName, failure);
        return failed;
    }

    /**
     * Records a step as compensated.
     *
     * @param  record   the record as it stands, never {@code null}.
     * @param  stepName the step's name, never {@code null}.
     * @param  index    the step's position.
     * @return          the updated record, never {@code null}.
     */
    public SagaRecord stepCompensated(final SagaRecord record, final String stepName, final int index) {

        final SagaRecord compensated
            = record.withStep(index, record.steps().get(index).withStatus(StepStatus.COMPENSATED));
        log.save(compensated);
        listener.onStepCompensated(compensated, stepName);
        return compensated;
    }

    /**
     * Records a step whose compensation failed, leaving its effect
     * standing.
     *
     * @param  record   the record as it stands, never {@code null}.
     * @param  stepName the step's name, never {@code null}.
     * @param  index    the step's position.
     * @param  cause    why the compensation failed, never {@code null}.
     * @return          the updated record, never {@code null}.
     */
    public SagaRecord compensationFailed(
        final SagaRecord record, final String stepName, final int index, final Throwable cause) {

        final SagaRecord broken
            = record.withStep(index, record.steps().get(index).withFailure(StepStatus.COMPENSATION_FAILED, cause));
        log.save(broken);
        listener.onCompensationFailed(broken, stepName, cause);
        return broken;
    }

    /**
     * Records the saga as moving to a status, without reporting it as
     * finished.
     *
     * @param  record    the record as it stands, never {@code null}.
     * @param  newStatus the status to move to, never {@code null}.
     * @return           the updated record, never {@code null}.
     */
    public SagaRecord sagaStatus(final SagaRecord record, final SagaStatus newStatus) {

        final SagaRecord moved = record.withStatus(newStatus, clock.instant());
        log.save(moved);
        return moved;
    }

    /**
     * Records the saga's terminal status and reports the outcome.
     *
     * @param  record  the record as it stands, never {@code null}.
     * @param  status  the terminal status, never {@code null}.
     * @param  context the final context, never {@code null}.
     * @param  failure the failure that stopped the saga, or {@code null}
     *                 when it completed.
     * @return         the outcome, never {@code null}.
     */
    public SagaResult sagaFinished(
        final SagaRecord record, final SagaStatus status, final SagaContext context,
        final @Nullable Throwable failure) {

        final SagaRecord finished = record.withStatus(status, clock.instant());
        log.save(finished);

        final SagaResult result = new SagaResult(finished, context, failure);
        listener.onSagaFinished(result);
        return result;
    }
}
