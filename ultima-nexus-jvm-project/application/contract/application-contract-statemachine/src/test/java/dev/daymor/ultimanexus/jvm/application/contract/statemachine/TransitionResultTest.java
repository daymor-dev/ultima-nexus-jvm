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
 * Unit tests for {@link TransitionResult}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TransitionResultTest {

    /** A rejection reason used across the rejected-path tests. */
    private static final String REASON = "Order cannot 'ship' from state DRAFT";

    @Test
    void shouldCarryNewStateWhenAccepted() {

        final TransitionResult<Status> result = TransitionResult.accepted(Status.SHIPPED);

        assertThat(result.isAccepted()).isTrue();
        assertThat(result.newState()).isEqualTo(Status.SHIPPED);
        assertThat(result.reason()).isNull();
    }

    @Test
    void shouldCarryReasonWhenRejected() {

        final TransitionResult<Status> result = TransitionResult.rejected(REASON);

        assertThat(result.isAccepted()).isFalse();
        assertThat(result.newState()).isNull();
        assertThat(result.reason()).isEqualTo(REASON);
    }

    private enum Status {

        /** The draft state. */
        DRAFT,

        /** The shipped state. */
        SHIPPED
    }
}
