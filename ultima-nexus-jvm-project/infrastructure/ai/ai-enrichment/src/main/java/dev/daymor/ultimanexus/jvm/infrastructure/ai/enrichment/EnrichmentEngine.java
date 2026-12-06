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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Sweeps rows that lack a value into batches on the job queue, enqueues given rows now, and runs a batch through the
 * governed AI port.
 *
 * <p>
 * A sweep reads the pending rows within the quota allowance and offers each batch to the job queue under a dedupe key,
 * so it never calls the model. An enqueue does the same for rows the application names, skipping those that already
 * have a value. A batch run asks the model only for the rows that still lack a value, keeps the valid answers, reports
 * the rest to the source and turns a quota refusal into a retry at the instant the quota opens. Values, prompts and
 * answers are never logged.
 * </p>
 *
 * <p>
 * A batch is the job of the tenant its pipeline carried when it was queued, and runs under it. A tenant-scoped source
 * is swept and enqueued only under a tenant, so each batch holds one tenant's rows; batches of one source run one at a
 * time per tenant.
 * </p>
 *
 * {@snippet :
 *
 * EnrichmentEngine engine = new EnrichmentEngine(List.of(source), structuredPort, jobQueue, budget, clock);
 *
 * SweepResult result = engine.sweep("track-tags").block();
 *
 * EnqueueResult now = engine.enqueue("track-tags", List.of("42")).block();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The facade over the sweeper, enqueuer, reprocessor and runner: it is coupled to each of them by design.
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class EnrichmentEngine {

    /** The kind of every batch job; the source name is the job key. */
    public static final String JOB_KIND = "ai.enrichment";

    /** The name reported for a missing recorder. */
    private static final String RECORDER = "recorder";

    /** The sources by name. */
    private final SourceRegistry sources;

    /** Sweeps a source. */
    private final Sweeper sweeper;

    /** Enqueues given rows. */
    private final RowEnqueuer enqueuer;

    /** Queues rows to be redone whatever their value. */
    private final RowReprocessor reprocessor;

    /** The recorder of counts. */
    private final EnrichmentObserver observer;

    /** Runs the batches. */
    private final BatchRunner runner;

    /** The job queue the batches are queued on and the progress of a run is read from. */
    private final ReactiveJobQueuePort queue;

    /**
     * Creates the engine with no metrics.
     *
     * @param enrichmentSources the declared sources, names unique.
     * @param structured        the structured AI port; inject the one the application already uses, so the quota
     *                          governor stays in the path.
     * @param jobQueue          the job queue.
     * @param batchBudget       what the quota leaves a sweep.
     * @param timeSource        the time source.
     */
    public EnrichmentEngine(
        final Collection<? extends EnrichmentSource<?, ?, ?, ?>> enrichmentSources,
        final ReactiveAiStructuredPort structured, final ReactiveJobQueuePort jobQueue, final BatchBudget batchBudget,
        final Clock timeSource) {

        this(enrichmentSources, structured, jobQueue, batchBudget, timeSource, EnrichmentObserver.NONE);
    }

    /**
     * Creates the engine.
     *
     * @param enrichmentSources the declared sources, names unique.
     * @param structured        the structured AI port.
     * @param jobQueue          the job queue.
     * @param batchBudget       what the quota leaves a sweep.
     * @param timeSource        the time source.
     * @param recorder          the recorder of counts.
     */
    public EnrichmentEngine(
        final Collection<? extends EnrichmentSource<?, ?, ?, ?>> enrichmentSources,
        final ReactiveAiStructuredPort structured, final ReactiveJobQueuePort jobQueue, final BatchBudget batchBudget,
        final Clock timeSource, final EnrichmentObserver recorder) {

        final BatchBudget budget = Objects.requireNonNull(batchBudget, "batchBudget");

        this.queue = Objects.requireNonNull(jobQueue, "jobQueue");

        this.sources = new SourceRegistry(enrichmentSources);
        this.runner = new BatchRunner(Objects.requireNonNull(structured, "structured"), budget,
            Objects.requireNonNull(timeSource, "timeSource"), Objects.requireNonNull(recorder, RECORDER));
        this.sweeper = new Sweeper(budget, jobQueue);
        this.enqueuer = new RowEnqueuer(budget, jobQueue);
        this.reprocessor = new RowReprocessor(budget, new BatchOffer(jobQueue));
        this.observer = Objects.requireNonNull(recorder, RECORDER);
    }

    /**
     * Returns the names of the declared sources.
     *
     * {@snippet :
     *
     * List<String> names = engine.names();
     * }
     *
     * @return the names, in declaration order.
     */
    public List<String> names() {

        return sources.names();
    }

    /**
     * Returns the definition of a source.
     *
     * {@snippet :
     *
     * Optional<EnrichmentDefinition> definition = engine.definition("track-tags");
     * }
     *
     * @param  name the source name.
     * @return      the definition, empty for a name no source has.
     */
    public Optional<EnrichmentDefinition> definition(final String name) {

        return sources.find(name).map(EnrichmentSource::definition);
    }

    /**
     * Sweeps every source, one after the other.
     *
     * {@snippet :
     *
     * List<SweepResult> results = engine.sweepAll().collectList().block();
     * }
     *
     * @return one result per source.
     */
    public Flux<SweepResult> sweepAll() {

        return Flux.fromIterable(sources.names()).concatMap(this::sweep);
    }

    /**
     * Sweeps one source: reads the rows that lack a value within the quota allowance and offers them to the job queue
     * in batches. Offering the same rows again while their batch waits queues nothing new.
     *
     * {@snippet :
     *
     * SweepResult result = engine.sweep("track-tags").block();
     * }
     *
     * @param  name the source name.
     * @return      the result; an error signal of {@link EnrichmentRequestException} (an
     *              {@link IllegalArgumentException}) for an unknown name, of {@code TenantRequiredException} for a
     *              tenant-scoped source with no tenant.
     */
    public Mono<SweepResult> sweep(final String name) {

        return sources.find(name)
            .map(source -> sweeper.sweep(source).doOnNext(result -> observer.sweep(name, result.reason().name())))
            .orElseGet(
                () -> Mono.error(EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_SOURCE)));
    }

    /**
     * Enqueues given rows of a source now: the rows that still lack a value go to the job queue in batches within the
     * quota allowance, exactly as a sweep would queue them.
     *
     * <p>
     * A row that already has a value is skipped. A row already in a waiting or running batch is never asked for twice
     * at once: batches of one source run one at a time for a tenant and a batch asks the model only for the rows still
     * pending when it runs. A tenant-scoped source is enqueued only under a tenant. Repeating the same enqueue while
     * its batch waits queues nothing new. Rows the quota has no room for are
     * deferred to the sweep. Nothing is read when the request is refused.
     * </p>
     *
     * {@snippet :
     *
     * EnqueueResult result = engine.enqueue("track-tags", List.of("42", "43")).block();
     * }
     *
     * @param  name the source name.
     * @param  ids  the row identifiers; repeated ones count once.
     * @return      the result; an error signal of {@link EnrichmentRequestException} for an unknown source, an invalid
     *              identifier, more identifiers than {@code batchSize * maxBatchesPerRun}, or identifiers the source
     *              has no row for; of {@code TenantRequiredException}
     *              for a tenant-scoped source with no tenant.
     */
    public Mono<EnqueueResult> enqueue(final String name, final Collection<String> ids) {

        return Mono.defer(() -> sources.find(name)
            .map(source -> enqueuer.enqueue(source, ids)
                .doOnNext(result -> observer.enqueue(name, result.reason().name())))
            .orElseGet(
                () -> Mono.error(EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_SOURCE))));
    }

    /**
     * Queues rows to be redone whatever their value: named rows, or one bounded page of all rows of the source.
     *
     * <p>
     * It is the explicit counterpart of {@link #enqueue}: the 'current' mark is ignored, so the model is asked again
     * and the new value replaces the old one. A row whose value an owner removed by hand is redone only when the
     * request says {@link ReprocessRequest#includingReverted()}. The source must offer
     * {@link EnrichmentSource#reprocessing()}. Cost is bounded and visible: at most {@code batchSize *
     * maxBatchesPerRun} rows per request, within the quota allowance (rows beyond it are reported as deferred, never
     * queued), one model call per batch, which the result counts. The request is the same under a repeat while its
     * batches wait. A tenant-scoped source is reprocessed only under a tenant. Nothing is read when the request is
     * refused.
     * </p>
     *
     * {@snippet :
     *
     * ReprocessResult result = engine.reprocess("track-tags", ReprocessRequest.ofIds(List.of("42"))).block();
     * }
     *
     * @param  name    the source name.
     * @param  request the rows to redo.
     * @return         the result; an error signal of {@link EnrichmentRequestException} for an unknown source, a
     *                 source that does not offer reprocessing, an invalid identifier, more identifiers than one run
     *                 queues, or identifiers the source has no row for; of {@code TenantRequiredException} for a
     *                 tenant-scoped source with no tenant.
     */
    public Mono<ReprocessResult> reprocess(final String name, final ReprocessRequest request) {

        return Mono.defer(() -> sources.find(name)
            .map(source -> reprocessor.reprocess(source, Objects.requireNonNull(request, "request"))
                .doOnNext(result -> observer.reprocess(name, result.reason().name())))
            .orElseGet(
                () -> Mono.error(EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_SOURCE))));
    }

    /**
     * Reads how far the batches of a run have come, from the job queue.
     *
     * <p>
     * The batches of a run are the jobs of the source enqueued since the run started (see {@link JobRunProgress}); the
     * queue answers for the tenant the pipeline carries, so a tenant-scoped source needs one and never shows another
     * tenant's batches. A run that queued nothing reads {@code NOT_NEEDED} without touching the queue.
     * </p>
     *
     * {@snippet :
     *
     * Mono<RunProgress> progress = engine.progress(new RunHandle(RunHandle.ENRICHMENT, "track-tags", started, 3));
     * }
     *
     * @param  handle the run, whose name is the source.
     * @return        the progress, or an {@link EnrichmentRequestException} for a source that is not declared.
     */
    public Mono<RunProgress> progress(final RunHandle handle) {

        return Mono.defer(() -> sources.find(handle.name())
            .map(source -> SourceTenancy.confined(source.definition(), () -> progressOf(handle)))
            .orElseGet(
                () -> Mono.error(EnrichmentRequestException.of(EnrichmentRequestException.Reason.UNKNOWN_SOURCE))));
    }

    private Mono<RunProgress> progressOf(final RunHandle handle) {

        if (handle.batches() == 0) {

            return Mono.just(RunProgress.notNeeded(handle.startedAt()));
        }
        return ReactorFlow.toFlux(queue.jobs(JOB_KIND, handle.name()))
            .collectList()
            .map(jobs -> JobRunProgress.of(handle, jobs, EnrichmentEngine::rowsOf));
    }

    private static int rowsOf(final Job job) {

        try {

            return BatchPayload.decode(job.payload(), Integer.MAX_VALUE).ids().size();
        } catch (final NonRetryableJobException malformed) {

            return 0;
        }
    }

    /**
     * Runs one batch job.
     *
     * {@snippet :
     *
     * Mono<Void> done = engine.run(job);
     * }
     *
     * @param  job the job of kind {@link #JOB_KIND}.
     * @return     a publisher completing when the batch is handled, or failing so the job is retried.
     */
    public Mono<Void> run(final Job job) {

        return Mono.defer(() -> runner.runPayload(sources.ofJob(job), job.payload()));
    }

    /**
     * Reports the rows of a batch that was given up, so the source stops offering them for a while.
     *
     * {@snippet :
     *
     * Mono<Void> done = engine.giveUp(job);
     * }
     *
     * @param  job the job that was given up.
     * @return     a publisher completing when the rows are reported.
     */
    public Mono<Void> giveUp(final Job job) {

        return Mono.defer(() -> runner.giveUpPayload(sources.ofJob(job), job.payload()));
    }
}
