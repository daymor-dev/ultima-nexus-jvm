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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

/**
 * Works the background-job queue on the blocking stack.
 *
 * <p>
 * Each poll deletes finished jobs past their retention, cancels waiting jobs
 * a newer one replaces, and then, per declared kind, hands back the jobs
 * whose lease lapsed and claims as many due ones as the kind has free
 * capacity for. Polls run one at a time on a single scheduler thread, so two
 * polls never claim past a kind's concurrency; a poll that fails is logged
 * and the next one runs on schedule.
 * </p>
 *
 * <p>
 * Each claimed job runs on its own virtual thread, never a request thread,
 * under the kind's deadline: an attempt still running at the deadline is
 * recorded as a failed attempt and interrupted. Every outcome is recorded
 * through the claim's token, so a result arriving after the job was handed to
 * another worker is discarded instead of overwriting that worker's. Stopping
 * the worker interrupts the running attempts and hands their jobs back, due
 * at once, rather than leaving them to wait out their lease.
 * </p>
 *
 * <p>
 * Polls read every tenant's jobs: claiming, recovery, supersession and
 * retention are the worker's own bookkeeping. Each job then runs, with its
 * retry and give-up callbacks, under the tenant it was enqueued under, and a
 * job enqueued with no tenant runs with none.
 * </p>
 *
 * <p>
 * Under the schema-per-tenant strategy every tenant's schema holds a queue of its own, so one poll reads
 * one queue. A worker given the application's {@link TenantRuns} polls the default schema's queue (the jobs enqueued
 * with no tenant) and then each listed tenant's, with that tenant bound, and records every outcome of a claimed job
 * with the job's tenant bound as well, so the transition reaches the queue the job was claimed from.
 * </p>
 *
 * {@snippet :
 *
 * JobWorker worker = new JobWorker(store, List.of(reportRenderer), settings, Clock.systemUTC(),
 *     ObservationRegistry.NOOP, JobTenants.of(tenantContext));
 * worker.start();
 * }
 *
 * @author Malcolm Rozé
 * @see    JobHandler
 * @since  0.9.0
 */
public final class JobWorker implements SmartLifecycle {

    /** Records the jobs and their transitions. */
    private final JobStorePort store;

    /** The declared kinds, each with its handler and running count. */
    private final List<JobKind> kinds;

    /** How the worker polls, leases and lets go. */
    private final JobWorkerSettings settings;

    /** Stamps every transition. */
    private final Clock clock;

    /** Runs one claimed attempt and records how it ended. */
    private final JobAttemptRunner runner;

    /** Runs work per tenant when each tenant's schema holds its own queue, {@code null} when one queue serves all. */
    private final @Nullable TenantRuns schemas;

    /** The threads of a started worker; {@code null} while stopped. */
    private final AtomicReference<@Nullable JobWorkerThreads> threads = new AtomicReference<>();

    /**
     * Creates the worker.
     *
     * @param  store                 records the jobs and their transitions.
     * @param  handlers              the declared handlers, one per kind.
     * @param  settings              how the worker polls, leases and lets go.
     * @param  clock                 stamps every transition.
     * @param  observationRegistry   receives one observation per attempt.
     * @param  tenants               binds each job's tenant around its handler.
     * @throws IllegalStateException when two handlers declare the same kind.
     */
    public JobWorker(
        final JobStorePort store, final Collection<JobHandler> handlers, final JobWorkerSettings settings,
        final Clock clock, final ObservationRegistry observationRegistry, final JobTenants tenants) {

        this(store, handlers, settings, clock, observationRegistry, tenants, null);
    }

