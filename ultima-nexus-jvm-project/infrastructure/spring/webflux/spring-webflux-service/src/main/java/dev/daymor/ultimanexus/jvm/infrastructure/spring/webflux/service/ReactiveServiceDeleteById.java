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

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for deleting an entity by its
 * identifier, extending {@link ReactiveInputPortDeleteById}, running the write in a
 * transaction.
 *
 * <p>
 * {@link #deleteById(Comparable)} runs in a transaction opened inside its own chain through
 * {@link ReactiveServiceTransactional}, so every statement of the delete —
 * the existence check included — joins it and commits or rolls back as one.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceDeleteById<UUID> {
 *
 *     @Override
 *     public ReactiveOutputPortDeleteById<UUID> getReactiveOutputPortDeleteById() {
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
 * @param  <M> The {@link Identifiable} model, which names the entity when the id addresses no row.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortDeleteById
 * @since      0.9.0
 */
public interface ReactiveServiceDeleteById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortDeleteById<I>, ReactiveInputPortExistsById<I>, ReactiveServiceWriteGuarded<I, M>,
    ReactiveServiceTransactional, ReactiveServiceDeleteCascade<I>, ReactiveServiceStoredRow<I, M> {

    /**
     * Returns the model class, which names the entity when the id addresses no row.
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
     * Deletes the entity, failing with a {@code NotFoundException} when the id addresses no row.
     *
     * <p>
     * The output port issues the delete unconditionally, and a delete that matches nothing is not an
     * error to the store — so without the existence check a caller deleting an unknown id would get
     * {@code 204} as if it had worked. The check makes it a {@code 404}, as on the blocking stack.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> deleted = itemService.deleteById(id);
     * }
     *
     * @param  id The id to delete.
     * @return    Completion, or an error when the id addresses no row.
     */
    @Override
    default Flow.Publisher<Void> deleteById(final I id) {

        return transactional(ReactiveNotFoundGuard.whenPresent(this, getModelClass(), id, () -> guardedDelete(id)));
    }

    /**
     * Deletes the entity only while the caller's precondition holds for the row as stored.
     *
     * <p>
     * The stored row is loaded and checked in the same transaction as the delete, so an {@code If-Match} or
     * {@code If-Unmodified-Since} (RFC 9110 section 13.1) cannot pass against a row another request has just changed.
     * An id addressing no row signals {@code NotFoundException}; a rejected precondition signals
     * {@code PreconditionFailedException} and deletes nothing.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> deleted = itemService.deleteById(scope, id, snapshot -> snapshot.version() == 3L);
     * }
     *
     * @param  scope        The caller's scope, unused: the entity declares no ownership.
     * @param  id           The id to delete.
     * @param  precondition The guard evaluated against the stored row's snapshot.
     * @return              Completion, or an error signal.
     */
    @Override
    default Flow.Publisher<Void> deleteById(
        final OwnershipScope scope, final I id, final Predicate<VersionSnapshot> precondition) {

        // The delete is the service's own deleteById, not a private copy of it, so whatever decorates that method (an
        // event published after the delete, say) decorates the conditional delete too.
        return transactional(
            ReactorFlow.toFlow(storedRow(id, precondition).flatMapMany(row -> ReactorFlow.toFlux(deleteById(id)))));
    }

    private Flow.Publisher<Void> guardedDelete(final I id) {

        return guarded(new WriteAttempt.Delete<>(id),
            () -> cascadeDelete(id, () -> ReactiveInputPortDeleteById.super.deleteById(id)));
    }
}
