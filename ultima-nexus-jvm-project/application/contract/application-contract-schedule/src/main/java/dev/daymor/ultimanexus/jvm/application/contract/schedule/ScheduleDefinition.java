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
import java.time.ZoneId;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * An immutable declaration of <em>when</em> a task runs.
 *
 * <p>
 * A definition names a cadence in JDK types only — no scheduling library
 * appears in its signature — so the same value drives a thread-pool
 * scheduler, a lock-guarded clustered scheduler, or a test harness that
 * fires ticks by hand. Exactly one cadence is set, selected by
 * {@link #kind()}: {@link #cron(String, String, ZoneId, Duration)} carries an
 * expression and a zone, while {@link #fixedRate(String, Duration, Duration)}
 * and {@link #fixedDelay(String, Duration, Duration)} carry an interval.
 * </p>
 *
 * <p>
 * {@link #name()} is the stable identity an operator tunes the cadence by and
 * a clustered backend locks on, so it must be unique within an application.
 * {@link #overrunPolicy()} decides what a backend does when a run is still
 * going as the next one comes due.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleDefinition nightly
 *     = ScheduleDefinition.cron("nightly-expiry", "0 0 2 * * *", ZoneId.of("UTC"), Duration.ZERO);
 *
 * ScheduleDefinition poll = ScheduleDefinition.fixedDelay("inbox-poll", Duration.ofSeconds(30), Duration.ZERO);
 * }
 *
 * @param  name          the unique logical schedule name
 * @param  kind          which cadence component is set
 * @param  cron          the cron expression, or {@code null} unless
 *                       {@link #kind()} is {@link ScheduleKind#CRON}
 * @param  zone          the zone the cron expression is evaluated in, or
 *                       {@code null} unless {@link #kind()} is
 *                       {@link ScheduleKind#CRON}
 * @param  interval      the rate or delay, or {@code null} when
 *                       {@link #kind()} is {@link ScheduleKind#CRON}
 * @param  initialDelay  the pause before the first run, never negative
 * @param  overrunPolicy what to do when the previous run is still going
 * @author               Malcolm Rozé
 * @see                  ScheduledTaskPort
 * @since                0.9.0
 */
public record ScheduleDefinition(
    String name, ScheduleKind kind, @Nullable String cron, @Nullable ZoneId zone, @Nullable Duration interval,
    Duration initialDelay, OverrunPolicy overrunPolicy) {

    /**
     * Canonical constructor enforcing that the cadence components match
     * {@link #kind()} and that no duration is negative.
     *
     * @param  name                     the unique logical schedule name
     * @param  kind                     which cadence component is set
     * @param  cron                     the cron expression, or {@code null}
     * @param  zone                     the cron evaluation zone, or {@code null}
     * @param  interval                 the rate or delay, or {@code null}
     * @param  initialDelay             the pause before the first run
     * @param  overrunPolicy            what to do when a run overruns
     * @throws IllegalArgumentException when the components do not match the
     *                                  kind, when the name is blank, or when a
     *                                  duration is negative or a non-positive
     *                                  interval
     */
    public ScheduleDefinition {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(initialDelay, "initialDelay");
        Objects.requireNonNull(overrunPolicy, "overrunPolicy");

        if (name.isBlank()) {

            throw new IllegalArgumentException("A schedule name must not be blank.");
        }

        if (initialDelay.isNegative()) {

            throw new IllegalArgumentException(describe(name, "must not carry a negative initial delay"));
        }
        validateCadence(name, kind, cron, interval);
    }

    private static void validateCadence(
        final String name, final ScheduleKind kind, @Nullable final String cron, @Nullable final Duration interval) {

        if (kind == ScheduleKind.CRON) {

            validateCronCadence(name, cron, interval);
        } else {

            validateIntervalCadence(name, cron, interval);
        }
    }

    private static
        void validateCronCadence(final String name, @Nullable final String cron, @Nullable final Duration interval) {

        if (cron == null || cron.isBlank()) {

            throw new IllegalArgumentException(describe(name, "is cron-based but carries no expression"));
        }

        if (interval != null) {

            throw new IllegalArgumentException(describe(name, "is cron-based and must not also carry an interval"));
        }
    }

    private static void validateIntervalCadence(
        final String name, @Nullable final String cron, @Nullable final Duration interval) {

        if (interval == null) {

            throw new IllegalArgumentException(describe(name, "is interval-based but carries no interval"));
        }

        if (interval.isZero() || interval.isNegative()) {

            throw new IllegalArgumentException(describe(name, "must carry a positive interval"));
        }

        if (cron != null) {

            throw new IllegalArgumentException(
                describe(name, "is interval-based and must not also carry a cron expression"));
        }
    }

    private static String describe(final String name, final String problem) {

        return "Schedule '" + name + "' " + problem + ".";
    }

    /**
     * Creates a cron-based definition that skips a run while the previous one
     * is still going.
     *
     * @param  name         the unique logical schedule name
     * @param  cron         the cron expression
     * @param  zone         the zone the expression is evaluated in
     * @param  initialDelay the pause before the first run
     * @return              the definition.
     */
    public static
        ScheduleDefinition cron(final String name, final String cron, final ZoneId zone, final Duration initialDelay) {

        Objects.requireNonNull(zone, "zone");
        return new ScheduleDefinition(name, ScheduleKind.CRON, cron, zone, null, initialDelay, OverrunPolicy.SKIP);
    }

    /**
     * Creates a fixed-rate definition that skips a run while the previous one
     * is still going.
     *
     * @param  name         the unique logical schedule name
     * @param  rate         the period from one start to the next
     * @param  initialDelay the pause before the first run
     * @return              the definition.
     */
    public static ScheduleDefinition fixedRate(final String name, final Duration rate, final Duration initialDelay) {

        return new ScheduleDefinition(name, ScheduleKind.FIXED_RATE, null, null, rate, initialDelay,
            OverrunPolicy.SKIP);
    }

    /**
     * Creates a fixed-delay definition.
     *
     * <p>
     * A fixed delay is measured from the end of one run to the start of the
     * next, so runs cannot overlap and the overrun policy is
     * {@link OverrunPolicy#CONCURRENT} — there is nothing to guard against.
     * </p>
     *
     * @param  name         the unique logical schedule name
     * @param  delay        the pause between the end of a run and the next start
     * @param  initialDelay the pause before the first run
     * @return              the definition.
     */
    public static ScheduleDefinition fixedDelay(final String name, final Duration delay, final Duration initialDelay) {

        return new ScheduleDefinition(name, ScheduleKind.FIXED_DELAY, null, null, delay, initialDelay,
            OverrunPolicy.CONCURRENT);
    }

    /**
     * Returns a copy of this definition with a different overrun policy.
     *
     * @param  policy the policy to apply
     * @return        the adjusted definition.
     */
    public ScheduleDefinition withOverrunPolicy(final OverrunPolicy policy) {

        return new ScheduleDefinition(name, kind, cron, zone, interval, initialDelay, policy);
    }
}
