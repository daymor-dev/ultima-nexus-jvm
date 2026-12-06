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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.BulkRequestPreconditions;

/**
 * Service-layer mixin for the reactive bulk-patch use case of an entity declaring row ownership.
 *
 * <p>
 * Before the first patch is written every item is applied to the row it targets as a dry run: a row the caller
 * may not write answers {@code 404}, a patch that does not apply is refused, and a patch moving a row to a
 * foreign owner is refused with the same {@code RowOwnershipViolationException} a single patch raises - each
 * for the whole request, with nothing stored. The patches are then written through the scope-taking single-row
 * {@code applyPatchById}.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class NoteService
 *     implements ReactiveServicePatchByIdOwned<UUID, Note>, ReactiveServicePatchAllOwned<UUID, Note> {
 *
 *     // the claim, the scope source and the write transaction come with the patch mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServicePatchByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServicePatchAllOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServicePatchAll<I, M>, ReactiveServicePatchByIdOwned<I, M> {

    @Override
    default Flow.Publisher<BulkResult<M>> patchAll(
        final OwnershipScope scope, final BulkRequest<Patch> request, final List<I> targetIds,
        final PatchApplier<M> applier, final BulkLimits limits) {

        final Flux<BulkResult<M>> verifiedThenPatched = Flux.defer(() -> {

            BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
            BulkRequestPreconditions.requireParallelTargets(request.items().size(), targetIds.size());
            return Flux.range(0, request.items().size())
                .concatMap(index -> dryRun(scope, targetIds.get(index), request.items().get(index), applier))
                .then()
                .thenMany(Flux.defer(() -> ReactorFlow.toFlux(ReactiveBulkWrites.patchAll(request, targetIds, limits,
                    defaultBulkStrategy(), (id, patch) -> applyPatchById(scope, id, patch, applier, snapshot -> true),
                    getWriteTransaction()))));
        });

        return ReactorFlow.toFlow(verifiedThenPatched);
    }

    private Mono<M> dryRun(final OwnershipScope scope, final I id, final Patch patch, final PatchApplier<M> applier) {

        return ReactorFlow.toFlux(getReactiveOutputPortFindByIdOwned().findById(scope.writable(), id))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .map(target -> PatchDispatcher.dispatch(patch, target, applier))
            .flatMap(merged -> claiming(scope, merged));
    }
}
