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
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDeadlineExceededException;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;

/**
 * Runs one claimed attempt on the blocking stack and records how it ended.
 *
 * <p>
 * The attempt runs on its own virtual thread while the calling supervisor
 * waits for it under the kind's deadline: past it, the attempt is recorded as
 * failed and interrupted. Every outcome is recorded through the claim's token,
 * so a result arriving after the job was handed to another worker is
 * discarded. A supervisor interrupted by a stopping worker interrupts its
 * attempt and hands the job back, due at once.
 * </p>
 *
 * <p>
 * The handler and its retry and give-up callbacks run under the tenant the
 * job was enqueued under, and the thread gets back what it held before.
 * </p>
 *
 * {@snippet :
 *
 * runner.supervise(threads, kind, claim);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
final class JobAttemptRunner {

    /** Reports give-up callbacks that failed. */
    private static final Logger LOGGER = LoggerFactory.getLogger(JobAttemptRunner.class);

    /** Records the attempt's outcome. */
    private final JobStorePort store;

    /** Stamps every transition. */
    private final Clock clock;

    /** Receives one observation per attempt. */
    private final ObservationRegistry observationRegistry;

    /** Binds each job's tenant around its handler. */
    private final JobTenants tenants;

    JobAttemptRunner(
        final JobStorePort store, final Clock clock, final ObservationRegistry observationRegistry,
        final JobTenants tenants) {

        this.store = store;
        this.clock = clock;
        this.observationRegistry = observationRegistry;
        this.tenants = tenants;
    }

    private void handle(final JobKind kind, final Job job) {

        try (JobTenants.Scope _ = tenants.bind(job.tenant())) {

            kind.handler().handle(job);
        }
    }

    void supervise(final JobWorkerThreads threads, final JobKind kind, final JobClaim claim) {

        final Observation observation = JobObservations.start(observationRegistry, claim);
        final Duration deadline = kind.definition().deadline();
        final Future<?> attempt;

        try {

            attempt = threads.submit(() -> observation.scoped(() -> handle(kind, claim.job())));
        } catch (final RejectedExecutionException stopping) {

            JobObservations.stop(observation, handBack(claim), null);
            return;
        }
        JobOutcome outcome = JobOutcome.UNRECORDED;
        @Nullable
        Throwable failure = null;

        try {

            attempt.get(deadline.toMillis(), TimeUnit.MILLISECONDS);
            outcome = finish(threads, kind, claim, null);
        } catch (final ExecutionException failed) {

            failure = Objects.requireNonNullElse(failed.getCause(), failed);
            outcome = finish(threads, kind, claim, failure);
        } catch (final TimeoutException timedOut) {

            failure = new JobDeadlineExceededException(deadline);
            outcome = recordFailure(kind, claim, failure);
            attempt.cancel(true);
        } catch (final InterruptedException interrupted) {

            attempt.cancel(true);
            outcome = handBack(claim);
            Thread.currentThread().interrupt();
        } finally {

            JobObservations.stop(observation, outcome, failure);
        }
    }

    /**
     * Tells the kind's handler a job was recovered after its worker crashed
     * and its attempts were spent.
     *
     * @param kind the job's kind.
     * @param job  the job, recorded failed.
     */
    void abandoned(final JobKind kind, final Job job) {

        abandoned(kind, job, Objects.requireNonNullElse(job.lastError(), JobReason.ABANDONED.text()));
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private void abandoned(final JobKind kind, final Job job, final String reason) {

        try (JobTenants.Scope _ = tenants.bind(job.tenant())) {

            kind.handler().onGiveUp(job, reason);
        } catch (final RuntimeException failure) {

            if (LOGGER.isErrorEnabled()) {

                LOGGER.error("The give-up callback of job {} failed; the job stays failed.", job.id(), failure);
            }
        }
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private void retrying(final JobKind kind, final Job job, final String reason, final Instant retryAt) {

        try (JobTenants.Scope _ = tenants.bind(job.tenant())) {

            kind.handler().onRetry(job, reason, retryAt);
        } catch (final RuntimeException failure) {

            if (LOGGER.isErrorEnabled()) {

                LOGGER.error("The retry callback of job {} failed; the job stays scheduled.", job.id(), failure);
            }
        }
    }

    JobOutcome handBack(final JobClaim claim) {

        final Instant now = clock.instant();
        store.retryLater(claim, now, JobReason.STOPPED.text(), now);
        return JobOutcome.HANDED_BACK;
    }

    // A handler interrupted by a stopping worker usually returns or throws at once, and its result says nothing
    // about the job: it is handed back to run again, never recorded as done or as a failed attempt.
    private JobOutcome finish(
        final JobWorkerThreads threads, final JobKind kind, final JobClaim claim, final @Nullable Throwable failure) {

        if (threads.isStopping()) {

            return handBack(claim);
        }

        if (failure == null) {

            return complete(claim);
        }
        return recordFailure(kind, claim, failure);
    }

    private JobOutcome complete(final JobClaim claim) {

        if (store.complete(claim, clock.instant())) {

            return JobOutcome.SUCCEEDED;
        }
        return JobAttempts.lost(claim);
    }

    private JobOutcome recordFailure(final JobKind kind, final JobClaim claim, final Throwable failure) {

        final Instant now = clock.instant();
        final JobAttempts.FailurePlan plan = JobAttempts.plan(kind.definition(), claim, failure, now);
        final Instant retryAt = plan.retryAt();
        final boolean recorded;

        if (retryAt == null) {

            recorded = store.giveUp(claim, plan.reason(), now);
        } else {

            recorded = store.retryLater(claim, retryAt, plan.reason(), now);
        }

        if (recorded) {

            if (retryAt == null) {

                abandoned(kind, claim.job(), plan.reason());
            } else {

                retrying(kind, claim.job(), plan.reason(), retryAt);
            }
            return JobAttempts.recorded(claim, plan.outcome(), failure);
        }
        return JobAttempts.lost(claim);
    }
}
