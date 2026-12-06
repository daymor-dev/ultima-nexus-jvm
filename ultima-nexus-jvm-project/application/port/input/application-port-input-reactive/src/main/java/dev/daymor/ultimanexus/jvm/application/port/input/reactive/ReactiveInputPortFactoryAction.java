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

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral reactive input port for a static-factory business-action
 * use case.
 *
 * <p>
 * The reactive peer of the blocking factory action port: the action needs no
 * existing entity, builds a new one from the command and persists it, so the
 * only collaborator it exposes is the port that saves the created entity. The
 * contract is the JDK-native {@link Flow.Publisher}.
 * </p>
 *
 * {@snippet :
 * // A generated reactive factory action: Order.fromQuote(String quoteId)
 * public interface ReactiveInputPortOrderFromQuote
 *     extends ReactiveInputPortFactoryAction<Order, FromQuoteCommand, Order> {
 *     // the generated bean implements invoke(...) over getReactiveOutputPortSave()
 * }
 * }
 *
 * @param  <M>   The {@link Identifiable} domain model the action creates.
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces, in domain terms.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveInputPortFactoryAction<M extends Identifiable<?>, IN, OUT> {

    /**
     * Gets the reactive output port used to persist the created entity.
     *
     * @return The reactive save output port.
     */
    ReactiveOutputPortSave<M> getReactiveOutputPortSave();

    /**
     * Invokes the action reactively, emitting the created entity once it is
     * persisted.
     *
     * @param  command The command carrying the action's input.
     * @return         A publisher of the result.
     */
    Flow.Publisher<OUT> invoke(IN command);
}
