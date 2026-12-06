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

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitions;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

/**
 * Works the background-job queue on the reactive stack.
 *
 * <p>
 * The reactive peer of the blocking worker, with the same poll: retention,
 * supersession, then per declared kind recovery of lapsed leases and claims up
 * to the kind's free capacity. Polls are driven by an interval and never
 * overlap — a tick arriving while a poll runs is dropped — and a poll that
 * fails is logged without ending the schedule. The bookkeeping itself never
 * blocks: every store call is a reactive statement.
 * </p>
 *
 * <p>
 * Each attempt is subscribed on a dedicated bounded scheduler sized to the sum
 * of the kinds' concurrency, so a handler that blocks — a child process, a
 * file conversion — occupies one of those threads and never an event loop.
 * The attempt is cancelled at the kind's deadline and recorded as failed;
 * every outcome is recorded through the claim's token, so a result arriving
 * after another worker took the job over is discarded. Stopping the worker
 * cancels the running attempts and hands their jobs back, due at once.
 * </p>
 *
 * <p>
 * Polls read every tenant's jobs, the worker's own bookkeeping; each job then
 * runs under the tenant it was enqueued under, and a job enqueued with no
 * tenant runs with none.
 * </p>
 *
 * <p>
 * Under the schema-per-tenant strategy every tenant's schema holds a queue of its own, so one poll reads one queue.
 * A worker given the application's {@link TenantRuns} polls the default schema's queue (the jobs enqueued with no
 * tenant) and then each listed tenant's, with the tenant in the context of the poll, and runs and records each
 * claimed job with the job's tenant in its context, so every transition reaches the queue the job was claimed from.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(transcodeHandler), settings, Clock.systemUTC(),
 *     ObservationRegistry.NOOP, JobTenants.of(tenantContext));
 * worker.start();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobHandler
 * @since  0.9.0
 */
public final class ReactiveJobWorker implements SmartLifecycle {

    /** Reports polls that failed and hand-backs that could not run. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ReactiveJobWorker.class);

    /** Records the jobs and their transitions. */
    private final ReactiveJobStorePort store;

    /** The declared kinds, each with its handler and running count. */
    private final List<ReactiveJobKind> kinds;

    /** How the worker polls, leases and lets go. */
    private final JobWorkerSettings settings;

    /** Stamps every transition. */
    private final Clock clock;

    /** Runs one claimed attempt and records how it ended. */
    private final ReactiveJobAttemptRunner runner;

    /** Lists the tenants whose schema holds a queue of its own, {@code null} when one queue serves every tenant. */
    private final @Nullable TenantRuns schemas;

    /** The resources of a started worker; {@code null} while stopped. */
    private final AtomicReference<@Nullable ReactiveJobResources> resources = new AtomicReference<>();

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
    public ReactiveJobWorker(
        final ReactiveJobStorePort store, final Collection<ReactiveJobHandler> handlers,
        final JobWorkerSettings settings, final Clock clock, final ObservationRegistry observationRegistry,
        final JobTenants tenants) {

        this(store, handlers, settings, clock, observationRegistry, tenants, null);
    }

    /**
     * Creates the worker of an application whose tenants each keep a queue in a schema of their own.
     *
     * @param store               records the jobs and their transitions.
     * @param handlers            the declared handlers, one per kind.
     * @param settings            how the worker polls, leases and lets go.
     * @param clock               stamps every transition.
     * @param observationRegistry receives one observation per attempt.
     * @param tenants             binds each job's tenant around its handler.
     * @param schemaTenants       lists the tenants: every poll covers the default queue and each listed tenant's;
     *                            {@code null} when one queue serves every tenant.
     */
    public ReactiveJobWorker(
        final ReactiveJobStorePort store, final Collection<ReactiveJobHandler> handlers,
        final JobWorkerSettings settings, final Clock clock, final ObservationRegistry observationRegistry,
        final JobTenants tenants, final @Nullable TenantRuns schemaTenants) {

        this.schemas = schemaTenants;
        this.store = Objects.requireNonNull(store, "store");
        this.kinds = handlers.stream().map(ReactiveJobKind::of).toList();
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.runner = new ReactiveJobAttemptRunner(store, clock,
            Objects.requireNonNull(observationRegistry, "observationRegistry"),
            new ReactiveJobTenants(Objects.requireNonNull(tenants, "tenants")));
        JobDefinitions.byKind(kinds.stream().map(ReactiveJobKind::definition).toList());
    }

