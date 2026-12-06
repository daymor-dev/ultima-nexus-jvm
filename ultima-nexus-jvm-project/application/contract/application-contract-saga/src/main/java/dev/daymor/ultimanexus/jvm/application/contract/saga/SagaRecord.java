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

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The durable snapshot of one saga execution — its status and what
 * happened to each step.
 *
 * <p>
 * This is what makes a saga survive the process running it. Written after
 * every step transition, it lets a restarted application answer the only
 * question that matters after a crash: which steps already took effect,
 * and therefore whether the saga should finish forward or unwind.
 * </p>
 *
 * <p>
 * It is also what the saga-status page renders, so the same record serves
 * recovery and inspection rather than each needing its own representation.
 * </p>
 *
 * @param  sagaId    the unique id of this execution.
 * @param  sagaName  the definition's name.
 * @param  status    how the execution is going, or how it ended.
 * @param  steps     the per-step records, in declaration order.
 * @param  startedAt when the execution began.
 * @param  endedAt   when it reached a terminal status, or {@code null}
 *                   while still running.
 * @author           Malcolm Rozé
 * @see              SagaLogPort
 * @since            0.9.0
 */
public record SagaRecord(
    String sagaId, String sagaName, SagaStatus status, List<SagaStepRecord> steps, Instant startedAt,
    @Nullable Instant endedAt) {

    /**
     * Creates a saga record.
     *
     * @param sagaId    the execution id, never {@code null}.
     * @param sagaName  the definition name, never {@code null}.
     * @param status    the current status, never {@code null}.
     * @param steps     the per-step records, never {@code null}.
     * @param startedAt when the execution began, never {@code null}.
     * @param endedAt   when it ended, or {@code null} while running.
     */
    public SagaRecord {

        Objects.requireNonNull(sagaId, "sagaId");
        Objects.requireNonNull(sagaName, "sagaName");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(steps, "steps");
        Objects.requireNonNull(startedAt, "startedAt");
        steps = Collections.unmodifiableList(new ArrayList<>(steps));
    }

    /**
     * Creates the record of a saga about to run its first step.
     *
     * @param  sagaId     the execution id, never {@code null}.
     * @param  definition the saga being run, never {@code null}.
     * @param  startedAt  when the execution began, never {@code null}.
     * @return            the record, never {@code null}.
     */
    public static SagaRecord starting(final String sagaId, final SagaDefinition definition, final Instant startedAt) {

        Objects.requireNonNull(definition, "definition");
        return new SagaRecord(sagaId, definition.name(), SagaStatus.RUNNING,
            definition.steps().stream().map(SagaStepRecord::pending).toList(), startedAt, null);
    }

    /**
     * Returns this record with the given status, stamping the end time
     * when that status is terminal.
     *
     * @param  newStatus the status to move to, never {@code null}.
     * @param  at        the moment of the transition, never {@code null}.
     * @return           the updated record, never {@code null}.
     */
    public SagaRecord withStatus(final SagaStatus newStatus, final Instant at) {

        Objects.requireNonNull(newStatus, "newStatus");
        Objects.requireNonNull(at, "at");
        return new SagaRecord(sagaId, sagaName, newStatus, steps, startedAt, endMomentFor(newStatus, at));
    }

    /**
     * Returns the end moment to stamp for a status transition.
     *
     * @param  newStatus the status being moved to, never {@code null}.
     * @param  at        the moment of the transition, never {@code null}.
     * @return           the moment when terminal, otherwise the existing
     *                   one.
     */
    private @Nullable Instant endMomentFor(final SagaStatus newStatus, final Instant at) {

        if (newStatus.isTerminal()) {

            return at;
        }
        return endedAt;
    }

    /**
     * Returns this record with one step's entry replaced.
     *
     * @param  index      the step's zero-based position.
     * @param  stepRecord the replacement entry, never {@code null}.
     * @return            the updated record, never {@code null}.
     */
    public SagaRecord withStep(final int index, final SagaStepRecord stepRecord) {

        Objects.requireNonNull(stepRecord, "stepRecord");

        final List<SagaStepRecord> updated = new ArrayList<>(steps);
        updated.set(index, stepRecord);
        return new SagaRecord(sagaId, sagaName, status, updated, startedAt, endedAt);
    }

    /**
     * Returns the step entries that committed and still stand.
     *
     * @return the committed entries, never {@code null}.
     */
    public List<SagaStepRecord> committedSteps() {

        return steps.stream().filter(step -> step.status() == StepStatus.COMMITTED).toList();
    }

    /**
     * Returns the first step that failed, if any did.
     *
     * @return the failed entry, or empty when none failed.
     */
    public Optional<SagaStepRecord> failedStep() {

        return steps.stream().filter(step -> step.status() == StepStatus.FAILED).findFirst();
    }

    /**
     * Returns when the execution ended, if it has.
     *
     * @return the end moment, or empty while still running.
     */
    public Optional<Instant> endedAtIfAny() {

        return Optional.ofNullable(endedAt);
    }
}
