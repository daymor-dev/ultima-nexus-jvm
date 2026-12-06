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

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;

/**
 * One sweep of a collection, unless its source is switched off: remove the vectors of rows that are gone, then, within
 * the quota allowance, offer the
 * first pending rows to the job queue.
 */
final class Sweeper {

    /** The outcome counted for removed vectors. */
    static final String REMOVED = "removed";

    /** Removes the vectors of rows that are gone. */
    private final OrphanPurge purge;

    /** Classifies the live rows. */
    private final RowScan scan;

    /** Offers the batches to the job queue. */
    private final BatchQueue batches;

    /** What the quota leaves a sweep. */
    private final EmbeddingBudget budget;

    /** The recorder of counts. */
    private final EmbeddingIndexObserver observer;

    /**
     * Creates the sweeper.
     *
     * @param orphans  removes the vectors of rows that are gone.
     * @param rows     classifies the live rows.
     * @param queue    offers the batches.
     * @param quota    what the quota leaves a sweep.
     * @param recorder the recorder of counts.
     */
    Sweeper(
        final OrphanPurge orphans, final RowScan rows, final BatchQueue queue, final EmbeddingBudget quota,
        final EmbeddingIndexObserver recorder) {

        this.purge = orphans;
        this.scan = rows;
        this.batches = queue;
        this.budget = quota;
        this.observer = recorder;
    }

    /**
     * Sweeps a collection.
     *
     * @param  source the collection.
     * @return        the result.
     */
    Mono<IndexSweep> sweep(final EmbeddingSource<?> source) {

        if (!source.enabled()) {

            return Mono.just(IndexSweep.paused(source.definition().name()));
        }
        return IndexTenant.of(source.definition()).flatMap(tenant -> sweep(source, tenant.orElse(null)));
    }

    private Mono<IndexSweep> sweep(final EmbeddingSource<?> source, final @Nullable String tenant) {

        final EmbeddingDefinition definition = source.definition();

        return purge.purge(source, tenant).flatMap(removed -> {

            if (removed > 0) {

                observer.rows(definition.name(), REMOVED, removed);
            }
            return budget.allowance().flatMap(allowance -> queue(source, allowance, removed, tenant));
        });
    }

    private Mono<IndexSweep> queue(
        final EmbeddingSource<?> source, final IndexAllowance allowance, final int removed,
        final @Nullable String tenant) {

        final EmbeddingDefinition definition = source.definition();

        if (allowance.batches() == 0) {

            return Mono.just(new IndexSweep(definition.name(), IndexSweep.Reason.QUOTA_EXHAUSTED, 0, 0, removed,
                allowance.resumeAt()));
        }

        final int limit = Math.min(definition.maxBatchesPerRun(), allowance.batches()) * definition.batchSize();

        return scan.rows(source, tenant)
            .filter(row -> row.state().pending())
            .map(RowScan.Row::id)
            .take(limit)
            .collectList()
            .flatMap(ids -> batches.offer(definition, ids, removed));
    }
}
