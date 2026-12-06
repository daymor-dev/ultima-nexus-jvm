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

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for the by-id writes of an owned entity,
 * narrowed to the caller.
 *
 * <p>
 * Narrowing a write matters more than narrowing a read: an unscoped update or delete
 * lets a caller holding an identifier modify a row belonging to somebody else. Update,
 * delete and exists travel together because all three address a row by its id and all
 * three must be narrowed by the same decision.
 * </p>
 *
 * <p>
 * The writes narrow with {@link OwnershipScope#writable()}, not with the read scope:
 * a caller who may read the shared rows but not curate them finds a shared row absent
 * to an update or a delete. A replacement is also stored with an owner the caller may
 * write, decided as {@link ReactiveServiceOwnedWrites} decides it for a create.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> deleted = noteService.deleteById(scope, id); // 404 for a row the caller may not change
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveServiceWriteByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortWriteByIdOwned<I, M>, ReactiveServiceOwnedWrites<M>,
    ReactiveServiceWriteGuarded<I, M>, ReactiveServiceWritePreparation<I, M>, ReactiveServiceTransactional,
    ReactiveServiceDeleteCascade<I>, ReactiveServiceVersionSnapshot<I, M> {

    /**
     * Replaces the row identified by {@code id} when the caller may change it.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to replace.
     * @param  model The new state.
     * @return       A publisher emitting the saved model, or completing empty.
     */
    @Override
    default Flow.Publisher<M> updateById(final OwnershipScope scope, final I id, final M model) {

        return transactional(preparedUpdate(scope, id, model));
    }

    /**
     * Replaces the row only while the caller's precondition holds for the row as stored.
     *
     * <p>
     * The stored row is loaded through the same narrowed scope the write uses and checked in the same transaction,
     * so a row the caller may not change is absent here too (not found, never a hint that it exists) and an
     * {@code If-Unmodified-Since} (RFC 9110 section 13.1.4) cannot pass against a row another request has just
     * changed.
     * </p>
     *
     * @param  scope        The caller's resolved scope.
     * @param  id           The ID of the {@link Identifiable} to replace.
     * @param  model        The new state.
     * @param  precondition The guard evaluated against the stored row's snapshot.
     * @return              A publisher emitting the saved model, or an error signal.
     */
    @Override
    default Flow.Publisher<M> updateById(
        final OwnershipScope scope, final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        final Mono<M> stored = storedRow(scope, id, precondition);

        // The write is the service's own updateById, not a private copy of it, so whatever decorates that method (an
        // event published after the write, say) decorates the conditional write too.
        return transactional(
            ReactorFlow.toFlow(stored.flatMapMany(row -> ReactorFlow.toFlux(updateById(scope, id, model)))));
    }

    /**
     * Replaces as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> updateById(final I id, final M model) {

        return asActor(scope -> updateById(scope, id, model),
            () -> ReactiveInputPortWriteByIdOwned.super.updateById(id, model));
    }

    /**
     * Returns the scope-taking read port the conditional update loads the stored row through.
     *
     * <p>
     * The default refuses with {@link PreconditionNotSupportedException} (HTTP 501): a store with no read port cannot
     * test a caller's precondition against the stored row.
     * </p>
     *
     * @return                                   The reactive output port.
     * @throws PreconditionNotSupportedException always, in this default: the store has no read side.
     */
    default ReactiveOutputPortFindByIdOwned<I, M> getReactiveOutputPortFindByIdOwned() {

        throw new PreconditionNotSupportedException(getModelClass().getSimpleName());
    }

    // The row as the caller may change it: loaded through the narrowed writable scope, so a row the caller may not
    // reach is absent here, and checked against the caller's precondition.
    private Mono<M> storedRow(final OwnershipScope scope, final I id, final Predicate<VersionSnapshot> precondition) {

        return Flux.defer(() -> ReactorFlow.toFlux(getReactiveOutputPortFindByIdOwned().findById(scope.writable(), id)))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMap(row -> guardPrecondition(row, precondition));
    }

    private Flow.Publisher<M> preparedUpdate(final OwnershipScope scope, final I id, final M model) {

        final Flow.Publisher<M> replace = withPreparedUpdate(id, model,
            prepared -> ReactorFlow.toFlow(claiming(scope, prepared)
                .flatMapMany(owned -> ReactorFlow.toFlux(guarded(new WriteAttempt.Update<>(owned),
                    () -> getReactiveOutputPortWriteByIdOwned().updateById(scope.writable(), id, owned))))));

        return ReactorFlow.toFlow(ReactorFlow.toFlux(replace)
            .onErrorResume(InvalidInputException.class, refused -> hiddenOr(scope, id, refused)));
    }

    // A replacement that names another id than the addressed one is refused only for a row the caller may write: a
    // row outside the narrowed scope answers as absent, so the refusal never tells that the row exists.
    private Flux<M> hiddenOr(final OwnershipScope scope, final I id, final InvalidInputException refused) {

        return Flux.defer(() -> ReactorFlow.toFlux(getReactiveOutputPortFindByIdOwned().findById(scope.writable(), id)))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMapMany(visible -> Flux.<M>error(refused))
            .onErrorResume(PreconditionNotSupportedException.class, unsupported -> Flux.error(refused));
    }

    /**
     * Deletes the row identified by {@code id} when the caller may change it — never a
     * shared row the caller may only read.
     *
     * <p>
     * Gated on the row being in scope rather than only narrowed by it. The narrowed
     * {@code DELETE} removes nothing for a row the caller may not reach, but it completes the
     * same way a successful delete does — and the transport, having only a {@code Void} to
     * read, answered {@code 204} for a row that is still there. Erroring instead produces the
     * {@code 404} an absent id gives, which is also the answer it must not be
     * distinguishable from.
     * </p>
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to delete.
     * @return       A publisher completing when the delete has been applied, or signalling
     *               the row as absent when it is out of scope.
     */
    @Override
    default Flow.Publisher<Void> deleteById(final OwnershipScope scope, final I id) {

        // One narrowed scope for the gate and the delete, so a shared row the caller may only read is
        // absent to both rather than found by the first and left untouched by the second.
        final OwnershipScope writable = scope.writable();
        final Mono<Void> deleted = ReactorFlow.toFlux(getReactiveOutputPortWriteByIdOwned().existsById(writable, id))
            .next()
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMap(found -> Mono.from(ReactorFlow.toFlux(guarded(new WriteAttempt.Delete<>(id),
                () -> cascadeDelete(id, () -> getReactiveOutputPortWriteByIdOwned().deleteById(writable, id))))));

        return transactional(ReactorFlow.toFlow(deleted));
    }

    /**
     * Deletes the row only while the caller's precondition holds for the row as stored.
     *
     * <p>
     * The stored row is loaded through the same narrowed scope the delete uses and checked in the same transaction,
     * so a row the caller may not change is absent here too (not found, never a hint that it exists) and a stale
     * {@code If-Match} or {@code If-Unmodified-Since} (RFC 9110 section 13.1) deletes nothing.
     * </p>
     *
     * @param  scope        The caller's resolved scope.
     * @param  id           The ID of the {@link Identifiable} to delete.
     * @param  precondition The guard evaluated against the stored row's snapshot.
     * @return              A publisher completing when the delete has been applied, or an error signal.
     */
    @Override
    default Flow.Publisher<Void> deleteById(
        final OwnershipScope scope, final I id, final Predicate<VersionSnapshot> precondition) {

        // The delete is the service's own deleteById, not a private copy of it, so whatever decorates that method (an
        // event published after the delete, say) decorates the conditional delete too.
        return transactional(ReactorFlow
            .toFlow(storedRow(scope, id, precondition).flatMapMany(row -> ReactorFlow.toFlux(deleteById(scope, id)))));
    }

    /**
     * Deletes as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<Void> deleteById(final I id) {

        return asActor(scope -> deleteById(scope, id), () -> ReactiveInputPortWriteByIdOwned.super.deleteById(id));
    }

    /**
     * Gets the model class, for the not-found signal.
     *
     * @return The model class.
     */
    @Override
    Class<M> getModelClass();

    /**
     * Reports whether the caller can reach a row with that id.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID to test.
     * @return       A publisher emitting {@code true} only for a row in scope.
     */
    @Override
    default Flow.Publisher<Boolean> existsById(final OwnershipScope scope, final I id) {

        return getReactiveOutputPortWriteByIdOwned().existsById(scope, id);
    }

    /**
     * Checks existence as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<Boolean> existsById(final I id) {

        return asActor(scope -> existsById(scope, id), () -> ReactiveInputPortWriteByIdOwned.super.existsById(id));
    }
}
