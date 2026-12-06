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

package dev.daymor.ultimanexus.jvm.infrastructure.saga.reactive;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaCoordinatorPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaStep;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaContext;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaListener;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaResult;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatus;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepKind;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.StepStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs a saga inside the reactive chain rather than on a blocked thread.
 *
 * <p>
 * The behaviour is the blocking coordinator's, expressed reactively: the
 * steps run in order, a failure unwinds the committed ones in reverse,
 * the unwind stops at the pivot, a retriable step is retried, and a
 * compensation that itself fails does not abort the remaining
 * compensations. Keeping the two coordinators behaviourally identical is
 * what lets a saga move between the stacks without changing meaning.
 * </p>
 *
 * <p>
 * Nothing happens until the returned publisher is subscribed to. The
 * whole run is wrapped in {@link Mono#defer}, because a coordinator that
 * started committing steps at assembly time would run the transaction
 * whether or not anyone was listening for its outcome.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSagaCoordinatorPort coordinator = new ReactiveSagaCoordinator(log);
 *
 * Flow.Publisher<SagaResult> result = coordinator.run(placeOrder, SagaContext.of("orderId", orderId));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSagaCoordinatorPort
 * @since  0.9.0
 */
public class ReactiveSagaCoordinator implements ReactiveSagaCoordinatorPort {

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
    public ReactiveSagaCoordinator(final SagaLogPort log) {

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
    public ReactiveSagaCoordinator(
        final SagaLogPort log, final SagaListener listener, final Supplier<String> idGenerator, final Clock clock) {

        this.log = Objects.requireNonNull(log, "log");
        this.recorder = new SagaLogRecorder(log, listener, clock);
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Flow.Publisher<SagaResult> run(final ReactiveSagaDefinition definition, final SagaContext context) {

        Objects.requireNonNull(definition, DEFINITION);
        Objects.requireNonNull(context, "context");

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final SagaRecord started = recorder.sagaStarted(new SagaRecord(idGenerator.get(), definition.name(),
                SagaStatus.RUNNING, pendingSteps(definition), clock.instant(), null));
            return execute(definition, started, context, 0);
        }));
    }

    @Override
    public Flow.Publisher<SagaResult> resume(final ReactiveSagaDefinition definition, final String sagaId) {

        Objects.requireNonNull(definition, DEFINITION);
        Objects.requireNonNull(sagaId, "sagaId");

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final SagaRecord stored = log.findById(sagaId)
                .orElseThrow(() -> new IllegalArgumentException("No saga recorded under id '" + sagaId + "'"));

            if (stored.status().isTerminal()) {

                return Mono.just(new SagaResult(stored, SagaContext.empty(), null));
            }
            return execute(definition, stored, SagaContext.empty(), resumePoint(stored));
        }));
    }

    /**
     * Returns the pending step records a starting saga's log begins
     * with.
     *
     * @param  definition the reactive definition.
     * @return            the initial step records.
     */
    private static List<SagaStepRecord> pendingSteps(final ReactiveSagaDefinition definition) {

        return definition.steps()
            .stream()
            .map(step -> new SagaStepRecord(step.name(), step.kind(), StepStatus.PENDING, null))
            .toList();
    }

    /**
     * Returns the position a resumed saga continues from.
     *
     * @param  stored the interrupted record.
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
     * @param  definition the saga being run.
     * @param  record     the record as it stands.
     * @param  context    the values steps have published.
     * @param  from       the zero-based position to begin at.
     * @return            the outcome.
     */
    private Mono<SagaResult> execute(
        final ReactiveSagaDefinition definition, final SagaRecord record, final SagaContext context, final int from) {

        if (from >= definition.size()) {

            return Mono.fromSupplier(() -> recorder.sagaFinished(record, SagaStatus.COMPLETED, context, null));
        }
        final ReactiveSagaStep step = definition.stepAt(from);

        return runStep(step, record, context, from)
            .flatMap(produced -> execute(definition, produced.record(), produced.context(), from + 1))
            .onErrorResume(failure -> unwind(definition, recorder.stepFailed(record, step.name(), from, failure),
                context, from, failure));
    }

    /**
     * Runs one step, retrying it when it is retriable.
     *
     * @param  step    the step to run.
     * @param  record  the record as it stands.
     * @param  context the values steps have published.
     * @param  index   the step's position.
     * @return         the state after the step committed.
     */
    private Mono<Progress> runStep(
        final ReactiveSagaStep step, final SagaRecord record, final SagaContext context, final int index) {

        return Mono.defer(() -> {

            final SagaRecord running = recorder.stepStarted(record, step.name(), index);

            return Mono.from(ReactorFlow.toFlux(step.action().execute(context)))
                .map(produced -> new Progress(recorder.stepCommitted(running, step.name(), index), produced));
        }).retry(retriesFor(step.kind()));
    }

    /**
     * Returns how many retries a step of the given kind allows.
     *
     * @param  kind the step's kind.
     * @return      the retry count.
     */
    private static long retriesFor(final SagaStepKind kind) {

        if (kind == SagaStepKind.RETRIABLE) {

            return RETRIABLE_ATTEMPTS - 1L;
        }
        return 0L;
    }

    /**
     * Compensates the committed steps below a failed one, in reverse,
     * stopping at the pivot.
     *
     * @param  definition the saga being unwound.
     * @param  record     the record at the moment of failure.
     * @param  context    the values steps published.
     * @param  failedAt   the position of the step that failed.
     * @param  failure    why it failed.
     * @return            the outcome.
     */
    private Mono<SagaResult> unwind(
        final ReactiveSagaDefinition definition, final SagaRecord record, final SagaContext context, final int failedAt,
        final Throwable failure) {

        return compensateFrom(definition, recorder.sagaStatus(record, SagaStatus.COMPENSATING), context, failedAt - 1)
            .map(unwound -> recorder.sagaFinished(unwound, unwindOutcome(unwound), context, failure));
    }

    /**
     * Compensates one step and then the one below it.
     *
     * @param  definition the saga being unwound.
     * @param  record     the record as it stands.
     * @param  context    the values steps published.
     * @param  index      the position to compensate.
     * @return            the record once the unwind reaches the bottom.
     */
    private Mono<SagaRecord> compensateFrom(
        final ReactiveSagaDefinition definition, final SagaRecord record, final SagaContext context, final int index) {

        if (index < 0 || definition.stepAt(index).kind() == SagaStepKind.PIVOT) {

            return Mono.just(record);
        }

        if (record.steps().get(index).status() != StepStatus.COMMITTED) {

            return compensateFrom(definition, record, context, index - 1);
        }
        final ReactiveSagaStep step = definition.stepAt(index);

        return Mono.from(ReactorFlow.toFlux(step.compensationIfAny().orElseThrow().execute(context)))
            .map(ignored -> recorder.stepCompensated(record, step.name(), index))
            .onErrorResume(cause -> Mono.just(recorder.compensationFailed(record, step.name(), index, cause)))
            .flatMap(updated -> compensateFrom(definition, updated, context, index - 1));
    }

    /**
     * Returns the status an unwound saga ends in.
     *
     * @param  record the record once the unwind finished.
     * @return        the terminal status.
     */
    private static SagaStatus unwindOutcome(final SagaRecord record) {

        final boolean anyCompensationFailed
            = record.steps().stream().anyMatch(step -> step.status() == StepStatus.COMPENSATION_FAILED);

        if (anyCompensationFailed) {

            return SagaStatus.COMPENSATION_FAILED;
        }
        return SagaStatus.COMPENSATED;
    }

    /**
     * The record and context as they stand after a step.
     *
     * @param record  the durable record.
     * @param context the values steps have published.
     */
    private record Progress(SagaRecord record, SagaContext context) {}
}
