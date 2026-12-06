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

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * How one firing of a schedule does its work and how its cluster lock is released.
 *
 * <p>
 * A blocking task completes before {@link #start()} returns and releases its lock inline. A publisher task
 * completes whenever its publisher terminates, which can be on an event-loop thread that must not wait on a
 * lock store, so its lock is released on a scheduler thread instead.
 * </p>
 *
 * @param  start   starts one firing and returns the future that completes when the work has ended, with what the
 *                 work said it did or {@code null} when it said nothing.
 * @param  release runs the release of the firing's cluster lock.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record TaskExecution(Supplier<CompletableFuture<@Nullable ScheduleRunDetail>> start, Executor release) {

    /** The name of the task argument, in the null checks. */
    private static final String TASK = "task";

    /**
     * Creates the execution of work that finishes on the calling thread.
     *
     * @param  task the work.
     * @return      the execution.
     */
    static TaskExecution blocking(final Runnable task) {

        Objects.requireNonNull(task, TASK);
        return reporting(() -> {

            task.run();
            return null;
        });
    }

    /**
     * Creates the execution of work that finishes on the calling thread and answers what it did.
     *
     * @param  task the work; a {@code null} answer reports nothing.
     * @return      the execution.
     */
    static TaskExecution reporting(final Supplier<? extends @Nullable RunReporting> task) {

        Objects.requireNonNull(task, TASK);
        // supplyAsync on an inline executor captures any throwable the task raises without a broad catch clause.
        return new TaskExecution(() -> CompletableFuture.supplyAsync(() -> detailOf(task.get()), Runnable::run),
            Runnable::run);
    }

    private static @Nullable ScheduleRunDetail detailOf(final @Nullable RunReporting reported) {

        if (reported == null) {

            return null;
        }
        return reported.runDetail();
    }

    /**
     * Creates the execution of work that is a publisher subscribed to on each firing.
     *
     * @param  task      supplies the publisher on each firing.
     * @param  scheduler the scheduler that bounds the run and releases the lock off the signal thread.
     * @param  timeout   the longest a run may take before its subscription is cancelled.
     * @return           the execution.
     */
    static TaskExecution publisher(
        final Supplier<? extends Flow.Publisher<?>> task, final TaskScheduler scheduler, final Duration timeout) {

        Objects.requireNonNull(task, TASK);
        Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(timeout, "timeout");
        return new TaskExecution(() -> PublisherRun.start(task, scheduler, timeout), offThread(scheduler));
    }

    private static Executor offThread(final TaskScheduler scheduler) {

        return release -> {

            try {

                scheduler.schedule(release, scheduler.getClock().instant());
            } catch (final TaskRejectedException rejected) {

                // The scheduler is shutting down, where no event loop is left to protect; release in place.
                release.run();
            }
        };
    }
}
