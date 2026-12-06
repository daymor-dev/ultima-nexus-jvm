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

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for replacing an entity by its
 * identifier, extending {@link ReactiveInputPortUpdateById}, running the write in a
 * transaction.
 *
 * <p>
 * {@link #updateById(Comparable, Identifiable)} runs in a transaction opened inside its own chain through
 * {@link ReactiveServiceTransactional}, so every statement of the update —
 * the existence check included — joins it and commits or rolls back as one.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceUpdateById<UUID, Item> {
 *
 *     @Override
 *     public ReactiveOutputPortUpdateById<UUID, Item> getReactiveOutputPortUpdateById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public ReactiveWriteTransaction getWriteTransaction() {
 *
 *         return writeTransaction;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortUpdateById
 * @since      0.9.0
 */
public interface ReactiveServiceUpdateById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortUpdateById<I, M>, ReactiveInputPortExistsById<I>, ReactiveServiceWriteGuarded<I, M>,
    ReactiveServiceWritePreparation<I, M>, ReactiveServiceTransactional, ReactiveServiceStoredRow<I, M> {

    /**
     * Returns the model class, which names the entity when a write or read addresses an id the store
     * does not hold.
     *
     * {@snippet :
     *
     * @Override
     * public Class<Item> getModelClass() {
     *
     *     return Item.class;
     * }
     * }
     *
     * @return The model class.
     */
    @Override
    Class<M> getModelClass();

    /**
     * Updates the entity, failing with a {@code NotFoundException} when the id addresses no row.
     *
     * <p>
     * The reactive output port writes through {@code R2dbcEntityTemplate}, which happily inserts a
     * row for an id the store does not hold — so the existence check is what makes an update of an
     * unknown id a {@code 404} rather than a silent create, exactly as on the blocking stack.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Item> updated = itemService.updateById(id, item);
     * }
     *
     * @param  id    The id to update.
     * @param  model The new state.
     * @return       The updated entity, or an error when the id addresses no row.
     */
    @Override
    default Flow.Publisher<M> updateById(final I id, final M model) {

        return transactional(
            ReactiveNotFoundGuard.whenPresent(this, getModelClass(), id, () -> preparedUpdate(id, model)));
    }

    /**
     * Updates the entity only while the caller's precondition holds for the row as stored.
     *
     * <p>
     * The stored row is loaded and checked in the same transaction as the write, so an
     * {@code If-Unmodified-Since} (RFC 9110 section 13.1.4) cannot pass against a row another request has just
     * changed. An id addressing no row signals {@code NotFoundException}; a rejected precondition signals
     * {@code PreconditionFailedException}.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Item> updated = itemService.updateById(scope, id, item, snapshot -> snapshot.version() == 3L);
     * }
     *
     * @param  scope        The caller's scope, unused: the entity declares no ownership.
     * @param  id           The id to update.
     * @param  model        The new state.
     * @param  precondition The guard evaluated against the stored row's snapshot.
     * @return              The updated entity, or an error signal.
     */
    @Override
    default Flow.Publisher<M> updateById(
        final OwnershipScope scope, final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        final Mono<M> stored = storedRow(id, precondition);

        // The write is the service's own updateById, not a private copy of it, so whatever decorates that method (an
        // event published after the write, say) decorates the conditional write too.
        return transactional(ReactorFlow.toFlow(stored.flatMapMany(row -> ReactorFlow.toFlux(updateById(id, model)))));
    }

    private Flow.Publisher<M> preparedUpdate(final I id, final M model) {

        return withPreparedUpdate(id, model, prepared -> guarded(new WriteAttempt.Update<>(prepared),
            () -> ReactiveInputPortUpdateById.super.updateById(id, prepared)));
    }
}
