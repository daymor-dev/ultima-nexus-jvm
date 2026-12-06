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

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * What the log records about one step of one saga execution.
 *
 * <p>
 * The unit the durable log stores and the saga-status page renders. It
 * keeps the failure message rather than the exception because the record
 * outlives the process that produced it — a resumed or inspected saga
 * needs the reason to be readable, not to be a live object.
 * </p>
 *
 * @param  name    the step's name, matching its {@link SagaStep#name()}.
 * @param  kind    how the step behaves on failure.
 * @param  status  what happened to the step.
 * @param  failure the failure message when the step or its compensation
 *                 failed, otherwise {@code null}.
 * @author         Malcolm Rozé
 * @see            SagaRecord
 * @since          0.9.0
 */
public record SagaStepRecord(String name, SagaStepKind kind, StepStatus status, @Nullable String failure) {

    /** The name of the status parameter, for null checks. */
    private static final String NEW_STATUS = "newStatus";

    /**
     * Creates a step record.
     *
     * @param name    the step's name, never {@code null}.
     * @param kind    the step's kind, never {@code null}.
     * @param status  what happened, never {@code null}.
     * @param failure the failure message, or {@code null}.
     */
    public SagaStepRecord {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(status, "status");
    }

    /**
     * Creates a record for a step that has not run.
     *
     * @param  step the step, never {@code null}.
     * @return      the record, never {@code null}.
     */
    public static SagaStepRecord pending(final SagaStep step) {

        Objects.requireNonNull(step, "step");
        return new SagaStepRecord(step.name(), step.kind(), StepStatus.PENDING, null);
    }

    /**
     * Returns this record with a new status and no failure.
     *
     * @param  newStatus the status to move to, never {@code null}.
     * @return           the updated record, never {@code null}.
     */
    public SagaStepRecord withStatus(final StepStatus newStatus) {

        Objects.requireNonNull(newStatus, NEW_STATUS);
        return new SagaStepRecord(name, kind, newStatus, failure);
    }

    /**
     * Returns this record with a new status and a failure reason.
     *
     * @param  newStatus the status to move to, never {@code null}.
     * @param  cause     the failure, never {@code null}.
     * @return           the updated record, never {@code null}.
     */
    public SagaStepRecord withFailure(final StepStatus newStatus, final Throwable cause) {

        Objects.requireNonNull(newStatus, NEW_STATUS);
        Objects.requireNonNull(cause, "cause");
        return new SagaStepRecord(name, kind, newStatus, describe(cause));
    }

    /**
     * Renders a throwable as a log-friendly single line.
     *
     * @param  cause the failure, never {@code null}.
     * @return       the description, never {@code null}.
     */
    private static String describe(final Throwable cause) {

        final @Nullable String message = cause.getMessage();

        if (message == null) {

            return cause.getClass().getSimpleName();
        }
        return cause.getClass().getSimpleName() + ": " + message;
    }

    /**
     * Returns the failure message, if the step recorded one.
     *
     * @return the message, or empty when the step did not fail.
     */
    public Optional<String> failureIfAny() {

        return Optional.ofNullable(failure);
    }
}
