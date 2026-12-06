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
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;

/**
 * Service-layer mixin for the reactive bulk-replace use case of an entity declaring row ownership.
 *
 * <p>
 * Every item is claimed for the caller whose scope the controller resolved, and every row an item names must be
 * one the caller may write, before the first replace runs: a request naming a foreign owner is refused as a
 * whole with the same {@code RowOwnershipViolationException} a single replace raises, a row the caller may not
 * write answers {@code 404} for the whole request, and nothing is stored. The items are then written through
 * the scope-taking single-row {@code updateById}.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class NoteService
 *     implements ReactiveServiceWriteByIdOwned<UUID, Note>, ReactiveServiceUpdateAllOwned<UUID, Note> {
 *
 *     // the claim, the scope source and the write transaction come with the write mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceWriteByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServiceUpdateAllOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveServiceUpdateAll<I, M>, ReactiveServiceWriteByIdOwned<I, M> {

    @Override
    default Flow.Publisher<BulkResult<M>> updateAll(
        final OwnershipScope scope, final BulkRequest<M> request, final BulkLimits limits) {

        final Flux<BulkResult<M>> claimedThenReplaced = Flux.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            return Flux.fromIterable(request.items())
                .concatMap(item -> claiming(scope, item))
                .collectList()
                .map(claimed -> new BulkRequest<>(claimed, request.clientIds(), request.strategyOverride(),
                    request.strictHandling()))
                .flatMap(claimed -> requireWritable(scope, claimed).thenReturn(claimed))
                .flatMapMany(claimed -> ReactorFlow.toFlux(ReactiveBulkWrites.updateAll(claimed, limits,
                    defaultBulkStrategy(), (id, model) -> updateById(scope, id, model), getWriteTransaction())));
        });

        return ReactorFlow.toFlow(claimedThenReplaced);
    }

    private Mono<Void> requireWritable(final OwnershipScope scope, final BulkRequest<M> request) {

        final OwnershipScope writable = scope.writable();

        return Flux.fromIterable(request.items())
            .filter(model -> model.getId() != null)
            .concatMap(model -> ReactorFlow.toFlux(existsById(writable, model.getId()))
                .next()
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelName(), model.getId()))))
            .then();
    }
}
