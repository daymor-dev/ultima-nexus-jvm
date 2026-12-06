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
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for partially updating an entity by its
 * identifier, binding {@link ReactiveInputPortApplyPatchById} so the load,
 * apply, and persist steps run inside a single transaction opened through
 * {@link ReactiveServiceTransactional}.
 *
 * <p>
 * The merge itself is the transport-neutral {@link PatchDispatcher} the
 * blocking stack uses, so every wire format (RFC 7396 merge-patch, RFC 6902
 * JSON-Patch, partial-DTO) and every per-entity {@link PatchApplier} behaves
 * identically on both stacks; only the composition differs. Because
 * {@code dispatch} is a pure function of the loaded target, it composes as a
 * plain mapping step on the publisher.
 * </p>
 *
 * <p>
 * The freshness coordinates guarding an RFC 7232 conditional PATCH are read
 * from the loaded model through {@link #versionSnapshotOf(Identifiable)}
 * rather than through a second query: the reactive load already holds the row,
 * so re-reading it to obtain the same columns would be pure waste. Entities
 * without optimistic locking or auditing inherit the default, which reports
 * {@link VersionSnapshot#EMPTY} and therefore only satisfies a trivial
 * precondition.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServicePatchById<UUID, Item> {
 *
 *     @Override
 *     public ReactiveOutputPortFindById<UUID, Item> getReactiveOutputPortFindById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public ReactiveOutputPortUpdateById<UUID, Item> getReactiveOutputPortUpdateById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public Class<Item> getModelClass() {
 *
 *         return Item.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortApplyPatchById
 * @since      0.9.0
 */
public interface ReactiveServicePatchById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortApplyPatchById<I, M>, ReactiveServiceWriteGuarded<I, M>, ReactiveServiceTransactional,
    ReactiveServiceVersionSnapshot<I, M> {

    /**
     * Returns the reactive output port used to load the persisted target
     * before applying the patch.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindById<I, M> getReactiveOutputPortFindById();

    /**
     * Returns the reactive output port used to persist the merged result.
     *
     * <p>
     * The write is a straight overwrite: the per-entity {@link PatchApplier}
     * has already produced the post-patch model in its entirety, so a field
     * left {@code null} by the merge is meant to clear its column and must be
     * propagated verbatim.
     * </p>
     *
     * <p>
     * It updates rather than saves because a patch always acts on a row it
     * has just loaded: the reactive save inserts unconditionally, so routing
     * the merged model through it re-inserts the existing row and the primary
     * key rejects a perfectly valid patch as a conflict.
     * </p>
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortUpdateById<I, M> getReactiveOutputPortUpdateById();

    /**
     * Returns the model class, which names the entity when the id addresses
     * no row.
     *
     * @return The model class.
     */
    @Override
    Class<M> getModelClass();

    /**
     * Loads the entity, evaluates the precondition, applies the patch, and
     * persists the merged result — all on one publisher, inside one
     * transaction.
     *
     * <p>
     * A load that finds nothing signals {@link NotFoundException}; a
     * precondition that rejects the loaded snapshot signals
     * {@link PreconditionFailedException}. Neither can be thrown to the
     * caller, which has no stack to catch on, so both become error signals on
     * the returned publisher and the reactive exception handler renders the
     * same problem detail the blocking stack returns.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Item> patched = itemService.applyPatchById(id, patch, applier, precondition);
     * }
     *
     * @param  id           The id of the target.
     * @param  patch        The parsed patch carrier.
     * @param  applier      The per-entity patch applier.
     * @param  precondition The post-load guard.
     * @return              A publisher emitting the single merged model, or
     *                      an error signal.
     */
    @Override
    default Flow.Publisher<M> applyPatchById(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        final Mono<M> merged = ReactorFlow.toFlux(getReactiveOutputPortFindById().findById(id))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMap(target -> guardPrecondition(target, precondition))
            .map(target -> PatchDispatcher.dispatch(patch, target, applier))
            .flatMap(model -> ReactorFlow.toFlux(guarded(new WriteAttempt.Update<>(model),
                () -> getReactiveOutputPortUpdateById().updateById(id, model))).next());

        return transactional(ReactorFlow.toFlow(merged));
    }
}
