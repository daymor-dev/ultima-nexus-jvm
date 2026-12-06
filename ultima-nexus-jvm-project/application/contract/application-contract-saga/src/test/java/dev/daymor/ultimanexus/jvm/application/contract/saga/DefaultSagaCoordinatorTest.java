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
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DefaultSagaCoordinator}.
 *
 * <p>
 * The behaviours asserted here are the ones that separate a correct saga
 * from a plausible one: compensations run in reverse and only for
 * committed steps, the unwind stops at the pivot, and a failing
 * compensation neither aborts the unwind nor is reported as consistent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultSagaCoordinatorTest {

    /** The name the test sagas run under. */
    private static final String SAGA_NAME = "place-order";

    /** The first step's name. */
    private static final String RESERVE = "reserve-stock";

    /** The second step's name. */
    private static final String CHARGE = "charge-card";

    /** The third step's name. */
    private static final String SHIP = "schedule-shipping";

    /** The message a deliberately failing step reports. */
    private static final String BOOM = "downstream refused";

    /** What the first step's compensation records. */
    private static final String UNDO_RESERVE = "undo-reserve";

    /** What the second step's compensation records. */
    private static final String UNDO_CHARGE = "undo-charge";

    /** What the third step's compensation records. */
    private static final String UNDO_SHIP = "undo-ship";

    /** The context key a step publishes its reservation under. */
    private static final String RESERVATION_KEY = "reservationId";

    /** The id the resumption test stores its interrupted saga under. */
    private static final String INTERRUPTED_ID = "saga-1";

    /** What each action appends to, in invocation order. */
    private List<String> invocations;

    /** The log the coordinator writes to. */
    private SagaLogPort log;

    /** The coordinator under test. */
    private SagaCoordinatorPort coordinator;

    @BeforeEach
    void setUp() {

        invocations = new ArrayList<>();
        log = new InMemorySagaLog();
        coordinator = new DefaultSagaCoordinator(log);
    }

    /**
     * Returns an action recording its name and succeeding.
     *
     * @param  label what the action records.
     * @return       the action.
     */
    private SagaAction recording(final String label) {

        return context -> {

            invocations.add(label);
            return context;
        };
    }

    /**
     * Returns an action recording its name and then failing.
     *
     * @param  label what the action records.
     * @return       the action.
     */
    private SagaAction failing(final String label) {

        return context -> {

            invocations.add(label);
            throw new IllegalStateException(BOOM);
        };
    }

    @Test
    void shouldRunEveryStepInOrderWhenNoneFails() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.compensatable(CHARGE, recording(CHARGE), recording(UNDO_CHARGE)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).containsExactly(RESERVE, CHARGE);
        assertThat(result.isSuccessful()).isTrue();
        assertThat(result.status()).isEqualTo(SagaStatus.COMPLETED);
    }

    @Test
    void shouldCompensateCommittedStepsInReverseOrderWhenSomeLaterStepFails() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.compensatable(CHARGE, recording(CHARGE), recording(UNDO_CHARGE)),
                SagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).containsExactly(RESERVE, CHARGE, SHIP, UNDO_CHARGE, UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATED);
        assertThat(result.isConsistent()).isTrue();
    }

    @Test
    void shouldNotCompensateTheStepThatFailedItself() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.compensatable(CHARGE, failing(CHARGE), recording(UNDO_CHARGE)));

        coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).doesNotContain(UNDO_CHARGE);
    }

    @Test
    void shouldStopCompensatingAtThePivotBecauseItsPredecessorsMustStand() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.pivot(CHARGE, recording(CHARGE)),
                SagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP)));

        coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).containsExactly(RESERVE, CHARGE, SHIP);
        assertThat(invocations).doesNotContain(UNDO_RESERVE);
    }

    @Test
    void shouldCompensateEverythingWhenThePivotItselfFails() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.pivot(CHARGE, failing(CHARGE)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).containsExactly(RESERVE, CHARGE, UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATED);
    }

    @Test
    void shouldRetryTheRetriableStepBeforeGivingUp() {

        final SagaDefinition definition = SagaDefinition.of(SAGA_NAME, SagaStep.retriable(SHIP, failing(SHIP)));

        coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).containsExactly(SHIP, SHIP, SHIP);
    }

    @Test
    void shouldRunRemainingCompensationsEvenAfterOneOfThemFails() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.compensatable(CHARGE, recording(CHARGE), failing(UNDO_CHARGE)),
                SagaStep.compensatable(SHIP, failing(SHIP), recording(UNDO_SHIP)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(invocations).contains(UNDO_RESERVE);
        assertThat(result.status()).isEqualTo(SagaStatus.COMPENSATION_FAILED);
        assertThat(result.isConsistent()).isFalse();
    }

    @Test
    void shouldThreadPublishedValuesFromOneStepToTheNext() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.pivot(RESERVE, context -> context.with(RESERVATION_KEY, "R-1")));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(result.context().require(RESERVATION_KEY, String.class)).isEqualTo("R-1");
    }

    @Test
    void shouldGiveTheCompensationTheValuesItsActionPublished() {

        final List<String> released = new ArrayList<>();
        final SagaDefinition definition = SagaDefinition.of(SAGA_NAME,
            SagaStep.compensatable(RESERVE, context -> context.with(RESERVATION_KEY, "R-7"), context -> {

                released.add(context.require(RESERVATION_KEY, String.class));
                return context;
            }), SagaStep.compensatable(CHARGE, failing(CHARGE), recording(UNDO_CHARGE)));

        coordinator.run(definition, SagaContext.empty());

        assertThat(released).containsExactly("R-7");
    }

    @Test
    void shouldRecordEveryStepOutcomeInTheDurableLog() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.compensatable(CHARGE, failing(CHARGE), recording(UNDO_CHARGE)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());
        final SagaRecord stored = log.findById(result.record().sagaId()).orElseThrow();

        assertThat(stored.steps()).extracting(SagaStepRecord::status)
            .containsExactly(StepStatus.COMPENSATED, StepStatus.FAILED);
        assertThat(stored.failedStep().orElseThrow().failure()).contains(BOOM);
    }

    @Test
    void shouldReportTheSagaAsFinishedOnceItReachesTerminalStatus() {

        final SagaDefinition definition = SagaDefinition.of(SAGA_NAME, SagaStep.pivot(RESERVE, recording(RESERVE)));

        final SagaResult result = coordinator.run(definition, SagaContext.empty());

        assertThat(log.findRunning()).isEmpty();
        assertThat(result.record().endedAtIfAny()).isPresent();
    }

    @Test
    void shouldNotReRunCommittedStepsWhenResumingTheInterruptedSaga() {

        final SagaDefinition definition
            = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(RESERVE, recording(RESERVE), recording(UNDO_RESERVE)),
                SagaStep.pivot(CHARGE, recording(CHARGE)));

        final SagaRecord interrupted = SagaRecord.starting(INTERRUPTED_ID, definition, Instant.EPOCH)
            .withStep(0, SagaStepRecord.pending(definition.stepAt(0)).withStatus(StepStatus.COMMITTED));
        log.save(interrupted);

        coordinator.resume(definition, INTERRUPTED_ID);

        assertThat(invocations).containsExactly(CHARGE);
    }
}
