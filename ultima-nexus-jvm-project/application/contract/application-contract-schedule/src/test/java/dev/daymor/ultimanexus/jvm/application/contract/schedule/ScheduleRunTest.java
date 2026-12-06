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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScheduleRun}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleRunTest {

    /** The instant the fixtures start at. */
    private static final Instant STARTED_AT = Instant.parse("2026-01-01T02:00:00Z");

    /** The schedule name used across the fixtures. */
    private static final String NAME = "nightly-expiry";

    /** The failure message carried by the throwing fixture. */
    private static final String BOOM = "boom";

    /** How long the succeeding fixture ran for. */
    private static final Duration RAN_FOR = Duration.ofSeconds(12);

    @Test
    void shouldRecordSuccessWhenRunCompleted() {

        final ScheduleRun run = ScheduleRun.succeeded(NAME, STARTED_AT, RAN_FOR);

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(run.duration()).isEqualTo(RAN_FOR);
        assertThat(run.failureMessage()).isNull();
    }

    @Test
    void shouldCarryFailureMessageWhenRunThrew() {

        final ScheduleRun run
            = ScheduleRun.failed(NAME, STARTED_AT, Duration.ofSeconds(1), new IllegalStateException(BOOM));

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.FAILED);
        assertThat(run.failureMessage()).isEqualTo(BOOM);
    }

    @Test
    void shouldFallBackToTypeNameWhenFailureHasNoMessage() {

        final ScheduleRun run
            = ScheduleRun.failed(NAME, STARTED_AT, Duration.ofSeconds(1), new IllegalStateException());

        assertThat(run.failureMessage()).isEqualTo(IllegalStateException.class.getName());
    }

    @Test
    void shouldRecordZeroDurationWhenRunPassedOver() {

        final ScheduleRun run = ScheduleRun.passedOver(NAME, STARTED_AT, ScheduleOutcome.SKIPPED);

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SKIPPED);
        assertThat(run.duration()).isZero();
        assertThat(run.failureMessage()).isNull();
    }

    @Test
    void shouldRejectNegativeDuration() {

        assertThatThrownBy(
            () -> new ScheduleRun(NAME, STARTED_AT, Duration.ofSeconds(-1), ScheduleOutcome.SUCCEEDED, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be negative");
    }
}