    @Override
    public void start() {

        final ReactiveJobResources started = ReactiveJobResources.create(kinds);

        if (resources.compareAndSet(null, started)) {

            started.poll(Flux.interval(settings.startDelay(), settings.pollInterval())
                .onBackpressureDrop()
                .concatMap(tick -> poll().onErrorResume(ReactiveJobWorker::reportPollFailure), 1)
                .subscribe());
        } else {

            started.dispose();
        }
    }

    @Override
    public void stop() {

        final ReactiveJobResources running = resources.getAndSet(null);

        if (running == null) {

            return;
        }
        final List<JobClaim> interrupted = running.stop();
        Flux.fromIterable(interrupted)
            .concatMap(runner::handBack)
            .then()
            .timeout(settings.shutdownGrace())
            .onErrorResume(ReactiveJobWorker::reportHandBackFailure)
            .block();
        running.dispose();
    }

    @Override
    public boolean isRunning() {

        return resources.get() != null;
    }

    /**
     * Runs one poll: retention, supersession, then recovery and claims per
     * kind; each claimed attempt is started without being waited for.
     *
     * <p>
     * Scheduled by {@link #start()}; exposed so a test drives a poll without
     * waiting for the schedule. Completes empty while the worker is stopped.
     * </p>
     *
     * {@snippet :
     *
     * worker.poll().block();
     * }
     *
     * @return a {@link Mono} completing once the poll's bookkeeping is done.
     */
    public Mono<Void> poll() {

        return Mono.defer(() -> {

            final ReactiveJobResources running = resources.get();

            if (running == null) {

                return Mono.empty();
            }

            if (schemas == null) {

                return sweep(running);
            }
            return Flux.fromIterable(TenantQueues.of(schemas.tenants()))
                .concatMap(tenant -> TenantQueues.inQueueOf(tenant.orElse(null), sweep(running)))
                .then();
        });
    }

    private Mono<Void> sweep(final ReactiveJobResources running) {

        return Mono.defer(() -> {

            final Instant now = clock.instant();
            return ReactorFlow.toMono(store.purgeFinished(now.minus(settings.retention())))
                .then(ReactorFlow.toMono(store.supersedeWaiting(now)))
                .thenMany(Flux.fromIterable(kinds).concatMap(kind -> pollKind(running, kind, now)))
                .then();
        });
    }

    private Flux<JobClaim> pollKind(final ReactiveJobResources running, final ReactiveJobKind kind, final Instant now) {

        final JobDefinition definition = kind.definition();
        return ReactorFlow.toFlux(store.recoverExpired(definition.kind(), definition.retryPolicy().maxAttempts(), now))
            .filter(job -> job.state() == JobState.FAILED)
            .concatMap(job -> runner.abandoned(kind, job))
            .thenMany(Flux.defer(() -> claimUpTo(kind, now)))
            .doOnNext(claim -> launch(running, kind, claim));
    }

    private Flux<JobClaim> claimUpTo(final ReactiveJobKind kind, final Instant now) {

        final JobDefinition definition = kind.definition();
        final int free = kind.freeCapacity();

        if (free <= 0) {

            return Flux.empty();
        }
        return ReactorFlow.toFlux(store.claim(definition.kind(), free, now, settings.leaseUntil(definition, now)));
    }

    private void launch(final ReactiveJobResources running, final ReactiveJobKind kind, final JobClaim claim) {

        kind.started();
        running.track(claim);
        TenantQueues.inQueueOf(claim.job().tenant(), runner.execute(running, kind, claim))
            .takeUntilOther(running.stopped())
            .doFinally(signal -> {

                kind.finished();
                running.untrack(claim);
            })
            .subscribe();
    }

    private static Mono<Void> reportPollFailure(final Throwable failure) {

        if (LOGGER.isErrorEnabled()) {

            LOGGER.error("Could not poll the background-job queue; the next poll runs on schedule.", failure);
        }
        return Mono.empty();
    }

    private static Mono<Void> reportHandBackFailure(final Throwable failure) {

        if (LOGGER.isWarnEnabled()) {

            LOGGER.warn("Could not hand back the running background jobs; their leases hand them back.", failure);
        }
        return Mono.empty();
    }
}
