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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The record of one firing of a schedule.
 *
 * <p>
 * A backend keeps the most recent run per schedule so an administrator can
 * see when a schedule last fired and whether it worked. A run that never
 * started — {@link ScheduleOutcome#SKIPPED} or
 * {@link ScheduleOutcome#NOT_OWNED} — still produces a record, with a zero
 * duration, because "it was passed over" is the answer to "why did nothing
 * happen at 02:00".
 * </p>
 *
 * {@snippet :
 *
 * ScheduleRun run = ScheduleRun.succeeded("nightly-expiry", startedAt, Duration.ofSeconds(12));
 * }
 *
 * @param  scheduleName   the name of the schedule that fired
 * @param  startedAt      when the attempt began
 * @param  duration       how long the task ran, zero when it never started
 * @param  outcome        how the attempt ended
 * @param  failureMessage the failure description, or {@code null} unless
 *                        {@link #outcome()} is {@link ScheduleOutcome#FAILED}
 * @param  detail         what the run did, or {@code null} when the task reports nothing
 * @author                Malcolm Rozé
 * @see                   ScheduledTaskPort#lastRun(String)
 * @see                   ScheduleRunDetail
 * @since                 0.9.0
 */
public record ScheduleRun(
    String scheduleName, Instant startedAt, Duration duration, ScheduleOutcome outcome, @Nullable String failureMessage,
    @Nullable ScheduleRunDetail detail) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * @param  scheduleName             the name of the schedule that fired
     * @param  startedAt                when the attempt began
     * @param  duration                 how long the task ran
     * @param  outcome                  how the attempt ended
     * @param  failureMessage           the failure description, or {@code null}
     * @param  detail                   what the run did, or {@code null}
     * @throws IllegalArgumentException when the duration is negative
     */
    public ScheduleRun {

        Objects.requireNonNull(scheduleName, "scheduleName");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(duration, "duration");
        Objects.requireNonNull(outcome, "outcome");

        if (duration.isNegative()) {

            throw new IllegalArgumentException("The duration of a schedule run must not be negative.");
        }
    }

    /**
     * Creates a run that reports nothing about what it did.
     *
     * @param scheduleName   the name of the schedule that fired
     * @param startedAt      when the attempt began
     * @param duration       how long the task ran
     * @param outcome        how the attempt ended
     * @param failureMessage the failure description, or {@code null}
     */
    public ScheduleRun(
        final String scheduleName, final Instant startedAt, final Duration duration, final ScheduleOutcome outcome,
        final @Nullable String failureMessage) {

        this(scheduleName, startedAt, duration, outcome, failureMessage, null);
    }

    /**
     * Returns this run with what it did.
     *
     * @param  what the detail the task reported, or {@code null} for none
     * @return      the run carrying the detail.
     */
    public ScheduleRun withDetail(final @Nullable ScheduleRunDetail what) {

        return new ScheduleRun(scheduleName, startedAt, duration, outcome, failureMessage, what);
    }

    /**
     * Creates the record of a run that completed without throwing.
     *
     * @param  scheduleName the name of the schedule that fired
     * @param  startedAt    when the run began
     * @param  duration     how long the task ran
     * @return              the run.
     */
    public static ScheduleRun succeeded(final String scheduleName, final Instant startedAt, final Duration duration) {

        return new ScheduleRun(scheduleName, startedAt, duration, ScheduleOutcome.SUCCEEDED, null);
    }

    /**
     * Creates the record of a run that threw.
     *
     * @param  scheduleName the name of the schedule that fired
     * @param  startedAt    when the run began
     * @param  duration     how long the task ran before throwing
     * @param  failure      the exception the task threw
     * @return              the run.
     */
    public static ScheduleRun failed(
        final String scheduleName, final Instant startedAt, final Duration duration, final Throwable failure) {

        Objects.requireNonNull(failure, "failure");
        String message = failure.getMessage();

        if (message == null) {

            message = failure.getClass().getName();
        }
        return new ScheduleRun(scheduleName, startedAt, duration, ScheduleOutcome.FAILED, message);
    }

    /**
     * Creates the record of an attempt that was passed over without running.
     *
     * @param  scheduleName the name of the schedule that came due
     * @param  startedAt    when the attempt was evaluated
     * @param  outcome      why it was passed over
     * @return              the run.
     */
    public static
        ScheduleRun passedOver(final String scheduleName, final Instant startedAt, final ScheduleOutcome outcome) {

        return new ScheduleRun(scheduleName, startedAt, Duration.ZERO, outcome, null);
    }
}
