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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortDeleteById;

/**
 * Reactive input port for deleting an entity by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking delete-by-id input port: it returns a
 * completion-only {@link Flow.Publisher} of {@link Void} and delegates to
 * the reactive delete-by-id output port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = reactiveInputPortDeleteById.deleteById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortDeleteById<I extends Comparable<? super I> & Serializable> {

    /**
     * Gets the reactive output port for deleting an object by its ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortDeleteById<I> getReactiveOutputPortDeleteById();

    /**
     * Deletes the entity identified by {@code id} reactively.
     *
     * @param  id The id of the entity to delete.
     * @return    A completion-only publisher that completes once the delete
     *            finishes.
     */
    default Flow.Publisher<Void> deleteById(final I id) {

        return getReactiveOutputPortDeleteById().deleteById(id);
    }

    /**
     * Deletes the row, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope The caller's resolved scope, unused here.
     * @param  id    The id of the entity to delete.
     * @return       A publisher completing when the delete has been applied.
     */
    default Flow.Publisher<Void> deleteById(final OwnershipScope scope, final I id) {

        return deleteById(id);
    }

    /**
     * Deletes the row only while a conditional-request precondition holds for the row as stored.
     *
     * <p>
     * The reactive peer of the blocking delete with a precondition: the stored row's freshness coordinates (version,
     * last-modified instant) are tested by {@code precondition} (RFC 9110 section 13.1), an id that addresses no row
     * signals {@code NotFoundException}, and a rejection is signalled as a {@code PreconditionFailedException} so the
     * transport renders {@code 412}. The default refuses with {@link PreconditionNotSupportedException} (HTTP 501): a
     * port that cannot read the stored row must neither quietly ignore a precondition the caller asked for nor fail
     * with an internal error. The reactive services override it.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> deleted = port.deleteById(scope, id, snapshot -> snapshot.version() == 3L);
     * }
     *
     * @param  scope                             The caller's resolved scope.
     * @param  id                                The id of the entity to delete.
     * @param  precondition                      The guard evaluated against the stored row's snapshot.
     * @return                                   A publisher completing when the delete has been applied, or an error
     *                                           signal.
     * @throws PreconditionNotSupportedException always, in this default: the port has no read side.
     */
    default Flow.Publisher<Void> deleteById(
        final OwnershipScope scope, final I id, final Predicate<VersionSnapshot> precondition) {

        throw new PreconditionNotSupportedException("this resource");
    }
}
