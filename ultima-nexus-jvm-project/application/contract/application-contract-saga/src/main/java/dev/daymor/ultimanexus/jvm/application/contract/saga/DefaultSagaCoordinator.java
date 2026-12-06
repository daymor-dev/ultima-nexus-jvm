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
import java.util.UUID;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * The framework's in-process saga coordinator.
 *
 * <p>
 * Runs the steps in order against a durable log, and on failure walks
 * back through the committed ones invoking their compensations. It
 * depends on nothing but the JDK and the ports in this package, so the
 * same coordinator drives a saga on any JVM stack.
 * </p>
 *
 * <p>
 * Three behaviours are worth knowing because they are what separate a
 * correct saga from a plausible one. The unwind stops at the pivot,
 * because steps before a committed point of no return are not meant to be
 * undone. A retriable step is retried rather than compensated, since past
 * the pivot there is nothing left to unwind and the transaction has to be
 * driven to completion. And a compensation that itself fails does not
 * abort the unwind — the remaining compensations still run, so one
 * unreachable service does not strand every other step's effect — with
 * the saga ending in {@link SagaStatus#COMPENSATION_FAILED} to mark that
 * a human needs to look at it.
 * </p>
 *
 * {@snippet :
 *
 * SagaCoordinatorPort coordinator = new DefaultSagaCoordinator(new InMemorySagaLog());
 *
 * SagaResult result = coordinator.run(placeOrder, SagaContext.of("orderId", orderId));
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaCoordinatorPort
 * @see    SagaLogPort
 * @since  0.9.0
 */
public final class DefaultSagaCoordinator implements SagaCoordinatorPort {

    /** How many times a retriable step is attempted before giving up. */
    private static final int RETRIABLE_ATTEMPTS = 3;

    /** The name of the definition parameter, for null checks. */
    private static final String DEFINITION = "definition";

    /** Where execution records are written. */
    private final SagaLogPort log;

    /** How transitions reach the log and the listener. */
    private final SagaLogRecorder recorder;

    /** Where execution ids come from. */
    private final Supplier<String> idGenerator;

    /** Where timestamps come from. */
    private final Clock clock;

    /**
     * Creates a coordinator over the given log, with no listener and
     * random execution ids.
     *
     * @param log where to record execution progress, never {@code null}.
     */
    public DefaultSagaCoordinator(final SagaLogPort log) {

        this(log, new SagaListener() {

            // Observes nothing by default
        }, () -> UUID.randomUUID().toString(), Clock.systemUTC());
    }

    /**
     * Creates a coordinator with every collaborator supplied.
     *
     * @param log         where to record progress, never {@code null}.
     * @param listener    what observes the run, never {@code null}.
     * @param idGenerator where execution ids come from, never
     *                    {@code null}.
     * @param clock       where timestamps come from, never {@code null}.
     */
    public DefaultSagaCoordinator(
        final SagaLogPort log, final SagaListener listener, final Supplier<String> idGenerator, final Clock clock) {

        this.log = Objects.requireNonNull(log, "log");
        this.recorder = new SagaLogRecorder(log, listener, clock);
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public SagaResult run(final SagaDefinition definition, final SagaContext context) {

        Objects.requireNonNull(definition, DEFINITION);
        Objects.requireNonNull(context, "context");

        final SagaRecord started
            = recorder.sagaStarted(SagaRecord.starting(idGenerator.get(), definition, clock.instant()));

        return execute(definition, new Execution(started, context), 0);
    }

    @Override
    public SagaResult resume(final SagaDefinition definition, final String sagaId) {

        Objects.requireNonNull(definition, DEFINITION);
        Objects.requireNonNull(sagaId, "sagaId");

        final SagaRecord stored = log.findById(sagaId)
            .orElseThrow(() -> new IllegalArgumentException("No saga recorded under id '" + sagaId + "'"));

        if (stored.status().isTerminal()) {

            return new SagaResult(stored, SagaContext.empty(), null);
        }
        return execute(definition, new Execution(stored, SagaContext.empty()), resumePoint(stored));
    }

    /**
     * Returns the position a resumed saga continues from — the first
     * step the log does not show as committed.
     *
     * @param  stored the interrupted record, never {@code null}.
     * @return        the zero-based position to continue at.
     */
    private static int resumePoint(final SagaRecord stored) {

        int index = 0;

        while (index < stored.steps().size() && stored.steps().get(index).status() == StepStatus.COMMITTED) {

            index++;
        }
        return index;
    }

    /**
     * Runs steps forward from a position, unwinding if one fails.
     *
     * @param  definition the saga being run, never {@code null}.
     * @param  start      the execution state to run from, never
     *                    {@code null}.
     * @param  from       the zero-based position to begin at.
     * @return            the outcome, never {@code null}.
     */
    private SagaResult execute(final SagaDefinition definition, final Execution start, final int from) {

        Execution execution = start;

        for (int index = from; index < definition.size(); index++) {

            final SagaStep step = definition.stepAt(index);
            final StepAttempt attempt = attemptStep(execution, step, index);

            if (attempt.failure() == null) {

                execution = attempt.execution();
            } else {

                return unwind(definition, attempt.execution(), index, attempt.failure());
            }
        }
        return recorder.sagaFinished(execution.record(), SagaStatus.COMPLETED, execution.context(), null);
    }

    /**
     * Returns how many times a step of the given kind is attempted.
     *
     * <p>
     * Only a retriable step is retried: it runs past the pivot, where
     * there is nothing left to unwind, so the transaction has to be
     * driven to completion rather than abandoned.
     * </p>
     *
     * @param  kind the step's kind, never {@code null}.
     * @return      the attempt count, always positive.
     */
    private static int attemptsFor(final SagaStepKind kind) {

        if (kind == SagaStepKind.RETRIABLE) {

            return RETRIABLE_ATTEMPTS;
        }
        return 1;
    }

    /**
     * Runs one step, retrying it when it is retriable.
     *
     * @param  execution the state to run against, never {@code null}.
     * @param  step      the step to run, never {@code null}.
     * @param  index     the step's position.
     * @return           the attempt's outcome, never {@code null}.
     */
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException", "PMD.AvoidInstantiatingObjectsInLoops"
    })
    private StepAttempt attemptStep(final Execution execution, final SagaStep step, final int index) {

        final int attempts = attemptsFor(step.kind());
        Execution current = execution;
        Throwable lastFailure = null;

        for (int attempt = 0; attempt < attempts; attempt++) {

            final SagaRecord running = recorder.stepStarted(current.record(), step.name(), index);

            try {

                final SagaContext produced = step.action().execute(current.context());
                return new StepAttempt(new Execution(recorder.stepCommitted(running, step.name(), index), produced),
                    null);
            } catch (final Exception cause) {

                lastFailure = cause;
                current = new Execution(running, current.context());
            }
        }
        final Throwable failure = Objects.requireNonNull(lastFailure);
        final SagaRecord failed = recorder.stepFailed(current.record(), step.name(), index, failure);
        return new StepAttempt(new Execution(failed, current.context()), failure);
    }

    /**
     * Compensates the committed steps below a failed one, in reverse.
     *
     * <p>
     * Stops at the pivot: once the point of no return has committed, the
     * steps before it stand.
     * </p>
     *
     * @param  definition the saga being unwound, never {@code null}.
     * @param  execution  the state at the moment of failure, never
     *                    {@code null}.
     * @param  failedAt   the position of the step that failed.
     * @param  failure    why it failed, never {@code null}.
     * @return            the outcome, never {@code null}.
     */
    private SagaResult unwind(
        final SagaDefinition definition, final Execution execution, final int failedAt, final Throwable failure) {

        SagaRecord record = recorder.sagaStatus(execution.record(), SagaStatus.COMPENSATING);

        boolean everyCompensationSucceeded = true;

        for (int index = failedAt - 1; index >= 0; index--) {

            final SagaStep step = definition.stepAt(index);

            if (step.kind() == SagaStepKind.PIVOT) {

                break;
            }

            if (record.steps().get(index).status() != StepStatus.COMMITTED) {

                continue;
            }
            record = compensateStep(record, execution.context(), step, index);
            everyCompensationSucceeded
                = everyCompensationSucceeded && record.steps().get(index).status() == StepStatus.COMPENSATED;
        }
        return recorder.sagaFinished(record, unwindOutcome(everyCompensationSucceeded), execution.context(), failure);
    }

    /**
     * Returns the status an unwound saga ends in.
     *
     * @param  everyCompensationSucceeded whether every compensation ran
     *                                    without failing.
     * @return                            the terminal status, never
     *                                    {@code null}.
     */
    private static SagaStatus unwindOutcome(final boolean everyCompensationSucceeded) {

        if (everyCompensationSucceeded) {

            return SagaStatus.COMPENSATED;
        }
        return SagaStatus.COMPENSATION_FAILED;
    }

    /**
     * Runs one step's compensation, recording whether it worked.
     *
     * @param  record  the saga's record, never {@code null}.
     * @param  context the context the compensation reads, never
     *                 {@code null}.
     * @param  step    the step to undo, never {@code null}.
     * @param  index   the step's position.
     * @return         the updated record, never {@code null}.
     */
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private SagaRecord compensateStep(
        final SagaRecord record, final SagaContext context, final SagaStep step, final int index) {

        final SagaAction compensation = step.compensationIfAny().orElseThrow();

        try {

            compensation.execute(context);
            return recorder.stepCompensated(record, step.name(), index);
        } catch (final Exception cause) {

            return recorder.compensationFailed(record, step.name(), index, cause);
        }
    }

    /**
     * The record and context as they stand at a point in the run.
     *
     * @param record  the durable record.
     * @param context the values steps have published.
     */
    private record Execution(SagaRecord record, SagaContext context) {}

    /**
     * The outcome of trying to run one step.
     *
     * @param execution the state after the attempt.
     * @param failure   why the step failed, or {@code null} when it
     *                  committed.
     */
    private record StepAttempt(Execution execution, @Nullable Throwable failure) {}
}
