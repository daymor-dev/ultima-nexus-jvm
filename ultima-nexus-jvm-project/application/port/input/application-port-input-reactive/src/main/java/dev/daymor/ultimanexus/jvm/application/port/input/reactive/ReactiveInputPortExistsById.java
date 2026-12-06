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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;

/**
 * Reactive input port for testing an entity's existence by its identifier
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking exists-by-id input port: it returns a
 * {@link Flow.Publisher} emitting a single {@link Boolean} and delegates to
 * the reactive exists-by-id output port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> exists = reactiveInputPortExistsById.existsById(id);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortExistsById<I extends Comparable<? super I> & Serializable> {

    /**
     * Gets the reactive output port for testing existence by ID.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortExistsById<I> getReactiveOutputPortExistsById();

    /**
     * Tests whether an entity with the given id exists reactively.
     *
     * @param  id The id to test.
     * @return    A publisher emitting the single existence result.
     */
    default Flow.Publisher<Boolean> existsById(final I id) {

        return getReactiveOutputPortExistsById().existsById(id);
    }

    /**
     * Reports whether a row with that id exists, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope The caller's resolved scope, unused here.
     * @param  id    The id to test.
     * @return       A publisher emitting whether the row exists.
     */
    default Flow.Publisher<Boolean> existsById(final OwnershipScope scope, final I id) {

        return existsById(id);
    }
}
