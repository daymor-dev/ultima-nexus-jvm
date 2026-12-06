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
 * Reactive output port for the by-id paths of an owned entity, narrowed to the
 * rows the caller may reach.
 *
 * <p>
 * A by-id lookup needs the narrowing as much as a listing does, and arguably more:
 * without it a caller who guesses or is told an identifier reads, edits or deletes
 * a row belonging to somebody else. Completing empty for a row outside the scope
 * is deliberate — it answers exactly as a row that does not exist, so the response
 * does not disclose that the identifier is real.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Playlist> found = reactiveOutputPortFindByIdOwned.findById(scope, id);
 * // empty completion means "not found, or not yours"
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveOutputPortFindById<I, M> {

    /**
     * Retrieves the entity identified by {@code id}, within the caller's scope.
     *
     * @param  scope The rows the caller may reach, resolved by the caller.
     * @param  id    The ID of the {@link Identifiable} to retrieve.
     * @return       A publisher emitting the single found model, or completing
     *               empty when no such row exists within the scope.
     */
    Flow.Publisher<M> findById(OwnershipScope scope, I id);

    /**
     * Finds nothing, because no caller was named.
     *
     * @param  id The ID to retrieve.
     * @return    A publisher completing empty.
     */
    @Override
    default Flow.Publisher<M> findById(final I id) {

        return findById(OwnershipScope.closed(), id);
    }
}
