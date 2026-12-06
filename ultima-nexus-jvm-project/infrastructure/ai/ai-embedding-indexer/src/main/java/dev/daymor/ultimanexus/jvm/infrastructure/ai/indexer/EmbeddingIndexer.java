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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Clock;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Keeps the vectors of each declared collection in step with its rows.
 *
 * <p>
 * A sweep removes the vectors whose row is gone, then, within the embedding quota, scans the live rows and offers the
 * new, changed and missing ones to the job queue in batches under a dedupe key: it never calls the model. A batch run
 * re-reads its rows, embeds only those whose vector is still not current through the vector store (one embedding
 * request per batch, governed like every other), and turns a quota refusal into a retry at the instant the quota opens.
 * Progress is the vector store itself: a vector carries the collection and the versions it was made from, so a restart,
 * a lost job or a new day resumes where the store says, and a text or model change shows every row as pending.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingIndexer indexer
 *     = new EmbeddingIndexer(List.of(source), store, catalog, jobQueue, budget, clock, EmbeddingIndexObserver.NONE);
 *
 * IndexSweep sweep = indexer.sweep("tracks").block();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The facade over the sweeper, status scan, embedder and reprocessor: it is coupled to each of them by design.
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class EmbeddingIndexer {

    /** The kind of every batch job; the collection name is the job key. */
    public static final String JOB_KIND = "ai.embedding";

    /** The reason of an unknown collection. */
    private static final String UNKNOWN = "No embedding source is named that.";

    /** The sources by name. */
    private final Map<String, EmbeddingSource<?>> sources;

    /** Offers the batches to the job queue. */
    private final BatchQueue batches;

    /** The recorder of counts. */
    private final EmbeddingIndexObserver observer;

    /** Classifies the live rows. */
    private final RowScan scan;

    /** Removes the vectors of rows that are gone and queues the pending ones. */
    private final Sweeper sweeper;

    /** Runs the batches. */
    private final BatchEmbedder embedder;

    /** Queues rows to be embedded again. */
    private final Reprocessor reprocessor;

    /** The queue the batches wait in. */
    private final ReactiveJobQueuePort queue;

    /**
     * Creates the indexer.
     *
     * @param embeddingSources the declared sources, names unique.
     * @param vectorStore      the vector store; it embeds through the application's governed embedding port.
     * @param vectorCatalog    the catalog of the same store.
     * @param jobQueue         the job queue.
     * @param embeddingBudget  what the quota leaves a sweep.
     * @param timeSource       the time source.
     * @param recorder         the recorder of counts.
     */
    public EmbeddingIndexer(
        final Collection<? extends EmbeddingSource<?>> embeddingSources, final ReactiveVectorStorePort vectorStore,
        final ReactiveVectorCatalogPort vectorCatalog, final ReactiveJobQueuePort jobQueue,
        final EmbeddingBudget embeddingBudget, final Clock timeSource, final EmbeddingIndexObserver recorder) {

        final Map<String, EmbeddingSource<?>> byName = new LinkedHashMap<>();

        for (final EmbeddingSource<?> source: embeddingSources) {

            if (byName.putIfAbsent(source.definition().name(), source) != null) {

                throw new IllegalStateException("Two embedding sources are named " + source.definition().name());
            }
        }
        this.sources = Collections.unmodifiableMap(byName);
        this.queue = Objects.requireNonNull(jobQueue, "jobQueue");
        this.batches = new BatchQueue(queue);
        this.observer = Objects.requireNonNull(recorder, "recorder");
        this.scan = new RowScan(Objects.requireNonNull(vectorCatalog, "vectorCatalog"));
        this.sweeper = new Sweeper(new OrphanPurge(vectorCatalog, Objects.requireNonNull(vectorStore, "vectorStore")),
            scan, batches, Objects.requireNonNull(embeddingBudget, "embeddingBudget"), recorder);
        this.embedder
            = new BatchEmbedder(vectorStore, vectorCatalog, Objects.requireNonNull(timeSource, "timeSource"), recorder);
        this.reprocessor = new Reprocessor(batches, embeddingBudget);
    }

    /**
     * Returns the names of the declared collections.
     *
     * {@snippet :
     *
     * List<String> names = indexer.names();
     * }
     *
     * @return the names, in declaration order.
     */
    public List<String> names() {

        return List.copyOf(sources.keySet());
    }

    /**
     * Tells whether a collection is indexed now, as its source says.
     *
     * {@snippet :
     *
     * boolean on = indexer.enabled("tracks");
     * }
     *
     * @param  name the collection name.
     * @return      {@code false} when the source is switched off or no source has that name.
     */
    public boolean enabled(final String name) {

        final EmbeddingSource<?> source = sources.get(name);

        return source != null && source.enabled();
    }

    /**
     * Returns the definition of a collection.
     *
     * {@snippet :
     *
     * Optional<EmbeddingDefinition> definition = indexer.definition("tracks");
     * }
     *
     * @param  name the collection name.
     * @return      the definition, empty for a name no source has.
     */
    public Optional<EmbeddingDefinition> definition(final String name) {

        return Optional.ofNullable(sources.get(name)).map(EmbeddingSource::definition);
    }

    /**
     * Sweeps every collection, one after the other.
     *
     * {@snippet :
     *
     * List<IndexSweep> sweeps = indexer.sweepAll().collectList().block();
     * }
     *
     * @return one result per collection.
     */
    public Flux<IndexSweep> sweepAll() {

        return Flux.fromIterable(sources.keySet()).concatMap(this::sweep);
    }

    /**
     * Sweeps one collection: removes the vectors of rows that are gone, then offers the pending rows to the job queue
     * within the quota allowance. Sweeping again before the batches ran queues nothing new.
     *
     * {@snippet :
     *
     * IndexSweep sweep = indexer.sweep("tracks").block();
     * }
     *
     * @param  name the collection name.
     * @return      the result; an error signal of {@link IllegalArgumentException} for an unknown name.
     */
    public Mono<IndexSweep> sweep(final String name) {

        return Mono.defer(() -> sweeper.sweep(sourceNamed(name)))
            .doOnNext(result -> observer.sweep(name, result.reason().name()));
    }

    /**
     * Queues the given rows of a collection now, for example right after they were written, instead of waiting for
     * the next sweep. A row whose vector is already current when the batch runs is skipped.
     *
     * {@snippet :
     *
     * IndexSweep queued = indexer.index("tracks", List.of(trackId.toString())).block();
     * }
     *
     * @param  name the collection name.
     * @param  ids  the row identifiers, at most the collection's batch size times its batches per run.
     * @return      the result, with reason {@code PAUSED} and nothing queued while the source is switched off; an error
     *              signal of {@link IllegalArgumentException} for an unknown name, an identifier outside its pattern or
     *              too many identifiers.
     */
    public Mono<IndexSweep> index(final String name, final List<String> ids) {

        return Mono.defer(() -> {

            final EmbeddingSource<?> source = sourceNamed(name);

            if (!source.enabled()) {

                return Mono.just(IndexSweep.paused(name));
            }
            return batches.offerRequested(source.definition(), ids);
        });
    }

    /**
     * Queues rows to be embedded again whatever their vector says: named rows, or one bounded page of all rows of the
     * collection.
     *
     * <p>
     * It is the explicit counterpart of {@link #sweep}: a row whose vector is current is embedded again and the new
     * vector replaces the old one. The cost is bounded and visible: at most {@code batchSize * maxBatchesPerRun} rows
     * per request, within the embedding quota allowance (rows beyond it are reported as deferred, never queued), one
     * embedding request per batch, which the result counts. A collection that is switched off answers {@code PAUSED}
     * and queues nothing. A tenant-scoped collection is handled only under a tenant. Nothing is read when the request
     * is refused.
     * </p>
     *
     * {@snippet :
     *
     * EmbeddingReprocessResult result
     *     = indexer.reprocess("tracks", EmbeddingReprocessRequest.ofIds(List.of(trackId.toString()))).block();
     * }
     *
     * @param  name    the collection name.
     * @param  request the rows to embed again.
     * @return         the result; an error signal of {@link IllegalArgumentException} for an unknown name, an
     *                 identifier outside its pattern or too many identifiers, of {@code TenantRequiredException} for a
     *                 tenant-scoped collection with no tenant.
     */
    public Mono<EmbeddingReprocessResult> reprocess(final String name, final EmbeddingReprocessRequest request) {

        return Mono.defer(() -> reprocessor.reprocess(sourceNamed(name), Objects.requireNonNull(request, "request")))
            .doOnNext(result -> observer.reprocess(name, result.reason().name()));
    }

    /**
     * Counts the live rows of a collection by the state of their vector.
     *
     * <p>
     * It scans the whole collection, page by page, so it costs one read of the rows and one read of the stored versions
     * per page; it calls no model.
     * </p>
     *
     * {@snippet :
     *
     * IndexStatus status = indexer.status("tracks").block();
     * }
     *
     * @param  name the collection name.
     * @return      the counts; an error signal of {@link IllegalArgumentException} for an unknown name.
     */
    public Mono<IndexStatus> status(final String name) {

        return Mono.defer(() -> scan.rows(sourceNamed(name)).reduce(new IndexStatus(name, 0, 0, 0, 0), RowScan::tally));
    }

    /**
     * Reads how far the batches of a run are: queued, running, done or given up.
     *
     * <p>
     * The batches of the run are the collection's jobs enqueued since the run started, read from the queue for the
     * tenant the call carries, so a tenant-scoped collection needs a tenant as every other operation does. A run that
     * queued no batch is answered without reading the queue. The rows of a batch are the identifiers its payload
     * lists, none for a payload that cannot be read.
     * </p>
     *
     * {@snippet :
     *
     * Mono<RunProgress> progress = indexer.progress(new RunHandle(RunHandle.EMBEDDING, "notes", startedAt, 2));
     * }
     *
     * @param  handle the run, named by the collection and the start of the run.
     * @return        the progress, an error for a collection that is not registered.
     */
    public Mono<RunProgress> progress(final RunHandle handle) {

        return Mono.defer(() -> {

            final EmbeddingSource<?> source = sourceNamed(handle.name());

            if (handle.batches() == 0) {

                return Mono.just(RunProgress.notNeeded(handle.startedAt()));
            }
            return IndexTenant.of(source.definition())
                .then(Mono.defer(() -> ReactorFlow.toFlux(queue.jobs(JOB_KIND, handle.name())).collectList()))
                .map(jobs -> JobRunProgress.of(handle, jobs, job -> rowsOf(source.definition(), job)));
        });
    }

    private static int rowsOf(final EmbeddingDefinition definition, final Job job) {

        try {

            return IndexBatch.decode(job.payload(), definition.batchSize()).ids().size();
        } catch (final NonRetryableJobException malformed) {

            return 0;
        }
    }

    /**
     * Runs one batch job.
     *
     * {@snippet :
     *
     * Mono<Void> done = indexer.run(job);
     * }
     *
     * @param  job the job of kind {@link #JOB_KIND}.
     * @return     a publisher completing when the batch is handled, or failing so the job is retried.
     */
    public Mono<Void> run(final Job job) {

        return Mono.defer(() -> embedder.run(sources.get(job.key()), job));
    }

    private EmbeddingSource<?> sourceNamed(final String name) {

        final EmbeddingSource<?> source = sources.get(name);

        if (source == null) {

            throw new IllegalArgumentException(UNKNOWN);
        }
        return source;
    }
}
