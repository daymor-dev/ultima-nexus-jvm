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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SagaDefinition} and {@link SagaStep} structural
 * validation.
 *
 * <p>
 * Each rejected shape describes a saga that cannot execute coherently, so
 * the point of these tests is that it is refused at construction rather
 * than discovered once steps have already committed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SagaDefinitionTest {

    /** The name the test sagas run under. */
    private static final String SAGA_NAME = "place-order";

    /** A step name reused across the duplicate-name tests. */
    private static final String STEP_NAME = "reserve-stock";

    /** The pivot step's name. */
    private static final String PIVOT_NAME = "charge-card";

    /** The retriable step's name. */
    private static final String RETRIABLE_NAME = "schedule-shipping";

    /** How many steps the fully-populated definition declares. */
    private static final int FULL_SAGA_SIZE = 3;

    /** An action that does nothing. */
    private static final SagaAction NO_OP = context -> context;

    @Test
    void shouldRejectTheCompensatableStepWithoutCompensation() {

        assertThatThrownBy(() -> new SagaStep(STEP_NAME, SagaStepKind.COMPENSATABLE, NO_OP, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("declares no compensation");
    }

    @Test
    void shouldRejectThePivotStepThatDeclaresCompensation() {

        assertThatThrownBy(() -> new SagaStep(STEP_NAME, SagaStepKind.PIVOT, NO_OP, NO_OP))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("never compensated");
    }

    @Test
    void shouldRejectTwoStepsSharingTheSameName() {

        final SagaStep first = SagaStep.pivot(STEP_NAME, NO_OP);
        final SagaStep second = SagaStep.retriable(STEP_NAME, NO_OP);

        assertThatThrownBy(() -> new SagaDefinition(SAGA_NAME, List.of(first, second)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("two steps named");
    }

    @Test
    void shouldRejectMoreThanOnePivotBecauseThereIsOnlyOnePointOfNoReturn() {

        final SagaStep first = SagaStep.pivot(PIVOT_NAME, NO_OP);
        final SagaStep second = SagaStep.pivot("capture-funds", NO_OP);

        assertThatThrownBy(() -> new SagaDefinition(SAGA_NAME, List.of(first, second)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("point of no return");
    }

    @Test
    void shouldRejectTheSagaWithNoSteps() {

        assertThatThrownBy(() -> new SagaDefinition(SAGA_NAME, List.of())).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("declares no steps");
    }

    @Test
    void shouldAcceptOnePivotAmongCompensatableAndRetriableSteps() {

        final SagaDefinition definition = SagaDefinition.of(SAGA_NAME, SagaStep.compensatable(STEP_NAME, NO_OP, NO_OP),
            SagaStep.pivot(PIVOT_NAME, NO_OP), SagaStep.retriable(RETRIABLE_NAME, NO_OP));

        assertThat(definition.size()).isEqualTo(FULL_SAGA_SIZE);
        assertThat(definition.stepAt(1).kind()).isEqualTo(SagaStepKind.PIVOT);
    }

    @Test
    void shouldKeepStepsInDeclarationOrderIndependentOfTheGivenList() {

        final List<SagaStep> mutable
            = new ArrayList<>(List.of(SagaStep.pivot(STEP_NAME, NO_OP), SagaStep.retriable(RETRIABLE_NAME, NO_OP)));
        final SagaDefinition definition = new SagaDefinition(SAGA_NAME, mutable);
        mutable.clear();

        assertThat(definition.steps()).hasSize(2);
    }
}
