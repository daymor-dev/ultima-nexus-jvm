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

package dev.daymor.ultimanexus.jvm.processor.common.statemachine;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StateMachineDescriptor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StateMachineDescriptorTest {

    /** The state field name used across the tests. */
    private static final String FIELD = "status";

    /** The {@code submit} event name. */
    private static final String SUBMIT = "submit";

    /** The {@code ship} event name. */
    private static final String SHIP = "ship";

    /** The {@code SUBMITTED} state constant name. */
    private static final String SUBMITTED = "SUBMITTED";

    /** The {@code SHIPPED} state constant name. */
    private static final String SHIPPED = "SHIPPED";

    /** The {@code DRAFT} state constant name. */
    private static final String DRAFT = "DRAFT";

    /** The {@code RETURNED} state constant name. */
    private static final String RETURNED = "RETURNED";

    /** A sample state enum type. */
    private static final ClassName STATE_ENUM = ClassName.get("com.example", "OrderStatus");

    private static StateMachineDescriptor sample() {

        return new StateMachineDescriptor(FIELD, STATE_ENUM, false,
            List.of(new TransitionDescriptor(DRAFT, SUBMIT, SUBMITTED, "", SUBMIT),
                new TransitionDescriptor(SUBMITTED, SHIP, SHIPPED, "paid", SHIP),
                new TransitionDescriptor(RETURNED, SHIP, SHIPPED, "", SHIP)));
    }

    @Test
    void shouldReportPresentWhenStateEnumSet() {

        assertThat(sample().isPresent()).isTrue();
    }

    @Test
    void shouldReportAbsentForNoneSentinel() {

        assertThat(StateMachineDescriptor.NONE.isPresent()).isFalse();
    }

    @Test
    void shouldListDistinctEventsInDeclarationOrder() {

        assertThat(sample().events()).containsExactly(SUBMIT, SHIP);
    }

    @Test
    void shouldGroupTransitionsByEvent() {

        final List<TransitionDescriptor> shipTransitions = sample().transitionsFor(SHIP);

        assertThat(shipTransitions).hasSize(2)
            .extracting(TransitionDescriptor::from)
            .containsExactly(SUBMITTED, RETURNED);
    }

    @Test
    void shouldReturnEmptyForUnknownEvent() {

        assertThat(sample().transitionsFor("cancel")).isEmpty();
    }

    @Test
    void shouldReportEveryStateNoTransitionEntersWhenCollectingEntryStates() {

        assertThat(StateMachineDescriptor.entryStates(sample().transitions())).containsExactly(DRAFT, RETURNED);
    }

    @Test
    void shouldLeaveInitialStateEmptyWhenSeveralStatesAreNeverEntered() {

        assertThat(sample().initialState()).isEmpty();
    }

    @Test
    void shouldRecogniseOnlyTheStateFieldWhenAskedWhetherFieldIsTheState() {

        assertThat(sample().isStateField(FIELD)).isTrue();
        assertThat(sample().isStateField("reference")).isFalse();
        assertThat(StateMachineDescriptor.NONE.isStateField(FIELD)).isFalse();
    }

    @Test
    void shouldNameTheGetterAfterTheStateFieldWhenAskedForTheStateAccessor() {

        assertThat(sample().stateGetterName()).isEqualTo("getStatus");
    }

    @Test
    void shouldLeaveInternalTransitionsOutOfThePublicSurface() {

        // Arrange
        final TransitionDescriptor visible = new TransitionDescriptor(DRAFT, "approve", "APPROVED", "", null);
        final TransitionDescriptor hidden = new TransitionDescriptor(DRAFT, "reject", "REJECTED", "", null, "", true);
        final StateMachineDescriptor machine = new StateMachineDescriptor(FIELD, null, false, List.of(visible, hidden));

        // Assert
        assertThat(machine.publicTransitions()).containsExactly(visible);
        assertThat(machine.transitions()).containsExactly(visible, hidden);
    }
}
