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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAllOwned;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;

/**
 * Service-layer mixin for the reactive bulk-create use case of an entity declaring row ownership.
 *
 * <p>
 * Every item is claimed for the caller whose scope the controller resolved before the first one is written, so
 * a request naming a foreign owner is refused as a whole with the same {@code RowOwnershipViolationException}
 * a single create raises and nothing is stored, and an item naming no owner is stamped with the caller. The
 * items are then written through the scope-taking single-row {@code save}. The unscoped {@code saveAll}
 * resolves the acting scope exactly as the unscoped {@code save} does.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class NoteService implements ReactiveServiceSaveOwned<UUID, Note>, ReactiveServiceSaveAllOwned<UUID, Note> {
 *
 *     // the claim, the scope source and the write transaction come with the save mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceSaveOwned
 * @since      0.9.0
 */
public interface ReactiveServiceSaveAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServiceSaveAll<I, M>, ReactiveInputPortSaveAllOwned<I, M>, ReactiveInputPortSaveOwned<I, M>,
    ReactiveServiceOwnedWrites<M> {

    @Override
    default Flow.Publisher<BulkResult<M>> saveAll(
        final OwnershipScope scope, final BulkRequest<M> request, final BulkLimits limits) {

        final Flux<BulkResult<M>> claimedThenSaved = Flux.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            return Flux.fromIterable(request.items())
                .concatMap(item -> claiming(scope, item))
                .collectList()
                .map(claimed -> new BulkRequest<>(claimed, request.clientIds(), request.strategyOverride(),
                    request.strictHandling()))
                .flatMapMany(claimed -> ReactorFlow.toFlux(ReactiveBulkSave.run(claimed, limits, defaultBulkStrategy(),
                    model -> save(scope, model), getWriteTransaction())));
        });

        return ReactorFlow.toFlow(claimedThenSaved);
    }
}
