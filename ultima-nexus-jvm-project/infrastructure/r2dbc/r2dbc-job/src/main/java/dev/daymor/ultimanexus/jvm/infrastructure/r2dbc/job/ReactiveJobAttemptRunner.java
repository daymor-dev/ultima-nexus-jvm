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
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDeadlineExceededException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobAttempts;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobObservations;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;

/**
 * Runs one claimed attempt on the reactive stack and records how it ended.
 *
 * <p>
 * The attempt is subscribed on the worker's bounded scheduler — so a handler
 * that blocks never occupies an event loop — and cancelled at the kind's
 * deadline, which is recorded as a failed attempt. Every outcome is recorded
 * through the claim's token, so a result arriving after another worker took
 * the job over is discarded.
 * </p>
 *
 * <p>
 * The handler and its retry and give-up callbacks run under the tenant the
 * job was enqueued under, carried in their context and bound while they
 * assemble.
 * </p>
 *
 * {@snippet :
 *
 * runner.execute(resources, kind, claim).subscribe();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobWorker
 * @since  0.9.0
 */
final class ReactiveJobAttemptRunner {

    /** Reports outcomes that could not be recorded. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ReactiveJobAttemptRunner.class);

    /** Records the attempt's outcome. */
    private final ReactiveJobStorePort store;

    /** Stamps every transition. */
    private final Clock clock;

    /** Receives one observation per attempt. */
    private final ObservationRegistry observationRegistry;

    /** Runs each job's work under its tenant. */
    private final ReactiveJobTenants tenants;

    ReactiveJobAttemptRunner(
        final ReactiveJobStorePort store, final Clock clock, final ObservationRegistry observationRegistry,
        final ReactiveJobTenants tenants) {

        this.store = store;
        this.clock = clock;
        this.observationRegistry = observationRegistry;
        this.tenants = tenants;
    }

    Mono<Void> execute(final ReactiveJobResources resources, final ReactiveJobKind kind, final JobClaim claim) {

        final Observation observation = JobObservations.start(observationRegistry, claim);
        final Duration deadline = kind.definition().deadline();
        final Job job = claim.job();

        return tenants.run(job.tenant(), () -> ReactorFlow.toMono(kind.handler().handle(job)))
            .subscribeOn(resources.scheduler())
            .timeout(deadline, Mono.error(() -> new JobDeadlineExceededException(deadline)))
            .contextWrite(context -> context.put(ObservationThreadLocalAccessor.KEY, observation))
            .materialize()
            .flatMap(signal -> settle(resources, kind, claim, signal, observation))
            .onErrorResume(failure -> unrecorded(claim, failure, observation))
            .doOnCancel(() -> JobObservations.stop(observation, JobOutcome.HANDED_BACK, null));
    }

    Mono<Boolean> handBack(final JobClaim claim) {

        final Instant now = clock.instant();
        return ReactorFlow.toMono(store.retryLater(claim, now, JobReason.STOPPED.text(), now));
    }

    // An attempt ending while the worker stops — a blocking handler returns as soon as it is interrupted — says
    // nothing about the job: the worker hands it back, so it is never recorded as done or as a failed attempt.
    private Mono<Void> settle(
        final ReactiveJobResources resources, final ReactiveJobKind kind, final JobClaim claim,
        final Signal<Void> signal, final Observation observation) {

        if (resources.isStopping()) {

            JobObservations.stop(observation, JobOutcome.HANDED_BACK, null);
            return Mono.empty();
        }
        return recordOutcome(kind, claim, signal, observation);
    }

    private Mono<Void> recordOutcome(
        final ReactiveJobKind kind, final JobClaim claim, final Signal<Void> signal, final Observation observation) {

        final Throwable failure = signal.getThrowable();

        if (failure == null) {

            return ReactorFlow.toMono(store.complete(claim, clock.instant()))
                .filter(Boolean::booleanValue)
                .map(recorded -> JobOutcome.SUCCEEDED)
                .switchIfEmpty(Mono.fromSupplier(() -> JobAttempts.lost(claim)))
                .doOnNext(outcome -> JobObservations.stop(observation, outcome, null))
                .then();
        }
        final Instant now = clock.instant();
        final JobAttempts.FailurePlan plan = JobAttempts.plan(kind.definition(), claim, failure, now);
        final Instant retryAt = plan.retryAt();
        final Mono<Boolean> recorded;

        if (retryAt == null) {

            recorded = ReactorFlow.toMono(store.giveUp(claim, plan.reason(), now));
        } else {

            recorded = ReactorFlow.toMono(store.retryLater(claim, retryAt, plan.reason(), now));
        }
        return recorded.filter(Boolean::booleanValue)
            .flatMap(won -> announced(kind, claim, plan, retryAt))
            .map(won -> JobAttempts.recorded(claim, plan.outcome(), failure))
            .switchIfEmpty(Mono.fromSupplier(() -> JobAttempts.lost(claim)))
            .doOnNext(outcome -> JobObservations.stop(observation, outcome, failure))
            .then();
    }

    // The recorded transition is announced to the handler: a retry when another attempt follows, a give-up when none
    // does. A failing callback is logged and never undoes the recorded transition.
    private Mono<Boolean> announced(
        final ReactiveJobKind kind, final JobClaim claim, final JobAttempts.FailurePlan plan, final Instant retryAt) {

        if (retryAt == null) {

            return abandoned(kind, claim.job(), plan.reason()).thenReturn(Boolean.TRUE);
        }
        final Job job = claim.job();

        return tenants.run(job.tenant(), () -> ReactorFlow.toMono(kind.handler().onRetry(job, plan.reason(), retryAt)))
            .onErrorResume(failure -> {

                if (LOGGER.isErrorEnabled()) {

                    LOGGER.error("The retry callback of job {} failed; the job stays scheduled.", claim.job().id(),
                        failure);
                }
                return Mono.empty();
            })
            .thenReturn(Boolean.TRUE);
    }

    /**
     * Tells the kind's handler a job was given up, and swallows a failure of the
     * callback so the recorded outcome stands.
     *
     * @param  kind the job's kind.
     * @param  job  the job, recorded failed.
     * @return      a publisher completing once the callback is done.
     */
    Mono<Void> abandoned(final ReactiveJobKind kind, final Job job) {

        return abandoned(kind, job, Objects.requireNonNullElse(job.lastError(), JobReason.ABANDONED.text()));
    }

    private Mono<Void> abandoned(final ReactiveJobKind kind, final Job job, final String reason) {

        return tenants.run(job.tenant(), () -> ReactorFlow.toMono(kind.handler().onGiveUp(job, reason)))
            .onErrorResume(failure -> {

                if (LOGGER.isErrorEnabled()) {

                    LOGGER.error("The give-up callback of job {} failed; the job stays failed.", job.id(), failure);
                }
                return Mono.empty();
            });
    }

    private static Mono<Void> unrecorded(final JobClaim claim, final Throwable failure, final Observation observation) {

        if (LOGGER.isErrorEnabled()) {

            final String id = claim.job().id();
            LOGGER.error("Job {} ended without its outcome being recorded; its lease hands it back.", id, failure);
        }
        JobObservations.stop(observation, JobOutcome.UNRECORDED, failure);
        return Mono.empty();
    }
}
