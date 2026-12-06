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

import java.util.ArrayList;
import java.util.List;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Cuts rows into batches of a source and offers each to the job queue under its dedupe key, for the sweep and the
 * enqueue alike, so a row queued by both lands in the same batch when the batches are the same.
 */
final class BatchOffer {

    /** The job queue the batches go to. */
    private final ReactiveJobQueuePort queue;

    BatchOffer(final ReactiveJobQueuePort jobQueue) {

        this.queue = jobQueue;
    }

    Mono<Integer> offer(final EnrichmentDefinition definition, final List<String> ids) {

        return offer(definition, ids, BatchMode.PENDING);
    }

    Mono<Integer> offer(final EnrichmentDefinition definition, final List<String> ids, final BatchMode mode) {

        final List<BatchPayload> batches = new ArrayList<>();

        for (int from = 0; from < ids.size(); from += definition.batchSize()) {

            batches.add(new BatchPayload(definition.promptVersion(),
                ids.subList(from, Math.min(ids.size(), from + definition.batchSize())), mode));
        }
        return Flux.fromIterable(batches)
            .concatMap(batch -> ReactorFlow
                .toMono(queue.enqueue(JobRequest.of(EnrichmentEngine.JOB_KIND, definition.name(), batch.encode())
                    .withDedupeKey(batch.dedupeKey(definition.name())))))
            .then(Mono.just(batches.size()));
    }
}
