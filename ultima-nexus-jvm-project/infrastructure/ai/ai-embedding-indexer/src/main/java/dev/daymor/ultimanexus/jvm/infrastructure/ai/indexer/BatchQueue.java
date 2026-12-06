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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BiFunction;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Cuts pending rows into batches and offers each to the job queue under its dedupe key.
 */
final class BatchQueue {

    /** The job queue the batches go to. */
    private final ReactiveJobQueuePort queue;

    /**
     * Creates the offer.
     *
     * @param jobQueue the job queue.
     */
    BatchQueue(final ReactiveJobQueuePort jobQueue) {

        this.queue = jobQueue;
    }

    /**
     * Offers rows an application asked for, once each, refusing an identifier outside its pattern or more rows than one
     * run of the collection may queue.
     *
     * @param  definition the collection.
     * @param  ids        the requested rows.
     * @return            the result; an error of {@code TenantRequiredException} for a tenant-scoped collection with no
     *                    tenant, before anything is read.
     */
    Mono<IndexSweep> offerRequested(final EmbeddingDefinition definition, final List<String> ids) {

        return IndexTenant.of(definition).then(Mono.defer(() -> offerChecked(definition, ids)));
    }

    private Mono<IndexSweep> offerChecked(final EmbeddingDefinition definition, final List<String> ids) {

        final List<String> unique = List.copyOf(new LinkedHashSet<>(ids));
        final int most = definition.batchSize() * definition.maxBatchesPerRun();

        if (unique.size() > most) {

            return Mono.error(new IllegalArgumentException("At most " + most + " rows are queued at once."));
        }
        unique.forEach(RowVersion::requireId);
        return offer(definition, unique, 0);
    }

    /**
     * Offers the rows in batches of the collection's batch size.
     *
     * @param  definition the collection.
     * @param  ids        the pending rows.
     * @param  removed    the vectors the sweep removed, reported in the result.
     * @return            the result of the sweep.
     */
    Mono<IndexSweep> offer(final EmbeddingDefinition definition, final List<String> ids, final int removed) {

        if (ids.isEmpty()) {

            return Mono.just(new IndexSweep(definition.name(), IndexSweep.Reason.NOTHING_PENDING, 0, 0, removed, null));
        }
        return enqueueBatches(definition, ids, IndexBatch::new).map(
            batches -> new IndexSweep(definition.name(), IndexSweep.Reason.QUEUED, batches, ids.size(), removed, null));
    }

    /**
     * Offers rows to be embedded whatever their stored vector says, in batches of the collection's batch size.
     *
     * @param  definition the collection.
     * @param  ids        the rows.
     * @return            the number of batches offered.
     */
    Mono<Integer> offerForced(final EmbeddingDefinition definition, final List<String> ids) {

        return enqueueBatches(definition, ids, IndexBatch::forcedOf);
    }

    private Mono<Integer> enqueueBatches(
        final EmbeddingDefinition definition, final List<String> ids,
        final BiFunction<Integer, List<String>, IndexBatch> maker) {

        final List<IndexBatch> batches = new ArrayList<>();

        for (int from = 0; from < ids.size(); from += definition.batchSize()) {

            batches.add(maker.apply(definition.textVersion(),
                ids.subList(from, Math.min(ids.size(), from + definition.batchSize()))));
        }
        return Flux.fromIterable(batches)
            .concatMap(batch -> ReactorFlow
                .toMono(queue.enqueue(JobRequest.of(EmbeddingIndexer.JOB_KIND, definition.name(), batch.encode())
                    .withDedupeKey(batch.dedupeKey(definition.name())))))
            .then(Mono.fromSupplier(batches::size));
    }
}
