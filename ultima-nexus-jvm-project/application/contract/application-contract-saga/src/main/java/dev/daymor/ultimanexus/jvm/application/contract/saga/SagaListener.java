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

/**
 * Observes a saga as it runs, without taking part in it.
 *
 * <p>
 * The seam observability hangs off: an implementation opens a span per
 * step, counts compensations, or logs the unwind, and the coordinator
 * stays free of any of it. Every method is a no-op by default, so an
 * implementation overrides only the moments it cares about.
 * </p>
 *
 * <p>
 * A listener must not throw. The coordinator is running a business
 * transaction, and a monitoring failure that broke it — or worse,
 * interrupted an unwind — would make observability the cause of the
 * inconsistency it exists to report.
 * </p>
 *
 * {@snippet :
 *
 * SagaListener tracing = new SagaListener() {
 *
 *     @Override
 *     public void onStepCommitted(final SagaRecord record, final String stepName) {
 *
 *         meterRegistry.counter("saga.step.committed", "saga", record.sagaName()).increment();
 *     }
 * };
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaCoordinatorPort
 * @since  0.9.0
 */
public interface SagaListener {

    /**
     * Called when a saga begins.
     *
     * @param record the saga's initial record, never {@code null}.
     */
    default void onSagaStarted(final SagaRecord record) {

        // no-op by default
    }

    /**
     * Called when a step is about to run.
     *
     * @param record   the saga's record, never {@code null}.
     * @param stepName the name of the step starting, never {@code null}.
     */
    default void onStepStarted(final SagaRecord record, final String stepName) {

        // no-op by default
    }

    /**
     * Called when a step committed.
     *
     * @param record   the saga's record, never {@code null}.
     * @param stepName the name of the step that committed, never {@code null}.
     */
    default void onStepCommitted(final SagaRecord record, final String stepName) {

        // no-op by default
    }

    /**
     * Called when a step failed.
     *
     * @param record   the saga's record, never {@code null}.
     * @param stepName the name of the step that failed, never {@code null}.
     * @param cause    why it failed, never {@code null}.
     */
    default void onStepFailed(final SagaRecord record, final String stepName, final Throwable cause) {

        // no-op by default
    }

    /**
     * Called when a step's compensation ran successfully.
     *
     * @param record   the saga's record, never {@code null}.
     * @param stepName the name of the step that was undone, never {@code null}.
     */
    default void onStepCompensated(final SagaRecord record, final String stepName) {

        // no-op by default
    }

    /**
     * Called when a compensation itself failed, leaving its step's
     * effect standing.
     *
     * @param record   the saga's record, never {@code null}.
     * @param stepName the name of the step that could not be undone, never {@code null}.
     * @param cause    why the compensation failed, never {@code null}.
     */
    default void onCompensationFailed(final SagaRecord record, final String stepName, final Throwable cause) {

        // no-op by default
    }

    /**
     * Called when a saga reaches a terminal status.
     *
     * @param result the outcome, never {@code null}.
     */
    default void onSagaFinished(final SagaResult result) {

        // no-op by default
    }
}
