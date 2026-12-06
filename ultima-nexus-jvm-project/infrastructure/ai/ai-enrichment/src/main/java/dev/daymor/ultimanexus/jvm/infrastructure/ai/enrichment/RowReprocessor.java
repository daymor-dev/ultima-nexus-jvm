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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Reprocessing;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Queues rows to be redone whatever their value: named rows, or one bounded page of all rows of a source, within the
 * quota allowance. The 'current' mark is ignored, a row an owner removed the value of only when the request says so,
 * and nothing is read when the request cannot be carried out. A tenant-scoped source is reprocessed only under a
 * tenant.
 */
final class RowReprocessor {

    /** What the quota leaves background work. */
    private final BatchBudget budget;

    /** Offers the batches to the job queue. */
    private final BatchOffer offer;

    RowReprocessor(final BatchBudget batchBudget, final BatchOffer batchOffer) {

        this.budget = batchBudget;
        this.offer = batchOffer;
    }

    Mono<ReprocessResult> reprocess(final EnrichmentSource<?, ?, ?, ?> source, final ReprocessRequest request) {

        final Optional<EnrichmentRequestException> refusal = refusalOf(source, request);

        if (refusal.isPresent()) {

            return Mono.error(refusal.get());
        }
        return SourceTenancy.confined(source.definition(), () -> read(source, request));
    }

    private static Optional<EnrichmentRequestException> refusalOf(
        final EnrichmentSource<?, ?, ?, ?> source, final ReprocessRequest request) {

        final List<String> named = request.ids();
        final String after = request.after();
        EnrichmentRequestException.@Nullable Reason refused = null;

        if (source.reprocessing().isEmpty()) {

            refused = EnrichmentRequestException.Reason.NOT_REPROCESSABLE;
        } else if (named != null) {

            return BatchPayload.refusalOf(source.definition(), List.copyOf(new LinkedHashSet<>(named)));
        } else if (after != null && !BatchPayload.valid(after)) {

            refused = EnrichmentRequestException.Reason.INVALID_ID;
        }
        return Optional.ofNullable(refused).map(EnrichmentRequestException::of);
    }

    private <I> Mono<ReprocessResult> read(final EnrichmentSource<I, ?, ?, ?> source, final ReprocessRequest request) {

        final Reprocessing<I> reprocessing = source.reprocessing().orElseThrow();
        final List<String> named = request.ids();

        if (named == null) {

            return page(source, reprocessing, request);
        }

        final List<String> asked = List.copyOf(new LinkedHashSet<>(named));

        if (asked.isEmpty()) {

            return Mono.just(ReprocessResult.nothingToDo(0));
        }
        return ReactorFlow.toFlux(source.existing(asked)).collect(Collectors.toSet()).flatMap(existing -> {

            final List<String> unknown = asked.stream().filter(id -> !existing.contains(id)).toList();

            if (!unknown.isEmpty()) {

                return Mono.error(EnrichmentRequestException.unknown(unknown));
            }
            return ReactorFlow.toFlux(reprocessing.rows(asked, request.reverted()))
                .map(source::idOf)
                .filter(Set.copyOf(asked)::contains)
                .distinct()
                .collectList()
                .flatMap(
                    rows -> within(new Plan(source.definition(), rows, asked.size() - rows.size(), request, false)));
        });
    }

    private <I> Mono<ReprocessResult> page(
        final EnrichmentSource<I, ?, ?, ?> source, final Reprocessing<I> reprocessing, final ReprocessRequest request) {

        final EnrichmentDefinition definition = source.definition();
        final int limit = definition.batchSize() * definition.maxBatchesPerRun();

        return ReactorFlow.toFlux(reprocessing.ids(request.after(), limit, request.reverted()))
            .take(limit)
            .map(BatchPayload::checked)
            .distinct()
            .collectList()
            .flatMap(ids -> within(new Plan(definition, ids, 0, request, ids.size() >= limit)));
    }

    private Mono<ReprocessResult> within(final Plan plan) {

        if (plan.rows().isEmpty()) {

            return Mono.just(ReprocessResult.nothingToDo(plan.skippedReverted()));
        }
        return budget.allowance().flatMap(allowance -> {

            if (allowance.batches() == 0) {

                return Mono.just(new ReprocessResult(ReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0,
                    plan.skippedReverted(), plan.rows().size(), plan.cursor(0), allowance.resumeAt()));
            }

            final int size = plan.definition().batchSize();
            final int needed = (plan.rows().size() + size - 1) / size;
            final int queued = Math.min(plan.rows().size(), Math.min(needed, allowance.batches()) * size);
            final int deferred = plan.rows().size() - queued;

            return offer.offer(plan.definition(), plan.rows().subList(0, queued), plan.mode())
                .map(batches -> new ReprocessResult(ReprocessResult.Reason.QUEUED, batches, queued,
                    plan.skippedReverted(), deferred, plan.cursor(queued), allowance.resumeAtWhenDeferred(deferred)));
        });
    }

    /**
     * What a request resolved to: the rows to redo and where a following page starts.
     *
     * @param definition      the source declaration.
     * @param rows            the rows to redo, in order.
     * @param skippedReverted the named rows left alone because they are reverted.
     * @param request         the request.
     * @param full            whether the "all rows" page is full, so a next page may follow.
     */
    private record Plan(
        EnrichmentDefinition definition, List<String> rows, int skippedReverted, ReprocessRequest request,
        boolean full) {

        BatchMode mode() {

            return BatchMode.of(request.reverted());
        }

        // Rows the quota had no room for come first on the next page, so the cursor stops before them.
        @Nullable
        String cursor(final int queued) {

            if (!request.all() || queued >= rows.size() && !full) {

                return null;
            }

            if (queued == 0) {

                return request.after();
            }
            return rows.get(Math.min(queued, rows.size()) - 1);
        }
    }
}
