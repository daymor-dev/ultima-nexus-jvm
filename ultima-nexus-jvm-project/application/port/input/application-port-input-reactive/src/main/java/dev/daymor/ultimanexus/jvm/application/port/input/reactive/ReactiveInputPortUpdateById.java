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
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for replacing an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking update-by-id input port: it returns a
 * {@link Flow.Publisher} emitting the single updated model and delegates to
 * the reactive update-by-id output port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> updated = reactiveInputPortUpdateById.updateById(id, item);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortUpdateById<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Gets the reactive output port for updating an object by its ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortUpdateById<I, M> getReactiveOutputPortUpdateById();

    /**
     * Replaces the entity identified by {@code id} reactively.
     *
     * @param  id    The id of the entity to replace.
     * @param  model The replacement model.
     * @return       A publisher emitting the single updated model.
     */
    default Flow.Publisher<M> updateById(final I id, final M model) {

        return getReactiveOutputPortUpdateById().updateById(id, model);
    }

    /**
     * Replaces the row, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope The caller's resolved scope, unused here.
     * @param  id    The id of the entity to replace.
     * @param  model The new state.
     * @return       A publisher emitting the saved model.
     */
    default Flow.Publisher<M> updateById(final OwnershipScope scope, final I id, final M model) {

        return updateById(id, model);
    }

    /**
     * Replaces the row only while a conditional-request precondition holds for the row as stored.
     *
     * <p>
     * The reactive peer of the blocking update with a precondition: the stored row's freshness coordinates (version,
     * last-modified instant) are tested by {@code precondition}, and a rejection is signalled as a
     * {@code PreconditionFailedException} on the returned publisher so the transport renders {@code 412}. The
     * default refuses with {@link PreconditionNotSupportedException} (HTTP 501): a port that cannot read the stored row
     * must neither quietly ignore a precondition the caller asked for nor fail with an internal error. The reactive
     * services override it.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Item> updated = port.updateById(scope, id, item, snapshot -> snapshot.version() == 3L);
     * }
     *
     * @param  scope                             The caller's resolved scope.
     * @param  id                                The id of the entity to replace.
     * @param  model                             The new state.
     * @param  precondition                      The guard evaluated against the stored row's snapshot.
     * @return                                   A publisher emitting the saved model, or an error signal.
     * @throws PreconditionNotSupportedException always, in this default: the port has no read side.
     */
    default Flow.Publisher<M> updateById(
        final OwnershipScope scope, final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        throw new PreconditionNotSupportedException("this resource");
    }
}
