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
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLock;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

/**
 * One registered schedule: its definition, its work, and the record of its
 * last firing.
 *
 * <p>
 * Every firing — whether the clock triggered it or an administrator asked for
 * it — goes through {@link #fire()}, so the overrun guard and the run record
 * behave identically on both paths. The guard is an explicit
 * {@link AtomicBoolean} rather than a reliance on a single-threaded pool:
 * a scheduler backed by virtual threads gives each due run its own thread,
 * which would otherwise let runs pile up.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ScheduleDefinition#overrunPolicy()
 * @since  0.9.0
 */
final class ScheduledTask {

    /** The logger used to report a failing run. */
    private static final Logger LOG = LoggerFactory.getLogger(ScheduledTask.class);

    /** The cadence this task fires on. */
    private final ScheduleDefinition definition;

    /** How the work of one firing runs and how its lock is released. */
    private final TaskExecution execution;

    /** The clock the run timestamps are read from. */
    private final Clock clock;

    /** Grants the right to run when several instances share this schedule. */
    private final ScheduleLockPort lockPort;

    /** Whether a run is currently in flight, guarding against overrun. */
    private final AtomicBoolean running = new AtomicBoolean();

    /** The most recent firing, or {@code null} until the task has fired. */
    private final AtomicReference<@Nullable ScheduleRun> lastRun = new AtomicReference<>();

    /**
     * Creates a task.
     *
     * @param definition the cadence this task fires on.
     * @param execution  how the work runs and how its lock is released.
     * @param clock      the clock the run timestamps are read from.
     * @param lockPort   grants the right to run when several instances share this schedule.
     */
    ScheduledTask(
        final ScheduleDefinition definition, final TaskExecution execution, final Clock clock,
        final ScheduleLockPort lockPort) {

        this.definition = definition;
        this.execution = execution;
        this.clock = clock;
        this.lockPort = lockPort;
    }

    /**
     * Runs the task once because the clock reached a due moment, claiming the
     * cluster lock first so only one instance does the work.
     *
     * <p>
     * The returned stage completes when the work has ended, which for a publisher task is its terminal
     * signal; the call itself never waits for that.
     * </p>
     *
     * @return the stage of the resulting run.
     */
    CompletionStage<ScheduleRun> fire() {

        return guarded(this::runOwned);
    }

    /**
     * Runs the task once because an operator asked for it, without contending
     * for the cluster lock.
     *
     * <p>
     * A due moment is reached by every instance at once, so a clock-triggered
     * run must be claimed. An explicit request is aimed at <em>this</em>
     * instance and is not in competition with anything, so honouring the lock
     * here would answer a deliberate request with
     * {@link ScheduleOutcome#NOT_OWNED} whenever another node happened to hold
     * the lease. The local overrun guard still applies: it protects the task's
     * own state, which an operator cannot opt out of.
     * </p>
     *
     * @return the stage of the resulting run.
     */
    CompletionStage<ScheduleRun> runNow() {

        return guarded(this::runTask);
    }

    private CompletionStage<ScheduleRun> guarded(final Supplier<CompletionStage<ScheduleRun>> run) {

        if (definition.overrunPolicy() == OverrunPolicy.SKIP && !running.compareAndSet(false, true)) {

            return passedOver(ScheduleOutcome.SKIPPED).thenApply(this::record);
        }

        boolean started = false;

        try {

            final CompletionStage<ScheduleRun> stage = run.get();
            started = true;
            return stage.whenComplete((finished, failure) -> running.set(false)).thenApply(this::record);
        } finally {

            if (!started) {

                running.set(false);
            }
        }
    }

    private CompletionStage<ScheduleRun> runOwned() {

        final Optional<ScheduleLock> lock = lockPort.acquire(definition);

        if (lock.isEmpty()) {

            return passedOver(ScheduleOutcome.NOT_OWNED);
        }
        return runHolding(lock.get());
    }

    private CompletionStage<ScheduleRun> passedOver(final ScheduleOutcome outcome) {

        return CompletableFuture.completedFuture(ScheduleRun.passedOver(definition.name(), clock.instant(), outcome));
    }

    private CompletionStage<ScheduleRun> runHolding(final ScheduleLock held) {

        boolean started = false;

        try {

            final CompletionStage<ScheduleRun> stage = runTask();
            started = true;
            return stage.whenComplete((finished, failure) -> release(held));
        } finally {

            if (!started) {

                release(held);
            }
        }
    }

    private void release(final ScheduleLock held) {

        execution.release().execute(held::close);
    }

    private CompletionStage<ScheduleRun> runTask() {

        final Instant startedAt = clock.instant();

        return execution.start().get().handle((detail, failure) -> {

            if (failure == null) {

                return ScheduleRun.succeeded(definition.name(), startedAt, elapsedSince(startedAt)).withDetail(detail);
            }
            final Throwable cause = failureOf(failure);

            if (LOG.isErrorEnabled()) {

                LOG.error("Scheduled task '{}' failed.", definition.name(), cause);
            }
            return ScheduleRun.failed(definition.name(), startedAt, elapsedSince(startedAt), cause);
        });
    }

    private static Throwable failureOf(final Throwable failure) {

        if (failure instanceof CompletionException && failure.getCause() != null) {

            return failure.getCause();
        }
        return failure;
    }

    private Duration elapsedSince(final Instant startedAt) {

        return Duration.between(startedAt, clock.instant());
    }

    private ScheduleRun record(final ScheduleRun run) {

        lastRun.set(run);
        return run;
    }

    ScheduleDefinition scheduleDefinition() {

        return definition;
    }

    @Nullable
    ScheduleRun latestRun() {

        return lastRun.get();
    }
}
