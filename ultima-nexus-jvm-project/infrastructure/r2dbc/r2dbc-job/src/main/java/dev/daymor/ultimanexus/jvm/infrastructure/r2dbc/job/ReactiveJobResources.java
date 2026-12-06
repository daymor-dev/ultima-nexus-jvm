/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import reactor.core.Disposable;
import reactor.core.Disposables;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;

/**
 * What a started reactive worker holds: the bounded scheduler attempts are
 * subscribed on, the poll schedule, the signal that cancels every running
 * attempt, and the claims whose attempts are running.
 *
 * <p>
 * The scheduler has one thread per unit of concurrency the kinds declare in
 * all, because claims never exceed that: an attempt that blocks takes one of
 * these threads and never an event loop.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobResources resources = ReactiveJobResources.create(kinds);
 *
 * List<JobClaim> interrupted = resources.stop();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
final class ReactiveJobResources {

    /** The name the bounded job scheduler's threads carry. */
    private static final String SCHEDULER_NAME = "ultima-nexus-reactive-job";

    /** How many attempts may wait for a free job thread; claims never exceed the threads, so this is a ceiling. */
    private static final int QUEUED_TASK_CAP = 1_024;

    /** How long an idle job thread is kept before it is released. */
    private static final int IDLE_SECONDS = 60;

    /** The bounded scheduler attempts are subscribed on. */
    private final Scheduler jobScheduler;

    /** The running poll schedule. */
    private final Disposable.Swap polling = Disposables.swap();

    /** Completes when the worker stops, cancelling every running attempt. */
    private final Sinks.Empty<Void> stopping = Sinks.empty();

    /**
     * Set before the running attempts are cancelled, so an attempt ending
     * because of it is handed back rather than recorded as done.
     */
    private final AtomicBoolean stopRequested = new AtomicBoolean();

    /** The claims whose attempts are running, by job. */
    private final Map<String, JobClaim> active = new ConcurrentHashMap<>();

    private ReactiveJobResources(final Scheduler jobScheduler) {

        this.jobScheduler = jobScheduler;
    }

    static ReactiveJobResources create(final Collection<ReactiveJobKind> kinds) {

        final int threads = Math.max(1, kinds.stream().mapToInt(kind -> kind.definition().concurrency()).sum());
        return new ReactiveJobResources(
            Schedulers.newBoundedElastic(threads, QUEUED_TASK_CAP, SCHEDULER_NAME, IDLE_SECONDS, true));
    }

    Scheduler scheduler() {

        return jobScheduler;
    }

    void poll(final Disposable schedule) {

        polling.update(schedule);
    }

    Mono<Void> stopped() {

        return stopping.asMono();
    }

    void track(final JobClaim claim) {

        active.put(claim.job().id(), claim);
    }

    void untrack(final JobClaim claim) {

        active.remove(claim.job().id());
    }

    boolean isStopping() {

        return stopRequested.get();
    }

    List<JobClaim> stop() {

        stopRequested.set(true);
        final List<JobClaim> interrupted = List.copyOf(active.values());
        polling.dispose();
        stopping.emitEmpty(Sinks.EmitFailureHandler.FAIL_FAST);
        return interrupted;
    }

    void dispose() {

        polling.dispose();
        jobScheduler.dispose();
    }
}
