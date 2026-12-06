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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Flow;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.TaskScheduler;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.RunReporting;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * One subscription to a task's publisher, completed by the publisher's terminal signal.
 *
 * <p>
 * The subscriber asks for unbounded demand and discards every value except those that say what the run did: a
 * scheduled run is about its effect, not its result, but a value implementing {@link RunReporting} is merged into
 * the detail the run completes with (one per tenant, for a sweep that runs once per tenant). The run is bounded by a
 * timeout that cancels the subscription and fails the run, so a publisher
 * that never terminates cannot hold the overrun guard or the cluster lock forever.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PublisherRun {

    /** The subscription of the run, once the publisher hands it over. */
    private final AtomicReference<Flow.Subscription> subscription = new AtomicReference<>();

    /** Completed by the publisher's terminal signal or by the timeout, with what the run said it did. */
    private final CompletableFuture<@Nullable ScheduleRunDetail> done = new CompletableFuture<>();

    /** What the values emitted so far said, merged; only the subscriber's signals write it, one at a time. */
    private final AtomicReference<@Nullable ScheduleRunDetail> reported = new AtomicReference<>();

    private PublisherRun() {

        // Created by start
    }

    /**
     * Calls {@code task} for a publisher, subscribes to it and returns the future of its termination.
     *
     * @param  task      supplies the publisher.
     * @param  scheduler the scheduler the timeout is submitted to.
     * @param  timeout   the longest the run may take.
     * @return           the future completing when the publisher terminates, with what the run reported or
     *                   {@code null}, or exceptionally on failure or timeout.
     */
    static CompletableFuture<@Nullable ScheduleRunDetail> start(
        final Supplier<? extends Flow.Publisher<?>> task, final TaskScheduler scheduler, final Duration timeout) {

        // supplyAsync on an inline executor captures anything the supplier raises without a broad catch clause.
        return CompletableFuture.<Flow.Publisher<?>>supplyAsync(task::get, Runnable::run)
            .thenCompose(publisher -> new PublisherRun().subscribe(publisher, scheduler, timeout));
    }

    private CompletableFuture<@Nullable ScheduleRunDetail> subscribe(
        final Flow.Publisher<?> publisher, final TaskScheduler scheduler, final Duration timeout) {

        final ScheduledFuture<?> deadline
            = scheduler.schedule(() -> expire(timeout), scheduler.getClock().instant().plus(timeout));

        done.whenComplete((ignored, failure) -> deadline.cancel(false));
        CompletableFuture.runAsync(() -> publisher.subscribe(new Collector()), Runnable::run).exceptionally(failure -> {

            done.completeExceptionally(unwrap(failure));
            return null;
        });
        return done;
    }

    private void expire(final Duration timeout) {

        final Flow.Subscription held = subscription.get();

        if (held != null) {

            held.cancel();
        }
        done.completeExceptionally(new TimeoutException("The run exceeded its timeout of " + timeout + "."));
    }

    private static ScheduleRunDetail merged(final @Nullable ScheduleRunDetail so, final ScheduleRunDetail next) {

        if (so == null) {

            return next;
        }
        return so.merge(next);
    }

    private static Throwable unwrap(final Throwable failure) {

        if (failure instanceof CompletionException && failure.getCause() != null) {

            return failure.getCause();
        }
        return failure;
    }

    /** Requests everything, keeps what the values report and completes the run on the terminal signal. */
    private final class Collector implements Flow.Subscriber<Object> {

        @Override
        public void onSubscribe(final Flow.Subscription next) {

            if (!subscription.compareAndSet(null, next) || done.isDone()) {

                next.cancel();
                return;
            }
            next.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final Object item) {

            // A scheduled run is about its effect, so the values it emits are dropped unless they say what it did.
            if (item instanceof RunReporting reporting) {

                reported.accumulateAndGet(reporting.runDetail(), PublisherRun::merged);
            }
        }

        @Override
        public void onError(final Throwable failure) {

            done.completeExceptionally(failure);
        }

        @Override
        public void onComplete() {

            done.complete(reported.get());
        }
    }
}
