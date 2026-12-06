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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.TaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.SchedulerPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * The default scheduling backend, driving the neutral port with Spring's
 * {@link TaskScheduler}.
 *
 * <p>
 * Each registration becomes a {@link org.springframework.scheduling.Trigger} — a
 * {@link org.springframework.scheduling.support.CronTrigger} for a
 * cron cadence, a {@link org.springframework.scheduling.support.PeriodicTrigger} for a rate or a delay — so the
 * cadence is evaluated by the scheduler rather than by a fixed
 * {@code @Scheduled} attribute resolved once at startup. That is what lets a
 * schedule be registered from configuration, replaced while the application
 * runs, and cancelled.
 * </p>
 *
 * <p>
 * Registrations are kept in insertion order so an administrative view lists
 * schedules in the order the application declared them.
 * </p>
 *
 * <p>
 * Given a {@link ScheduleLockPort}, each due run is claimed before the work
 * starts, so several instances sharing these schedules run each one once
 * rather than once apiece. Without one every run belongs to this instance,
 * which is what a single-node application wants.
 * </p>
 *
 * <p>
 * A run has no signed-in user, so given a configured {@link InboundPrincipal}
 * each run — due or requested — acts as it, through the
 * {@link InboundPrincipalBinder} that installs it in the security context for
 * the run's duration. A task reaching an owned entity then owns what it files and
 * reaches only the rows it owns. Without a configured principal a run binds
 * nothing and every write to an owned entity is refused.
 * </p>
 *
 * <p>
 * A publisher task ({@link #registerReactive}) is subscribed to on the scheduler thread that fires it, and the
 * thread is released as soon as the subscription is made. The run ends on the publisher's terminal signal, or when
 * the {@link ReactiveSettings#runTimeout() run timeout} expires and the subscription is cancelled. The cluster
 * lock is claimed on the firing thread and released on a scheduler thread once the run has ended, so a blocking
 * lock store is never called from the thread that delivers the terminal signal. A publisher run acts as the
 * configured principal through the {@link ReactiveInboundPrincipalBinder}, which carries it in the subscription
 * rather than in a thread.
 * </p>
 *
 * <p>
 * A task registered with {@link #registerReporting} answers what it did, and a publisher task emits values that
 * implement {@link RunReporting}; either becomes the {@code ScheduleRunDetail}
 * kept with the run, so a run that found nothing to do says so. A task that reports nothing records no detail.
 * </p>
 *
 * {@snippet :
 *
 * ScheduledTaskPort port = new SpringScheduledTaskAdapter(taskScheduler, Clock.systemUTC());
 * port.register(ScheduleDefinition.fixedDelay("poll", Duration.ofSeconds(30), Duration.ZERO), this::poll);
 * port.registerReactive(ScheduleDefinition.fixedDelay("purge", Duration.ofMinutes(5), Duration.ZERO), tokens::purge);
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduledTaskPort
 * @since  0.9.0
 */
public class SpringScheduledTaskAdapter implements ScheduledTaskPort {

    /** The name of the task argument, in the null checks. */
    private static final String TASK = "task";

    /** The scheduler the triggers are submitted to. */
    private final TaskScheduler taskScheduler;

    /** The clock the run timestamps are read from. */
    private final Clock clock;

    /** Grants the right to run when several instances share a schedule. */
    private final ScheduleLockPort lockPort;

    /** Makes each run act as the principal. */
    private final RunPrincipal acting;

    /** Carries the principal into, and bounds, a publisher run. */
    private final ReactiveSettings reactiveSettings;

    /**
     * The live registrations, keyed by schedule name.
     *
     * <p>
     * A {@link LinkedHashMap} preserves registration order for the
     * administrative listing; the synchronized wrapper makes registration and
     * cancellation safe from a scheduler thread. Listing copies the values
     * rather than iterating the live view, which the wrapper would require an
     * external lock for.
     * </p>
     */
    private final Map<String, Registration> registrations = Collections.synchronizedMap(new LinkedHashMap<>());

    /**
     * Creates a single-node backend, where every due run belongs to this
     * instance.
     *
     * @param taskScheduler the scheduler the triggers are submitted to
     * @param clock         the clock the run timestamps are read from
     */
    public SpringScheduledTaskAdapter(final TaskScheduler taskScheduler, final Clock clock) {

        this(taskScheduler, clock, InboundPrincipalBinder.noop(), SchedulerPrincipal.anonymous());
    }

    /**
     * Creates a single-node backend whose runs act as the given principal.
     *
     * @param taskScheduler   the scheduler the triggers are submitted to
     * @param clock           the clock the run timestamps are read from
     * @param principalBinder installs the principal for each run
     * @param principal       the principal each run acts as; one that is not
     *                        configured binds nothing
     */
    public SpringScheduledTaskAdapter(
        final TaskScheduler taskScheduler, final Clock clock, final InboundPrincipalBinder principalBinder,
        final InboundPrincipal principal) {

        this(taskScheduler, clock, definition -> Optional.of(() -> {

            // A single instance owns every run outright, so there is nothing to release.
        }), principalBinder, principal);
    }

    /**
     * Creates a backend that claims each due run through the given lock,
     * so several instances sharing these schedules run each one once.
     *
     * @param taskScheduler the scheduler the triggers are submitted to
     * @param clock         the clock the run timestamps are read from
     * @param lockPort      grants the right to run a due schedule
     */
    public SpringScheduledTaskAdapter(
        final TaskScheduler taskScheduler, final Clock clock, final ScheduleLockPort lockPort) {

        this(taskScheduler, clock, lockPort, InboundPrincipalBinder.noop(), SchedulerPrincipal.anonymous());
    }

    /**
     * Creates a backend that claims each due run through the given lock and
     * runs it as the given principal.
     *
     * @param taskScheduler   the scheduler the triggers are submitted to
     * @param clock           the clock the run timestamps are read from
     * @param lockPort        grants the right to run a due schedule
     * @param principalBinder installs the principal for each run
     * @param principal       the principal each run acts as; one that is not
     *                        configured binds nothing
     */
    public SpringScheduledTaskAdapter(
        final TaskScheduler taskScheduler, final Clock clock, final ScheduleLockPort lockPort,
        final InboundPrincipalBinder principalBinder, final InboundPrincipal principal) {

        this(taskScheduler, clock, lockPort, principalBinder, principal, ReactiveSettings.defaults());
    }

    /**
     * Creates a backend that claims each due run through the given lock, runs
     * it as the given principal and runs publisher tasks as configured.
     *
     * @param taskScheduler    the scheduler the triggers are submitted to
     * @param clock            the clock the run timestamps are read from
     * @param lockPort         grants the right to run a due schedule
     * @param principalBinder  installs the principal for each blocking run
     * @param principal        the principal each run acts as; one that is not
     *                         configured binds nothing
     * @param reactiveSettings how a publisher run acts as the principal and how long it may take
     */
    public SpringScheduledTaskAdapter(
        final TaskScheduler taskScheduler, final Clock clock, final ScheduleLockPort lockPort,
        final InboundPrincipalBinder principalBinder, final InboundPrincipal principal,
        final ReactiveSettings reactiveSettings) {

        this.reactiveSettings = Objects.requireNonNull(reactiveSettings, "reactiveSettings");
        this.taskScheduler = Objects.requireNonNull(taskScheduler, "taskScheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lockPort = Objects.requireNonNull(lockPort, "lockPort");
        this.acting = new RunPrincipal(Objects.requireNonNull(principalBinder, "principalBinder"),
            Objects.requireNonNull(principal, "principal"), reactiveSettings.binder());
    }

    @Override
    public void register(final ScheduleDefinition definition, final Runnable task) {

        Objects.requireNonNull(task, TASK);
        install(definition, TaskExecution.reporting(acting.blocking(() -> {

            task.run();
            return null;
        })));
    }

    @Override
    public void registerReporting(
        final ScheduleDefinition definition, final Supplier<? extends @Nullable RunReporting> task) {

        Objects.requireNonNull(task, TASK);
        install(definition, TaskExecution.reporting(acting.blocking(task)));
    }

    @Override
    public
        void registerReactive(final ScheduleDefinition definition, final Supplier<? extends Flow.Publisher<?>> task) {

        Objects.requireNonNull(task, TASK);
        install(definition,
            TaskExecution.publisher(acting.reactive(task), taskScheduler, reactiveSettings.runTimeout()));
    }

    private void install(final ScheduleDefinition definition, final TaskExecution execution) {

        Objects.requireNonNull(definition, "definition");
        final ScheduledTask scheduled = new ScheduledTask(definition, execution, clock, lockPort);
        final ScheduledFuture<?> future = taskScheduler.schedule(scheduled::fire, ScheduleTriggers.of(definition));
        final Registration previous = registrations.put(definition.name(), new Registration(scheduled, future));

        if (previous != null) {

            previous.future().cancel(false);
        }
    }

    @Override
    public boolean cancel(final String name) {

        final Registration removed = registrations.remove(name);

        if (removed == null) {

            return false;
        }
        removed.future().cancel(false);
        return true;
    }

    @Override
    public List<ScheduleDefinition> schedules() {

        final List<ScheduleDefinition> definitions = new ArrayList<>();

        for (final Registration registration: snapshot()) {

            definitions.add(registration.task().scheduleDefinition());
        }
        return Collections.unmodifiableList(definitions);
    }

    private List<Registration> snapshot() {

        // toArray on a synchronized map's view is atomic, so no external lock is needed to copy it.
        return List.of(registrations.values().toArray(new Registration[0]));
    }

    @Override
    public Optional<Instant> nextFireTime(final String name) {

        final Registration registration = find(name);

        if (registration == null) {

            return Optional.empty();
        }
        final long millis = registration.future().getDelay(TimeUnit.MILLISECONDS);

        if (millis < 0) {

            return Optional.empty();
        }
        return Optional.of(clock.instant().plusMillis(millis));
    }

    @Override
    public Optional<ScheduleRun> lastRun(final String name) {

        final Registration registration = find(name);

        if (registration == null) {

            return Optional.empty();
        }
        return Optional.ofNullable(registration.task().latestRun());
    }

    @Override
    public Optional<ScheduleRun> runNow(final String name) {

        final Registration registration = find(name);

        if (registration == null) {

            return Optional.empty();
        }
        return Optional.of(ScheduleRuns.await(registration.task().runNow(), reactiveSettings.awaitLimit()));
    }

    @Override
    public CompletionStage<Optional<ScheduleRun>> runNowAsync(final String name) {

        final Registration registration = find(name);

        if (registration == null) {

            return CompletableFuture.completedFuture(Optional.empty());
        }
        return registration.task().runNow().thenApply(Optional::of);
    }

    @Nullable
    private Registration find(final String name) {

        return registrations.get(name);
    }

    private record Registration(ScheduledTask task, ScheduledFuture<?> future) {}
}
