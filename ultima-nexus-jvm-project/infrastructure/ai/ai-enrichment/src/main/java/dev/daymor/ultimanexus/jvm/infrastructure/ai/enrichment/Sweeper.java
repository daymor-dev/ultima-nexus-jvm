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

import java.util.List;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Sweeps one source: reads the rows that lack a value within the quota allowance and offers them in batches. A
 * tenant-scoped source is swept only under the tenant its pipeline carries, so each batch holds that tenant's rows.
 */
final class Sweeper {

    /** What the quota leaves background work. */
    private final BatchBudget budget;

    /** Offers the batches to the job queue. */
    private final BatchOffer offer;

    Sweeper(final BatchBudget batchBudget, final ReactiveJobQueuePort jobQueue) {

        this.budget = batchBudget;
        this.offer = new BatchOffer(jobQueue);
    }

    Mono<SweepResult> sweep(final EnrichmentSource<?, ?, ?, ?> source) {

        final EnrichmentDefinition definition = source.definition();

        return SourceTenancy.confined(definition, () -> budget.allowance().flatMap(allowance -> {

            if (allowance.batches() == 0) {

                return Mono.just(
                    new SweepResult(definition.name(), SweepResult.Reason.QUOTA_EXHAUSTED, 0, 0, allowance.resumeAt()));
            }

            final int batches = Math.min(definition.maxBatchesPerRun(), allowance.batches());
            final int limit = batches * definition.batchSize();

            return ids(source, limit).flatMap(ids -> offered(definition, ids));
        }));
    }

    private static <I> Mono<List<String>> ids(final EnrichmentSource<I, ?, ?, ?> source, final int limit) {

        return ReactorFlow.toFlux(source.pending(limit))
            .take(limit)
            .map(source::idOf)
            .map(BatchPayload::checked)
            .distinct()
            .collectList();
    }

    private Mono<SweepResult> offered(final EnrichmentDefinition definition, final List<String> ids) {

        if (ids.isEmpty()) {

            return Mono.just(SweepResult.nothingPending(definition.name()));
        }
        return offer.offer(definition, ids)
            .map(batches -> new SweepResult(definition.name(), SweepResult.Reason.QUEUED, batches, ids.size(), null));
    }
}
