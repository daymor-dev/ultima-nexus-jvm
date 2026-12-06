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

import java.util.List;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;

/**
 * Runs the items of a reactive bulk write one after another under the transaction boundary a
 * {@link BulkStrategy} asks for.
 *
 * <p>
 * The one place the reactive bulk operations share: {@link ReactiveBulkSave} (create),
 * {@link ReactiveBulkWrites} (replace, patch, delete) each supply only what one item does. A domain or
 * data-access refusal of an item is carried out of its transaction as {@link ItemRefused}, so the surrounding
 * transaction rolls back before the outcome is reported.
 * </p>
 * <ul>
 * <li>{@link BulkStrategy#ALL_OR_NOTHING}: one transaction for the series. The first refused item rolls
 * everything back and is reported {@code FAILED}; every other item is reported {@code SKIPPED}.</li>
 * <li>{@link BulkStrategy#PARTIAL}: one transaction per item. A refused item is reported {@code FAILED} and the
 * others commit on their own.</li>
 * <li>{@link BulkStrategy#BEST_EFFORT}: one outer transaction with a savepoint per item. A refused item is rolled
 * back to its savepoint and reported {@code FAILED}; the others commit together with the outer transaction.</li>
 * </ul>
 *
 * {@snippet :
 *
 * Mono<List<BulkItemOutcome<Note>>> outcomes
 *     = ReactiveBulkSeries.run(2, BulkStrategy.PARTIAL, index -> null, index -> outcomeOf(index), transaction);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkSave
 * @since  0.9.0
 */
final class ReactiveBulkSeries {

    private ReactiveBulkSeries() {

        // Not instantiable
    }

    /**
     * Runs {@code size} items in order.
     *
     * @param  <T>         The item type each outcome reports.
     * @param  size        the number of items.
     * @param  strategy    the effective transaction strategy.
     * @param  clientIds   the client name echoed for a position, or {@code null}.
     * @param  item        the work of one position, emitting that position's outcome.
     * @param  transaction the seam opening the transaction boundary.
     * @return             the outcomes in request order.
     */
    static <T> Mono<List<BulkItemOutcome<T>>> run(
        final int size, final BulkStrategy strategy, final IntFunction<@Nullable String> clientIds,
        final IntFunction<Mono<BulkItemOutcome<T>>> item, final ReactiveWriteTransaction transaction) {

        if (strategy == BulkStrategy.ALL_OR_NOTHING) {

            final Mono<List<BulkItemOutcome<T>>> series
                = Flux.range(0, size).concatMap(index -> guarded(index, item)).collectList();

            return transaction.run(series)
                .onErrorResume(ItemRefused.class, refused -> Mono.just(refused.rolledBack(size, clientIds)));
        }

        if (strategy == BulkStrategy.BEST_EFFORT) {

            return transaction.run(Flux.range(0, size)
                .concatMap(index -> transaction.runInSavepoint(guarded(index, item))
                    .onErrorResume(ItemRefused.class, refused -> Mono.just(refused.<T>failed(clientIds))))
                .collectList());
        }
        return Flux.range(0, size)
            .concatMap(index -> transaction.run(guarded(index, item))
                .onErrorResume(ItemRefused.class, refused -> Mono.just(refused.<T>failed(clientIds))))
            .collectList();
    }

    private static <
        T> Mono<BulkItemOutcome<T>> guarded(final int index, final IntFunction<Mono<BulkItemOutcome<T>>> item) {

        return Mono.defer(() -> item.apply(index))
            .onErrorMap(ItemRefused::refuses, error -> new ItemRefused(index, error));
    }
}
