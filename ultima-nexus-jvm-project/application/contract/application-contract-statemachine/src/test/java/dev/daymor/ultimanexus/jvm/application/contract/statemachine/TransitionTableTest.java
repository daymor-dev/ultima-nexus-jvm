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

package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TransitionTable}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TransitionTableTest {

    /** The {@code submit} event name. */
    private static final String SUBMIT = "submit";

    /** The {@code ship} event name. */
    private static final String SHIP = "ship";

    /** The {@code cancel} event name. */
    private static final String CANCEL = "cancel";

    private static TransitionTable<Status> orderTable() {

        return TransitionTable.<Status>builder()
            .add(Status.DRAFT, SUBMIT, Status.SUBMITTED)
            .add(Status.SUBMITTED, SHIP, Status.SHIPPED)
            .add(Status.SUBMITTED, CANCEL, Status.CANCELLED)
            .build();
    }

    @Test
    void shouldReturnTargetWhenTransitionDeclared() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.target(Status.DRAFT, SUBMIT)).contains(Status.SUBMITTED);
        assertThat(table.target(Status.SUBMITTED, SHIP)).contains(Status.SHIPPED);
    }

    @Test
    void shouldReturnEmptyTargetWhenEventNotLegalFromState() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.target(Status.DRAFT, SHIP)).isEmpty();
        assertThat(table.target(Status.SHIPPED, CANCEL)).isEmpty();
    }

    @Test
    void shouldReturnEmptyTargetWhenStateHasNoTransitions() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.target(Status.CANCELLED, SUBMIT)).isEmpty();
    }

    @Test
    void shouldReportPermittedWhenTransitionDeclared() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.permits(Status.SUBMITTED, SHIP)).isTrue();
        assertThat(table.permits(Status.DRAFT, SHIP)).isFalse();
    }

    @Test
    void shouldListLegalEventsInDeclarationOrder() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.eventsFrom(Status.SUBMITTED)).containsExactly(SHIP, CANCEL);
        assertThat(table.eventsFrom(Status.DRAFT)).containsExactly(SUBMIT);
    }

    @Test
    void shouldReturnEmptyEventsWhenStateIsTerminal() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.eventsFrom(Status.SHIPPED)).isEmpty();
        assertThat(table.eventsFrom(Status.CANCELLED)).isEmpty();
    }

    @Test
    void shouldListSourceStatesInDeclarationOrder() {

        final TransitionTable<Status> table = orderTable();

        assertThat(table.sourceStates()).containsExactly(Status.DRAFT, Status.SUBMITTED);
    }

    private enum Status {

        /** The draft state. */
        DRAFT,

        /** The submitted state. */
        SUBMITTED,

        /** The shipped state. */
        SHIPPED,

        /** The cancelled state. */
        CANCELLED
    }
}
