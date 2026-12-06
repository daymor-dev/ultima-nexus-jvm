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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.saga.InMemorySagaLog;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaAction;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaCoordinatorPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.saga.ReactiveSagaStep;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaContext;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaLogPort;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaResult;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatus;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepKind;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStepRecord;
import dev.daymor.ultimanexus.jvm.application.contract.saga.StepStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSagaCoordinator}.
 *
 * <p>
 * These assert the same behaviours as the blocking coordinator's tests,
 * because a saga that unwound differently on the two stacks would not be
 * the same saga. The subscribe-time test is the one that could not be
 * written against the blocking coordinator at all: a reactive
 * coordinator that ran its steps at assembly time would commit the
 * transaction whether or not anyone subscribed for the outcome.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSagaCoordinatorTest {

    /** The name the test sagas run under. */
    private static final String SAGA_NAME = "place-order";

    /** The first step's name. */
    private static final String RESERVE = "reserve-stock";

    /** The second step's name. */
    private static final String CHARGE = "charge-card";

    /** The third step's name. */
    private static final String SHIP = "schedule-shipping";

    /** What the first step's compensation records. */
    private static final String UNDO_RESERVE = "undo-reserve";

    /** What the second step's compensation records. */
    private static final String UNDO_CHARGE = "undo-charge";

    /** What the third step's compensation records. */
    private static final String UNDO_SHIP = "undo-ship";

    /** The message a deliberately failing step reports. */
    private static final String BOOM = "downstream refused";

    /** The id the resumption test stores its interrupted saga under. */
    private static final String INTERRUPTED_ID = "saga-1";

    /** The context key a step publishes its reservation under. */
    private static final String RESERVATION_KEY = "reservationId";

    /** What each action appends to, in invocation order. */
    private List<String> invocations;

    /** The log the coordinator writes to. */
    private SagaLogPort log;

    /** The coordinator under test. */
    private ReactiveSagaCoordinatorPort coordinator;

    @BeforeEach
    void setUp() {

        invocations = new ArrayList<>();
        log = new InMemorySagaLog();
        coordinator = new ReactiveSagaCoordinator(log);
    }

    /**
     * Returns an action recording its name and succeeding.
     *
     * @param  label what the action records.
     * @return       the action.
     */
    private ReactiveSagaAction recording(final String label) {

        return context -> JdkFlowAdapter.publisherToFlowPublisher(Mono.fromSupplier(() -> {

            invocations.add(label);
            return context;
        }));
    }

    /**
     * Returns an action recording its name and then failing.
     *
     * @param  label what the action records.
     * @return       the action.
     */
    private ReactiveSagaAction failing(final String label) {

        return context -> JdkFlowAdapter.publisherToFlowPublisher(Mono.fromSupplier(() -> {

            invocations.add(label);
            throw new IllegalStateException(BOOM);
        }));
    }

    /**
     * Runs the definition and blocks for its outcome.
     *
     * @param  definition the saga to run.
     * @return            the outcome.
     */
    private SagaResult run(final ReactiveSagaDefinition definition) {

        return Mono.from(JdkFlowAdapter.flowPublisherToFlux(coordinator.run(definition, SagaContext.empty()))).block();
    }

    @Test
    void shouldRunEveryStepInOrderWhenNoneFails() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.compensatable(CHARGE, recording(CHARGE), recording(UNDO_CHARGE))));

        assertThat(invocations).containsExactly(RESERVE, CHARGE);
        assertThat(result.isSuccessful()).isTrue();
    }

    @Test
    void shouldCompensateCommittedStepsInReverseOrderWhenSomeLaterStepFails() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.compensatable(CHARGE, recording(CHARGE), recording(UNDO_CHARGE)),
            ReactiveSagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP))));

        assertThat(invocations).containsExactly(RESERVE, CHARGE, SHIP, UNDO_CHARGE, UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATED);
    }

    @Test
    void shouldStopCompensatingAtThePivotBecauseItsPredecessorsMustStand() {

        run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.pivot(CHARGE, recording(CHARGE)),
            ReactiveSagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP))));

        assertThat(invocations).containsExactly(RESERVE, CHARGE, SHIP);
        assertThat(invocations).doesNotContain(UNDO_RESERVE);
    }

    @Test
    void shouldCompensateEverythingWhenThePivotItselfFails() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.pivot(CHARGE, failing(CHARGE))));

        assertThat(invocations).containsExactly(RESERVE, CHARGE, UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATED);
    }

    @Test
    void shouldRetryTheRetriableStepBeforeGivingUp() {

        run(ReactiveSagaDefinition.of(SAGA_NAME, ReactiveSagaStep.retriable(SHIP, failing(SHIP))));

        assertThat(invocations).containsExactly(SHIP, SHIP, SHIP);
    }

    @Test
    void shouldRunRemainingCompensationsEvenAfterOneOfThemFails() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.compensatable(CHARGE, recording(CHARGE), failing(UNDO_CHARGE)),
            ReactiveSagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP))));

        assertThat(invocations).contains(UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATION_FAILED);
        assertThat(result.isConsistent()).isFalse();
    }

    @Test
    void shouldNotRunAnyStepUntilThePublisherIsSubscribed() {

        coordinator.run(ReactiveSagaDefinition.of(SAGA_NAME, ReactiveSagaStep.pivot(RESERVE, recording(RESERVE))),
            SagaContext.empty());

        assertThat(invocations).isEmpty();
        assertThat(log.findRecent(1)).isEmpty();
    }

    @Test
    void shouldThreadPublishedValuesFromOneStepToTheNext() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME, ReactiveSagaStep.pivot(RESERVE,
            context -> JdkFlowAdapter.publisherToFlowPublisher(Mono.just(context.with(RESERVATION_KEY, "R-1"))))));

        assertThat(result.context().require(RESERVATION_KEY, String.class)).isEqualTo("R-1");
    }

    @Test
    void shouldNotReRunCommittedStepsWhenResumingTheInterruptedSaga() {

        final ReactiveSagaDefinition definition = ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.pivot(CHARGE, recording(CHARGE)));

        log.save(new SagaRecord(INTERRUPTED_ID, SAGA_NAME, SagaStatus.RUNNING,
            List.of(new SagaStepRecord(RESERVE, SagaStepKind.COMPENSATABLE, StepStatus.COMMITTED, null),
                new SagaStepRecord(CHARGE, SagaStepKind.PIVOT, StepStatus.PENDING, null)),
            Instant.EPOCH, null));

        Mono.from(JdkFlowAdapter.flowPublisherToFlux(coordinator.resume(definition, INTERRUPTED_ID))).block();

        assertThat(invocations).containsExactly(CHARGE);
    }

    @Test
    void shouldRecordEveryStepOutcomeInTheDurableLog() {

        final SagaResult result = run(ReactiveSagaDefinition.of(SAGA_NAME,
            ReactiveSagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
            ReactiveSagaStep.compensatable(CHARGE, failing(CHARGE), recording(UNDO_CHARGE))));

        assertThat(log.findById(result.record().sagaId())).isPresent();
        assertThat(log.findRunning()).isEmpty();
    }
}
