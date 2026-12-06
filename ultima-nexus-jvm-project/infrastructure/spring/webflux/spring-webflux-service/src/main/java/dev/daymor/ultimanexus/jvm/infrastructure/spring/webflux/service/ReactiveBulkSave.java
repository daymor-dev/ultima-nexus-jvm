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

import java.util.concurrent.Flow;
import java.util.function.Function;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkResultEnforcer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkStrategyResolver;

/**
 * Runs a bulk create over a reactive single-row save, one item after another, under the transaction boundary
 * the effective {@link BulkStrategy} asks for.
 *
 * <p>
 * The outcome contract is the one the blocking {@code ServiceSaveAll} produces, so a client reads both stacks
 * the same way: each item reports {@code CREATED} or {@code FAILED} in its own slot, names are echoed, and an
 * over-cap or strict-and-failed request is refused as a whole.
 * </p>
 * <ul>
 * <li>{@link BulkStrategy#ALL_OR_NOTHING}: the whole series runs in one transaction. The first refused item
 * rolls everything back and is reported {@code FAILED}; every other item is reported {@code SKIPPED}.</li>
 * <li>{@link BulkStrategy#PARTIAL}: each item runs in its own transaction, so a refused item changes nothing
 * and the rest still commit.</li>
 * <li>{@link BulkStrategy#BEST_EFFORT}: a reactive transaction has no savepoints to roll an item back to, so
 * it behaves as {@code PARTIAL}.</li>
 * </ul>
 *
 * <p>
 * Items run strictly in order and one at a time: a bulk create is a sequence of writes whose index is part of
 * the answer, and interleaving them would make a failure's position depend on timing. An exception that is not
 * a domain refusal or a data-access failure is a defect, not an item outcome, and fails the whole request.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Note>> result
 *     = ReactiveBulkSave.run(request, limits, BulkStrategy.PARTIAL, service::save, writeTransaction);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceSaveAll
 * @since  0.9.0
 */
public final class ReactiveBulkSave {

    private ReactiveBulkSave() {

        // Not instantiable
    }

    /**
     * Creates every item of {@code request} through {@code saver}.
     *
     * @param  <M>             The model type.
     * @param  request         the model-side bulk-create request.
     * @param  limits          the resolved per-request safety caps.
     * @param  defaultStrategy the strategy used when the request names none.
     * @param  saver           the single-row save every item goes through, which owns the write guards, the
     *                         ownership claim and the events of a single create.
     * @param  transaction     the seam opening the transaction boundary.
     * @return                 a publisher emitting the single {@link BulkResult}.
     */
    public static <M> Flow.Publisher<BulkResult<M>> run(
        final BulkRequest<M> request, final BulkLimits limits, final BulkStrategy defaultStrategy,
        final Function<M, Flow.Publisher<M>> saver, final ReactiveWriteTransaction transaction) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultStrategy);

            return ReactiveBulkSeries
                .run(request.items().size(), strategy, request::clientIdAt, index -> create(request, index, saver),
                    transaction)
                .map(list -> BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(list, null)));
        }));
    }

    private static <M> Mono<BulkItemOutcome<M>> create(
        final BulkRequest<M> request, final int index, final Function<M, Flow.Publisher<M>> saver) {

        return Mono.defer(() -> ReactorFlow.toMono(saver.apply(request.items().get(index))))
            .map(saved -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.CREATED, saved));
    }
}
