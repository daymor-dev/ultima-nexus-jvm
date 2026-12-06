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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.IntFunction;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;

/**
 * Strategy-aware transaction boundary for body-driven bulk
 * operations: runs an indexed series of per-item write closures
 * under the transaction shape dictated by a {@link BulkStrategy}
 * and returns the per-item outcomes in index order.
 *
 * <p>
 * The three strategies differ only in how the per-item work is
 * wrapped:
 * </p>
 * <ul>
 * <li>{@link BulkStrategy#ALL_OR_NOTHING} — one transaction
 * around the whole series. The first item that throws rolls the
 * transaction back; the returned list reports that item as
 * {@code FAILED} and every other item as {@code SKIPPED}.</li>
 * <li>{@link BulkStrategy#PARTIAL} — a fresh
 * {@code Propagation.REQUIRES_NEW} transaction per item. A
 * throwing item is rolled back and reported as {@code FAILED}; its
 * committed siblings are unaffected.</li>
 * <li>{@link BulkStrategy#BEST_EFFORT} — one outer transaction
 * with a savepoint taken before each item. A throwing item rolls
 * back to its savepoint and is reported as {@code FAILED}; the
 * outer transaction commits the survivors at the end.</li>
 * </ul>
 *
 * <p>
 * The framework's bulk auto-configuration registers the
 * Spring-backed implementation as a bean; the generated service
 * receives it through constructor injection and exposes it to the
 * interface-based service mixins via their
 * {@code getBulkTransactionExecutor()} accessor, so each
 * application context demarcates its bulk writes against its own
 * transaction manager.
 * </p>
 *
 * {@snippet :
 *
 * List<BulkItemOutcome<Company>> outcomes = executor.execute(BulkStrategy.PARTIAL, request.items().size(), index -> {
 *
 *     Company saved = outputPort.save(request.items().get(index));
 *     return BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.CREATED, saved);
 * }, (index, error) -> BulkItemOutcome.failure(index, request.clientIdAt(index), toItemError(error)),
 *     index -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.SKIPPED, null));
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkStrategy
 * @since  0.9.0
 */
public interface BulkTransactionExecutor {

    /**
     * Runs {@code itemCount} per-item write closures under the
     * transaction boundary chosen by {@code strategy} and returns
     * one outcome per index, in ascending index order.
     *
     * @param  <R>            the item type carried by successful
     *                        outcomes.
     * @param  strategy       the transaction strategy to apply;
     *                        never {@code null}.
     * @param  itemCount      the number of items to process;
     *                        non-negative.
     * @param  perItemWork    the write closure for an index — it
     *                        performs the persistence call and
     *                        returns the success outcome
     *                        ({@code CREATED} / {@code UPDATED} /
     *                        {@code DELETED} / {@code SKIPPED}),
     *                        or throws to signal the item failed.
     * @param  failedOutcome  builds the {@code FAILED} outcome for
     *                        an index from the exception
     *                        {@code perItemWork} threw — typically
     *                        mapping the exception to a
     *                        {@code BulkItemError}.
     * @param  skippedOutcome builds the {@code SKIPPED} outcome for
     *                        an index — used only by
     *                        {@link BulkStrategy#ALL_OR_NOTHING}
     *                        when a sibling failure forces the
     *                        whole request to roll back.
     * @return                the per-item outcomes in index order;
     *                        never {@code null}, exactly
     *                        {@code itemCount} entries.
     */
    <R> List<BulkItemOutcome<R>> execute(
        BulkStrategy strategy, int itemCount, IntFunction<BulkItemOutcome<R>> perItemWork,
        BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome,
        IntFunction<BulkItemOutcome<R>> skippedOutcome);

    /**
     * Runs a check over the whole request before any of its items is
     * written, inside one read-only transaction.
     *
     * <p>
     * A check that has to hold for every item — whether the caller may
     * change each addressed row, for instance — must be decided before
     * the first write: under {@link BulkStrategy#PARTIAL} each item
     * commits on its own, so a refusal discovered at the third item
     * would leave the first two applied. The single transaction keeps
     * every row the check loads managed while it is inspected, exactly
     * as the per-item work sees it. Whatever the check throws
     * propagates unchanged, rejecting the request with nothing written.
     * </p>
     *
     * {@snippet :
     *
     * executor.verify(() -> ids.forEach(this::requireWritable));
     * }
     *
     * @param check the verification to run; it throws to reject the
     *              request.
     */
    void verify(Runnable check);
}
