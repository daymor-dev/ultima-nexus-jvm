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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortWriteByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the by-id writes of an owned entity, taking the caller's scope
 * as an argument.
 *
 * <p>
 * The write half matters at least as much as the read half, and is easier to leave open.
 * An update addressed purely by identifier lets a caller who has seen an id once overwrite
 * a row that is not theirs — a hole that existed here until the scope reached the
 * {@code UPDATE} itself, rather than only the {@code SELECT} in front of it.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> saved = port.updateById(scope, id, model);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindByIdOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortWriteByIdOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveInputPortUpdateById<I, M>, ReactiveInputPortDeleteById<I>, ReactiveInputPortExistsById<I> {

    /**
     * Gets the scope-taking by-id write port.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortWriteByIdOwned<I, M> getReactiveOutputPortWriteByIdOwned();

    /**
     * Satisfies the unowned update contract with the same port.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortUpdateById<I, M> getReactiveOutputPortUpdateById() {

        return getReactiveOutputPortWriteByIdOwned();
    }

    /**
     * Satisfies the unowned delete contract with the same port.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortDeleteById<I> getReactiveOutputPortDeleteById() {

        return getReactiveOutputPortWriteByIdOwned();
    }

    /**
     * Satisfies the unowned exists contract with the same port.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortExistsById<I> getReactiveOutputPortExistsById() {

        return getReactiveOutputPortWriteByIdOwned();
    }

    /**
     * Replaces the row when the caller may change it.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to replace.
     * @param  model The new state.
     * @return       A publisher emitting the saved model, or completing empty.
     */
    @Override
    default Flow.Publisher<M> updateById(final OwnershipScope scope, final I id, final M model) {

        return getReactiveOutputPortWriteByIdOwned().updateById(scope.writable(), id, model);
    }

    /**
     * Deletes the row when the caller may change it.
     *
     * @param  scope The caller's resolved scope.
     * @param  id    The ID of the {@link Identifiable} to delete.
     * @return       A publisher completing when the delete has been applied.
     */
    @Override
    default Flow.Publisher<Void> deleteById(final OwnershipScope scope, final I id) {

        return getReactiveOutputPortWriteByIdOwned().deleteById(scope.writable(), id);
    }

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
}
