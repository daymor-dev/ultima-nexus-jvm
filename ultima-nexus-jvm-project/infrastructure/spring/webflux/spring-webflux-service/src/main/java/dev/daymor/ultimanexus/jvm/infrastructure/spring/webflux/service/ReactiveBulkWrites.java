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
import java.util.function.BiFunction;
import java.util.function.Function;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkResultEnforcer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkStrategyResolver;

/**
 * Runs a reactive bulk replace, patch or delete over the reactive single-row write of the same name, one item
 * after another, under the transaction boundary the effective {@link BulkStrategy} asks for.
 *
 * <p>
 * The outcome contract is the one the blocking {@code ServiceUpdateAll}, {@code ServicePatchAll} and
 * {@code ServiceDeleteAllById} produce: a replace or patch reports {@code UPDATED} per item and echoes the
 * client names, a delete reports {@code DELETED} for a removed row and {@code SKIPPED} for one that was not
 * there, a refused item is reported {@code FAILED} in its own slot, and an over-cap request is refused whole. A
 * replace or patch also honours {@code Prefer: handling=strict}. Every item goes through the service's own
 * single-row write, so the write guards, the preparation and the events of one request per item apply to each.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Note>> result
 *     = ReactiveBulkWrites.updateAll(request, limits, BulkStrategy.PARTIAL, service::updateById, transaction);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkSeries
 * @since  0.9.0
 */
// One home for the three runners that share a series engine; splitting them would repeat the same imports.
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class ReactiveBulkWrites {

    private ReactiveBulkWrites() {

        // Not instantiable
    }

    /**
     * Replaces the row each item of {@code request} names.
     *
     * @param  <I>             The identifier type.
     * @param  <M>             The model type.
     * @param  request         the replacement items, each carrying the identifier of the row it replaces.
     * @param  limits          the resolved per-request safety caps.
     * @param  defaultStrategy the strategy used when the request names none.
     * @param  updater         the single-row replace every item goes through.
     * @param  transaction     the seam opening the transaction boundary.
     * @return                 a publisher emitting the single {@link BulkResult}.
     */
    public static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Flow.Publisher<BulkResult<M>>
        updateAll(
            final BulkRequest<M> request, final BulkLimits limits, final BulkStrategy defaultStrategy,
            final BiFunction<I, M, Flow.Publisher<M>> updater, final ReactiveWriteTransaction transaction) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultStrategy);

            return ReactiveBulkSeries
                .run(request.items().size(), strategy, request::clientIdAt, index -> replace(request, index, updater),
                    transaction)
                .map(list -> BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(list, null)));
        }));
    }

    /**
     * Patches the row each target id names with the patch at the same position.
     *
     * @param  <I>             The identifier type.
     * @param  <M>             The model type.
     * @param  request         the patches, one per target.
     * @param  targetIds       the identifiers of the rows to patch, parallel to the items.
     * @param  limits          the resolved per-request safety caps.
     * @param  defaultStrategy the strategy used when the request names none.
     * @param  patcher         the single-row patch every item goes through.
     * @param  transaction     the seam opening the transaction boundary.
     * @return                 a publisher emitting the single {@link BulkResult}.
     */
    public static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Flow.Publisher<BulkResult<M>>
        patchAll(
            final BulkRequest<Patch> request, final List<I> targetIds, final BulkLimits limits,
            final BulkStrategy defaultStrategy, final BiFunction<I, Patch, Flow.Publisher<M>> patcher,
            final ReactiveWriteTransaction transaction) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            BulkRequestPreconditions.requireParallelTargets(request.items().size(), targetIds.size());
            final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultStrategy);

            return ReactiveBulkSeries
                .run(request.items().size(), strategy, request::clientIdAt,
                    index -> patch(request, targetIds.get(index), index, patcher), transaction)
                .map(list -> BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(list, null)));
        }));
    }

    /**
     * Deletes the row each identifier names; an identifier whose row is not there is reported {@code SKIPPED}.
     *
     * @param  <I>         The identifier type.
     * @param  ids         the identifiers of the rows to delete.
     * @param  limits      the resolved per-request safety caps.
     * @param  strategy    the transaction strategy; a delete request carries no override.
     * @param  exists      tells whether the row of an identifier is there.
     * @param  deleter     the single-row delete every found row goes through.
     * @param  transaction the seam opening the transaction boundary.
     * @return             a publisher emitting the single {@link BulkResult}.
     */
    public static <I extends Comparable<? super I> & Serializable> Flow.Publisher<BulkResult<I>> deleteAll(
        final List<I> ids, final BulkLimits limits, final BulkStrategy strategy,
        final Function<I, Flow.Publisher<Boolean>> exists, final Function<I, Flow.Publisher<Void>> deleter,
        final ReactiveWriteTransaction transaction) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(ids.size(), limits);

            return ReactiveBulkSeries
                .run(ids.size(), strategy, index -> null, index -> delete(ids.get(index), index, exists, deleter),
                    transaction)
                .map(list -> BulkResult.of(list, null));
        }));
    }

    private static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Mono<BulkItemOutcome<M>>
        replace(final BulkRequest<M> request, final int index, final BiFunction<I, M, Flow.Publisher<M>> updater) {

        final M model = request.items().get(index);
        final I id = model.getId();

        if (id == null) {

            return Mono.error(new InvalidInputException("Bulk update item at index "
                + index
                + " carries no identifier — every replacement item must specify the row it replaces"));
        }
        return ReactorFlow.toMono(updater.apply(id, model))
            .map(updated -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.UPDATED, updated));
    }

    private static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Mono<BulkItemOutcome<M>> patch(
            final BulkRequest<Patch> request, final I id, final int index,
            final BiFunction<I, Patch, Flow.Publisher<M>> patcher) {

        return ReactorFlow.toMono(patcher.apply(id, request.items().get(index)))
            .map(updated -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.UPDATED, updated));
    }

    private static <I extends Comparable<? super I> & Serializable> Mono<BulkItemOutcome<I>> delete(
        final I id, final int index, final Function<I, Flow.Publisher<Boolean>> exists,
        final Function<I, Flow.Publisher<Void>> deleter) {

        return ReactorFlow.toFlux(exists.apply(id)).next().defaultIfEmpty(Boolean.FALSE).flatMap(found -> {

            if (!found) {

                return Mono.just(BulkItemOutcome.success(index, null, BulkItemStatus.SKIPPED, id));
            }
            return ReactorFlow.toMono(deleter.apply(id))
                .then(Mono.fromSupplier(() -> BulkItemOutcome.success(index, null, BulkItemStatus.DELETED, id)));
        });
    }
}
