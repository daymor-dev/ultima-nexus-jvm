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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * The port an infrastructure backend implements to run tasks on a schedule.
 *
 * <p>
 * This is the seam between the clock and the application. A generated
 * registration hands the port a {@link ScheduleDefinition} and a
 * {@link Runnable} that invokes the use case; the backend owns the threads,
 * the timing, and — where the application is clustered — the lock that keeps
 * a run from happening on every node at once. No scheduling library appears
 * in this interface, so a test can implement it by firing ticks by hand.
 * </p>
 *
 * <p>
 * Registration is idempotent by {@link ScheduleDefinition#name()}: registering
 * a name that is already live replaces the previous definition and task, which
 * is what lets an operator retune a cadence without a restart.
 * </p>
 *
 * <p>
 * A reactive application registers its work with
 * {@link #registerReactive(ScheduleDefinition, Supplier)}: the task is a
 * {@link Flow.Publisher} that the backend subscribes to on each firing, so a
 * run ends when the publisher terminates and no thread waits for it. The run
 * record, the overrun policy and the cluster lock all follow the publisher's
 * lifetime rather than the call that subscribed to it.
 * </p>
 *
 * {@snippet :
 *
 * scheduledTaskPort.register(ScheduleDefinition.cron("nightly-expiry", "0 0 2 * * *", ZoneId.of("UTC"), Duration.ZERO),
 *     () -> expiryUseCase.expireStale());
 *
 * scheduledTaskPort.registerReactive(
 *     ScheduleDefinition.fixedDelay("token-purge", Duration.ofMinutes(5), Duration.ZERO),
 *     () -> tokenUseCase.purgeExpired());
 *
 * scheduledTaskPort.runNow("nightly-expiry");
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleDefinition
 * @since  0.9.0
 */
public interface ScheduledTaskPort {

    /**
     * Registers {@code task} to fire on {@code definition}, replacing any
     * schedule already live under the same name.
     *
     * @param definition the cadence to fire on
     * @param task       the work to run on each firing
     */
    void register(ScheduleDefinition definition, Runnable task);

    /**
     * Registers a publisher-returning {@code task} to fire on {@code definition},
     * replacing any schedule already live under the same name.
     *
     * <p>
     * Each firing calls {@code task} for a fresh publisher and subscribes to it
     * with unbounded demand; the emitted values are discarded, except those that implement {@link RunReporting},
     * which are merged into the {@link ScheduleRunDetail} recorded with the run. The run ends,
     * and its {@link ScheduleRun} is recorded, when the publisher completes,
     * fails, or exceeds the backend's run timeout, in which case the
     * subscription is cancelled and the run is recorded as failed. Nothing
     * blocks a thread for the duration of the run.
     * </p>
     *
     * @param definition the cadence to fire on
     * @param task       supplies the publisher that performs the work on each firing
     */
    void registerReactive(ScheduleDefinition definition, Supplier<? extends Flow.Publisher<?>> task);

    /**
     * Registers a task that says what each run did, to fire on {@code definition}, replacing any schedule already
     * live under the same name.
     *
     * <p>
     * The value the task returns is recorded with the run as its {@link ScheduleRunDetail}, so an operator learns
     * that a run found nothing to do rather than only that it did not fail; a task that returns {@code null}
     * reports nothing. A backend that cannot keep a detail runs the task and drops the value, which is what this
     * default does.
     * </p>
     *
     * @param definition the cadence to fire on
     * @param task       the work to run on each firing, answering what it did
     */
    default void registerReporting(
        final ScheduleDefinition definition, final Supplier<? extends @Nullable RunReporting> task) {

        register(definition, task::get);
    }

    /**
     * Cancels the schedule registered under {@code name}, leaving a run that
     * is already in flight to finish.
     *
     * @param  name the schedule name
     * @return      {@code true} when a schedule was live under that name.
     */
    boolean cancel(String name);

    /**
     * Returns the definitions currently registered, in registration order.
     *
     * @return the live definitions, never {@code null}.
     */
    List<ScheduleDefinition> schedules();

    /**
     * Returns when the schedule named {@code name} is next expected to fire.
     *
     * <p>
     * Empty when no schedule is registered under that name, or when the
     * backend cannot project a next firing.
     * </p>
     *
     * @param  name the schedule name
     * @return      the next expected firing.
     */
    Optional<Instant> nextFireTime(String name);

    /**
     * Returns the most recent recorded firing of the schedule named
     * {@code name}, empty when it has not fired yet on this instance.
     *
     * @param  name the schedule name
     * @return      the last run.
     */
    Optional<ScheduleRun> lastRun(String name);

    /**
     * Fires the schedule named {@code name} immediately, without disturbing
     * its cadence.
     *
     * <p>
     * The run is subject to the same {@link OverrunPolicy} as a scheduled
     * firing, so triggering a task that is already running under
     * {@link OverrunPolicy#SKIP} yields {@link ScheduleOutcome#SKIPPED} rather
     * than a second concurrent run.
     * </p>
     *
     * <p>
     * For a task registered with {@link #registerReactive(ScheduleDefinition, Supplier)}
     * the call waits for the publisher to terminate, for at most the backend's
     * run timeout. Do not call it from an event-loop thread; use
     * {@link #runNowAsync(String)} there.
     * </p>
     *
     * @param  name the schedule name
     * @return      the resulting run, empty when no schedule is registered
     *              under that name.
     */
    Optional<ScheduleRun> runNow(String name);

    /**
     * Fires the schedule named {@code name} immediately like {@link #runNow(String)},
     * without holding the calling thread while a reactive task runs.
     *
     * @param  name the schedule name
     * @return      a stage completing with the resulting run, or with an empty
     *              result when no schedule is registered under that name.
     */
    CompletionStage<Optional<ScheduleRun>> runNowAsync(String name);
}
