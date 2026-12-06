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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for the by-id writes of an owned entity, narrowed to the
 * rows the caller may change.
 *
 * <p>
 * Narrowing a write matters more than narrowing a read: an unscoped update or
 * delete lets a caller who holds an identifier modify a row belonging to somebody
 * else. The scope is the same value the read ports take, and it carries
 * {@code mayWriteShared} precisely because reading a shared row and editing one are
 * different permissions — an entity may publish a common set every caller reads
 * while only an administrator curates it.
 * </p>
 *
 * <p>
 * A write outside the scope affects no row and completes empty, which the calling
 * input port turns into the same "not found" it would raise for an absent id. That
 * is deliberate: answering {@code 403} instead would confirm the row exists.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Playlist> updated = reactiveOutputPortWriteByIdOwned.updateById(scope, id, playlist);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortWriteByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveOutputPortUpdateById<I, M>, ReactiveOutputPortDeleteById<I>, ReactiveOutputPortExistsById<I> {

    /**
     * Replaces the entity identified by {@code id}, within the caller's scope.
     *
     * @param  scope The rows the caller may change, resolved by the caller.
     * @param  id    The ID of the {@link Identifiable} to replace.
     * @param  model The new state.
     * @return       A publisher emitting the saved model, or completing empty when
     *               no such row exists within the scope.
     */
    Flow.Publisher<M> updateById(OwnershipScope scope, I id, M model);

    /**
     * Writes nothing, because no caller was named.
     *
     * @param  id    The ID to replace.
     * @param  model The new state.
     * @return       A publisher completing empty.
     */
    @Override
    default Flow.Publisher<M> updateById(final I id, final M model) {

        return updateById(OwnershipScope.closed(), id, model);
    }

    /**
     * Deletes the entity identified by {@code id}, within the caller's scope.
     *
     * @param  scope The rows the caller may change, resolved by the caller.
     * @param  id    The ID of the {@link Identifiable} to delete.
     * @return       A publisher completing when the delete has been applied,
     *               having affected no row when none is within the scope.
     */
    Flow.Publisher<Void> deleteById(OwnershipScope scope, I id);

    /**
     * Deletes nothing, because no caller was named.
     *
     * @param  id The ID to delete.
     * @return    A publisher completing having affected no row.
     */
    @Override
    default Flow.Publisher<Void> deleteById(final I id) {

        return deleteById(OwnershipScope.closed(), id);
    }

    /**
     * Reports whether a row with that id exists within the caller's scope.
     *
     * @param  scope The rows the caller may reach, resolved by the caller.
     * @param  id    The ID to test.
     * @return       A publisher emitting {@code true} only when the row exists and
     *               is within the scope.
     */
    Flow.Publisher<Boolean> existsById(OwnershipScope scope, I id);

    /**
     * Reports nothing exists, because no caller was named.
     *
     * @param  id The ID to test.
     * @return    A publisher emitting {@code false}.
     */
    @Override
    default Flow.Publisher<Boolean> existsById(final I id) {

        return existsById(OwnershipScope.closed(), id);
    }
}
