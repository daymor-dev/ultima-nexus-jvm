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

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;

/**
 * Service-layer mixin for the reactive bulk-delete use case of an entity declaring row ownership.
 *
 * <p>
 * Every identifier must name a row the caller may write before the first delete runs: one that is absent or
 * belongs to someone else answers {@code 404} for the whole request and nothing is deleted. The rows are then
 * deleted through the scope-taking single-row {@code deleteById}.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class NoteService
 *     implements ReactiveServiceWriteByIdOwned<UUID, Note>, ReactiveServiceDeleteAllByIdOwned<UUID, Note> {
 *
 *     // the scope source and the write transaction come with the write mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceWriteByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServiceDeleteAllByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveServiceDeleteAllById<I, M>, ReactiveServiceWriteByIdOwned<I, M> {

    @Override
    default Flow.Publisher<BulkResult<I>> deleteAllById(
        final OwnershipScope scope, final List<I> ids, final BulkLimits limits) {

        final Flux<BulkResult<I>> verifiedThenDeleted = Flux.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(ids.size(), limits);
            final OwnershipScope writable = scope.writable();

            return Flux.fromIterable(ids)
                .concatMap(id -> ReactorFlow.toFlux(existsById(writable, id))
                    .next()
                    .filter(Boolean::booleanValue)
                    .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelName(), id))))
                .then()
                .thenMany(
                    Flux.defer(() -> ReactorFlow.toFlux(ReactiveBulkWrites.deleteAll(ids, limits, defaultBulkStrategy(),
                        id -> existsById(scope, id), id -> deleteById(scope, id), getWriteTransaction()))));
        });

        return ReactorFlow.toFlow(verifiedThenDeleted);
    }
}
