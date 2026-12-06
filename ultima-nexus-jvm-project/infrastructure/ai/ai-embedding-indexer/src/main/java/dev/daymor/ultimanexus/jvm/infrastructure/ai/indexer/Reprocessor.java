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

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Queues rows to be embedded again whatever their vector says: named rows, or one bounded page of all rows of a
 * collection, within the embedding quota allowance. A collection that is switched off queues nothing, and a
 * tenant-scoped one is handled only under a tenant. Nothing is read when the request cannot be carried out.
 */
final class Reprocessor {

    /** Offers the batches to the job queue. */
    private final BatchQueue batches;

    /** What the quota leaves a sweep. */
    private final EmbeddingBudget budget;

    Reprocessor(final BatchQueue queue, final EmbeddingBudget quota) {

        this.batches = queue;
        this.budget = quota;
    }

    Mono<EmbeddingReprocessResult> reprocess(final EmbeddingSource<?> source, final EmbeddingReprocessRequest request) {

        final EmbeddingDefinition definition = source.definition();
        final int most = definition.batchSize() * definition.maxBatchesPerRun();
        final List<String> named = request.ids();

        if (named != null) {

            final List<String> unique = List.copyOf(new LinkedHashSet<>(named));

            if (unique.size() > most) {

                return Mono.error(new IllegalArgumentException("At most " + most + " rows are queued at once."));
            }
            unique.forEach(RowVersion::requireId);
        } else if (request.after() != null) {

            RowVersion.requireId(request.after());
        }

        if (!source.enabled()) {

            return Mono.just(EmbeddingReprocessResult.paused());
        }
        return IndexTenant.of(definition).then(Mono.defer(() -> read(source, request, most)));
    }

    private Mono<EmbeddingReprocessResult> read(
        final EmbeddingSource<?> source, final EmbeddingReprocessRequest request, final int most) {

        final List<String> named = request.ids();

        if (named == null) {

            return ReactorFlow.toFlux(source.versions(request.after(), most))
                .take(most)
                .map(RowVersion::id)
                .distinct()
                .collectList()
                .flatMap(ids -> within(new Plan(source.definition(), ids, 0, request, ids.size() >= most)));
        }

        final List<String> asked = List.copyOf(new LinkedHashSet<>(named));

        if (asked.isEmpty()) {

            return Mono.just(EmbeddingReprocessResult.nothingToDo(0));
        }
        return ReactorFlow.toFlux(source.existing(asked)).collect(Collectors.toSet()).flatMap(existing -> {

            final List<String> known = asked.stream().filter(existing::contains).toList();

            return within(new Plan(source.definition(), known, asked.size() - known.size(), request, false));
        });
    }

    private Mono<EmbeddingReprocessResult> within(final Plan plan) {

        if (plan.rows().isEmpty()) {

            return Mono.just(EmbeddingReprocessResult.nothingToDo(plan.skipped()));
        }
        return budget.allowance().flatMap(allowance -> {

            if (allowance.batches() == 0) {

                return Mono.just(new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0,
                    plan.skipped(), plan.rows().size(), plan.cursor(0), allowance.resumeAt()));
            }

            final int size = plan.definition().batchSize();
            final int needed = (plan.rows().size() + size - 1) / size;
            final int queued = Math.min(plan.rows().size(), Math.min(needed, allowance.batches()) * size);
            final int deferred = plan.rows().size() - queued;

            return batches.offerForced(plan.definition(), plan.rows().subList(0, queued))
                .map(offered -> new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, offered, queued,
                    plan.skipped(), deferred, plan.cursor(queued), resumeAt(allowance, deferred)));
        });
    }

    private static @Nullable Instant resumeAt(final IndexAllowance allowance, final int deferred) {

        if (deferred == 0) {

            return null;
        }
        return allowance.resumeAt();
    }

    /**
     * What a request resolved to: the rows to embed and where a following page starts.
     *
     * @param definition the collection declaration.
     * @param rows       the rows to embed, in order.
     * @param skipped    the named rows that do not exist.
     * @param request    the request.
     * @param full       whether the "all rows" page is full, so a next page may follow.
     */
    private record Plan(
        EmbeddingDefinition definition, List<String> rows, int skipped, EmbeddingReprocessRequest request,
        boolean full) {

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
