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
import java.util.function.Predicate;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for partially updating a row of an owned
 * entity, narrowed to the caller on both halves of the operation.
 *
 * <p>
 * The owned peer of {@link ReactiveServicePatchById}. A patch reads a row and then
 * writes it, so both steps have to be narrowed: scoping only the load would let a
 * caller discover they cannot see a row and still overwrite it, and scoping only the
 * write would disclose its contents through the precondition check.
 * </p>
 *
 * <p>
 * The scope is resolved once, at the top of the default method, on the request's own
 * thread — and reused for the load and the write, so the two cannot disagree. This is
 * the same reason the other owned ports take it as a parameter: past the returned
 * publisher the caller is no longer knowable.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class PlaylistService implements ReactiveServicePatchByIdOwned<UUID, Playlist> {
 *
 *     @Override
 *     public ReactiveOutputPortFindByIdOwned<UUID, Playlist> getReactiveOutputPortFindByIdOwned() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortApplyPatchByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServicePatchByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortApplyPatchByIdOwned<I, M>, ReactiveServiceOwnedWrites<M>,
    ReactiveServiceWriteGuarded<I, M>, ReactiveServiceTransactional, ReactiveServiceVersionSnapshot<I, M> {

    /**
     * Gets the scope-taking by-id read port the patch loads its target through.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindByIdOwned<I, M> getReactiveOutputPortFindByIdOwned();

    /**
     * Gets the scope-taking by-id write port the merged model is saved through.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortWriteByIdOwned<I, M> getReactiveOutputPortWriteByIdOwned();

    /**
     * Gets the model class, for the not-found signal.
     *
     * @return The model class.
     */
    @Override
    Class<M> getModelClass();

    /**
     * Loads, merges and saves the row, refusing one outside the caller's scope.
     *
     * <p>
     * A row the caller cannot reach completes empty from the load and is reported as
     * not found — the same answer an absent id gives, so the response does not reveal
     * that the identifier names a real row.
     * </p>
     *
     * @param  scope        The caller's resolved scope.
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              A publisher emitting the single merged model, or an error
     *                      signal.
     */
    @Override
    default Flow.Publisher<M> applyPatchById(
        final OwnershipScope scope, final I id, final Patch patch, final PatchApplier<M> applier,
        final Predicate<VersionSnapshot> precondition) {

        // The same scope value for the load and the write, so the two halves cannot disagree: a read
        // deciding a row is visible while the write decides it is not would surface as a patch
        // reporting success and changing nothing. Narrowed to the writable rows, so a shared row the
        // caller may only read is absent to the patch.
        final OwnershipScope writable = scope.writable();
        final Mono<M> merged = ReactorFlow.toFlux(getReactiveOutputPortFindByIdOwned().findById(writable, id))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMap(target -> guardPrecondition(target, precondition))
            .flatMap(target -> claiming(scope, PatchDispatcher.dispatch(patch, target, applier)))
            .flatMap(model -> ReactorFlow.toFlux(guarded(new WriteAttempt.Update<>(model),
                () -> getReactiveOutputPortWriteByIdOwned().updateById(writable, id, model))).next());

        return transactional(ReactorFlow.toFlow(merged));
    }

    /**
     * Patches as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> applyPatchById(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return asActor(scope -> applyPatchById(scope, id, patch, applier, precondition),
            () -> ReactiveInputPortApplyPatchByIdOwned.super.applyPatchById(id, patch, applier, precondition));
    }
}
