/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Function;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs a predicate-driven write ({@code UPDATE_FILTERED}, {@code PATCH_FILTERED}, {@code DELETE_FILTERED},
 * {@code DELETE_ALL}) on the reactive stack: the matching rows are read through the entity's own filtered find,
 * then each one is written through the entity's own single-row write, all inside one transaction.
 *
 * <p>
 * Going through the single-row writes is the design decision, not a shortcut. A Spring Data R2DBC
 * {@code update(..).matching(..).apply(..)} or {@code delete(..).matching(..).all()} is one statement that
 * bypasses the entity callbacks, so it would skip the version check, the write guards, the domain events and
 * the history rows the single-row write produces, and it cannot narrow to the caller's rows or decide a new
 * owner. The blocking stack takes the same load-then-write path whenever any of that applies (see
 * {@code RepositoryDeleteFiltered}); on R2DBC, which has no cascade and no entity-callback-aware bulk
 * statement, it is the path for every entity. The cost is one statement per matched row, bounded by the
 * affected-row cap.
 * </p>
 *
 * <p>
 * The request is refused whole, and nothing is written, when more rows match than the cap allows
 * ({@link BulkLimits#maxAffectedRows()}) so a filter that is wider than the caller meant cannot rewrite a table.
 * {@code ?limit=N&order=col} bounds the write to the first {@code N} rows in that order, and a dry run executes
 * the writes inside a transaction that is rolled back.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<UUID>> result
 *     = ReactiveFilteredWrites.run(query -> findAll(filter, query), row -> deleteById(row.getId()), limits, tx);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceDeleteFiltered
 * @since  0.9.0
 */
public final class ReactiveFilteredWrites {

    private ReactiveFilteredWrites() {

        // Not instantiable
    }

    /**
     * Reads the matching rows, writes each one and reports how many were written.
     *
     * @param  <I>         The ID of type Comparable and Serializable.
     * @param  <M>         The {@link Identifiable} model.
     * @param  <R>         the type the result reports (the model, or the identifier for a delete).
     * @param  find        the filtered find of the rows the write may touch, taking the bounded query.
     * @param  write       the single-row write of one matched row.
     * @param  limits      the resolved per-request caps and write bounds.
     * @param  transaction the seam opening the transaction boundary.
     * @return             a publisher emitting the single aggregate result.
     */
    public static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, R> Flow.Publisher<BulkResult<R>> run(
            final Function<FindAllQuery<M>, Flow.Publisher<M>> find, final Function<M, Flow.Publisher<?>> write,
            final BulkLimits limits, final ReactiveWriteTransaction transaction) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final FilteredWriteBounds bounds = limits.filteredWriteBounds();
            final Mono<BulkResult<R>> matched = matching(find, limits)
                .flatMap(rows -> written(rows, write, bounds.dryRun() && !transaction.isTransactional()));

            if (bounds.dryRun() && transaction.isTransactional()) {

                return transaction.runRollingBack(matched);
            }
            return transaction.run(matched);
        }));
    }

    private static <I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Mono<List<M>> matching(
        final Function<FindAllQuery<M>, Flow.Publisher<M>> find, final BulkLimits limits) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        final int cap = limits.maxAffectedRows();
        final int fetch;

        if (bounds.isBounded()) {

            fetch = Math.min(bounds.limit(), cap + 1);
        } else {

            fetch = cap + 1;
        }
        final Order<M> order = orderOf(bounds);

        return Flux.from(ReactorFlow.toFlux(find.apply(FindAllQuery.of(PageRequest.ofSize(fetch), order))))
            .collectList()
            .doOnNext(rows -> requireWithinCap(rows.size(), cap));
    }

    private static <M> Order<M> orderOf(final FilteredWriteBounds bounds) {

        if (bounds.orderBy() == null) {

            return Order.unsorted();
        }
        return Order.by(Sort.<M>asc(bounds.orderBy()));
    }

    private static void requireWithinCap(final int matched, final int cap) {

        if (matched > cap) {

            throw new BulkSafetyViolationException("The filter matches more than the "
                + cap
                + " rows one request may write; narrow the filter or bound it with ?limit=N&order=<column>");
        }
    }

    private static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, R> Mono<BulkResult<R>>
        written(final List<M> rows, final Function<M, Flow.Publisher<?>> write, final boolean skipWrites) {

        if (skipWrites) {

            return Mono.just(BulkResult.filtered(rows.size()));
        }
        return Flux.fromIterable(rows)
            .concatMap(row -> Flux.from(ReactorFlow.toFlux(write.apply(row))))
            .then(Mono.fromSupplier(() -> BulkResult.filtered(rows.size())));
    }
}
