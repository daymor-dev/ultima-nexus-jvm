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

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Enqueues given rows of one source: refuses a request that cannot be carried out before reading anything but the
 * existence of the rows, skips the rows that already have a value, and queues the rest within the quota allowance. A
 * tenant-scoped source is enqueued only under the tenant its pipeline carries.
 */
final class RowEnqueuer {

    /** What the quota leaves background work. */
    private final BatchBudget budget;

    /** Offers the batches to the job queue. */
    private final BatchOffer offer;

    RowEnqueuer(final BatchBudget batchBudget, final ReactiveJobQueuePort jobQueue) {

        this.budget = batchBudget;
        this.offer = new BatchOffer(jobQueue);
    }

    Mono<EnqueueResult> enqueue(final EnrichmentSource<?, ?, ?, ?> source, final Collection<String> ids) {

        final List<String> asked = List.copyOf(new LinkedHashSet<>(ids));
        final Optional<EnrichmentRequestException> refusal = BatchPayload.refusalOf(source.definition(), asked);

        if (refusal.isPresent()) {

            return Mono.error(refusal.get());
        }

        if (asked.isEmpty()) {

            return Mono.just(EnqueueResult.nothingPending(source.definition().name(), 0));
        }
        return SourceTenancy.confined(source.definition(), () -> known(source, asked));
    }

    private <I> Mono<EnqueueResult> known(final EnrichmentSource<I, ?, ?, ?> source, final List<String> asked) {

        return ReactorFlow.toFlux(source.existing(asked)).collect(Collectors.toSet()).flatMap(existing -> {

            final List<String> unknown = asked.stream().filter(id -> !existing.contains(id)).toList();

            if (!unknown.isEmpty()) {

                return Mono.error(EnrichmentRequestException.unknown(unknown));
            }
            return ReactorFlow.toFlux(source.stillPending(asked))
                .map(source::idOf)
                .filter(Set.copyOf(asked)::contains)
                .distinct()
                .collectList()
                .flatMap(pending -> offerPending(source.definition(), asked.size(), pending));
        });
    }

    private Mono<EnqueueResult> offerPending(
        final EnrichmentDefinition definition, final int asked, final List<String> pending) {

        final int skipped = asked - pending.size();

        if (pending.isEmpty()) {

            return Mono.just(EnqueueResult.nothingPending(definition.name(), skipped));
        }
        return budget.allowance().flatMap(allowance -> within(definition, allowance, skipped, pending));
    }

    private Mono<EnqueueResult> within(
        final EnrichmentDefinition definition, final Allowance allowance, final int skipped,
        final List<String> pending) {

        if (allowance.batches() == 0) {

            return Mono.just(new EnqueueResult(definition.name(), EnqueueResult.Reason.QUOTA_EXHAUSTED, 0, 0, skipped,
                pending.size(), allowance.resumeAt()));
        }

        final int needed = (pending.size() + definition.batchSize() - 1) / definition.batchSize();
        final int rows = Math.min(pending.size(), Math.min(needed, allowance.batches()) * definition.batchSize());
        final int deferred = pending.size() - rows;

        return offer.offer(definition, pending.subList(0, rows))
            .map(batches -> new EnqueueResult(definition.name(), EnqueueResult.Reason.QUEUED, batches, rows, skipped,
                deferred, allowance.resumeAtWhenDeferred(deferred)));
    }
}