    /**
     * Creates the worker of an application whose tenants each keep a queue in a schema of their own.
     *
     * @param  store                 records the jobs and their transitions.
     * @param  handlers              the declared handlers, one per kind.
     * @param  settings              how the worker polls, leases and lets go.
     * @param  clock                 stamps every transition.
     * @param  observationRegistry   receives one observation per attempt.
     * @param  tenants               binds each job's tenant around its handler.
     * @param  schemaTenants         runs work per tenant: every poll covers the default queue and each listed
     *                               tenant's; {@code null} when one queue serves every tenant.
     * @throws IllegalStateException when two handlers declare the same kind.
     */
    public JobWorker(
        final JobStorePort store, final Collection<JobHandler> handlers, final JobWorkerSettings settings,
        final Clock clock, final ObservationRegistry observationRegistry, final JobTenants tenants,
        final @Nullable TenantRuns schemaTenants) {

        this.schemas = schemaTenants;
        this.store = Objects.requireNonNull(store, "store");
        this.kinds = handlers.stream().map(JobKind::of).toList();
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.runner
            = new JobAttemptRunner(store, clock, Objects.requireNonNull(observationRegistry, "observationRegistry"),
                Objects.requireNonNull(tenants, "tenants"));
        JobDefinitions.byKind(kinds.stream().map(JobKind::definition).toList());
    }

    @Override
    public void start() {

        final JobWorkerThreads started = JobWorkerThreads.create();

        if (threads.compareAndSet(null, started)) {

            started.schedule(this::poll, settings);
        } else {

            started.shutdown(settings.shutdownGrace());
        }
    }

    @Override
    public void stop() {

        final JobWorkerThreads running = threads.getAndSet(null);

        if (running != null) {

            running.shutdown(settings.shutdownGrace());
        }
    }

    @Override
    public boolean isRunning() {

        return threads.get() != null;
    }

    /**
     * Runs one poll: retention, supersession, then recovery and claims per
     * kind.
     *
     * <p>
     * Scheduled by {@link #start()}; exposed so a test drives a poll without
     * waiting for the schedule. Does nothing while the worker is stopped.
     * </p>
     *
     * {@snippet :
     *
     * worker.poll();
     * }
     */
    public void poll() {

        final JobWorkerThreads running = threads.get();

        if (running == null) {

            return;
        }
        sweep(running);

        if (schemas != null) {

            for (final String tenant: schemas.tenants()) {

                schemas.within(tenant, () -> sweep(running));
            }
        }
    }

    private void sweep(final JobWorkerThreads running) {

        final Instant now = clock.instant();
        store.purgeFinished(now.minus(settings.retention()));
        store.supersedeWaiting(now);
        kinds.forEach(kind -> pollKind(running, kind, now));
    }

    private void pollKind(final JobWorkerThreads running, final JobKind kind, final Instant now) {

        final JobDefinition definition = kind.definition();
        store.recoverExpired(definition.kind(), definition.retryPolicy().maxAttempts(), now)
            .stream()
            .filter(job -> job.state() == JobState.FAILED)
            .forEach(job -> runner.abandoned(kind, job));
        final int free = kind.freeCapacity();

        if (free > 0) {

            store.claim(definition.kind(), free, now, settings.leaseUntil(definition, now))
                .forEach(claim -> launch(running, kind, claim));
        }
    }

    private void launch(final JobWorkerThreads running, final JobKind kind, final JobClaim claim) {

        kind.started();

        try {

            running.execute(() -> supervise(running, kind, claim));
        } catch (final RejectedExecutionException stopping) {

            kind.finished();
            runner.handBack(claim);
        }
    }

    private void supervise(final JobWorkerThreads running, final JobKind kind, final JobClaim claim) {

        try {

            inQueueOf(claim, () -> runner.supervise(running, kind, claim));
        } finally {

            kind.finished();
        }
    }

    // The outcome is recorded in the queue the job was claimed from: that of the job's tenant when each tenant keeps
    // its own, the only one otherwise.
    private void inQueueOf(final JobClaim claim, final Runnable work) {

        final @Nullable String tenant = claim.job().tenant();

        if (schemas == null || tenant == null) {

            work.run();
        } else {

            schemas.within(tenant, work);
        }
    }
}
