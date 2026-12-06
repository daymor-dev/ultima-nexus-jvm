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

import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral reactive input port for an instance business-action use
 * case.
 *
 * <p>
 * The reactive peer of the blocking action input port: it frames the action
 * as a non-blocking call from a typed command to a {@link Flow.Publisher} of
 * the typed result, and supplies the reactive output ports a generated
 * implementation composes its pipeline from — the port that loads the target
 * entity and the port that persists a mutated result.
 * </p>
 *
 * <p>
 * The base names <strong>no transport</strong> and carries no reactive-library
 * type — its contract is the JDK-native {@link Flow.Publisher}. A generated
 * implementation builds the load → guard → mutate → save pipeline over the
 * reactive ports, so the same action is driven by a reactive REST controller
 * and by a reactive message listener with no change to the port.
 * </p>
 *
 * {@snippet :
 * // A generated reactive self-mutation action: Order.ship(String trackingNumber)
 * public interface ReactiveInputPortOrderShip extends ReactiveInputPortAction<UUID, Order, ShipCommand, Order> {
 *     // the generated bean implements invoke(...) with a reactive pipeline
 *     // over getReactiveOutputPortFindById() and getReactiveOutputPortSave()
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} domain model the action operates on.
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces, in domain terms.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveInputPortAction<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, IN,
    OUT> {

    /**
     * Gets the reactive output port used to load the action's target entity.
     *
     * @return The reactive find-by-id output port.
     */
    ReactiveOutputPortFindById<I, M> getReactiveOutputPortFindById();

    /**
     * Gets the reactive output port used to persist a mutated result.
     *
     * @return The reactive save output port.
     */
    ReactiveOutputPortSave<M> getReactiveOutputPortSave();

    /**
     * Invokes the action reactively, emitting the single result once the
     * pipeline completes.
     *
     * @param  command The command carrying the action's input.
     * @return         A publisher emitting the single action result.
     */
    Flow.Publisher<OUT> invoke(IN command);
}
