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

package dev.daymor.ultimanexus.jvm.application.contract.action;

/**
 * Transport-neutral contract for a single business-action use case.
 *
 * <p>
 * {@code Invocable} is the action-side counterpart of the framework's
 * write contracts (such as {@code Creatable}): one use case, one method.
 * A business action a user writes on a domain record — {@code ship},
 * {@code approve}, {@code transfer} — becomes a generated use case that
 * implements this contract. The action is expressed purely as a function
 * from a typed command {@code IN} to a typed result {@code OUT}; it names
 * no transport, so the same use case can be driven by a REST controller,
 * a message listener, or any other input adapter without change.
 * </p>
 *
 * <p>
 * The command {@code IN} carries the action's parameters (and, for an
 * instance action, the identifier of the target entity); the result
 * {@code OUT} is the action's return value in domain terms. An adapter
 * maps the external wire shape to {@code IN} and the {@code OUT} back to
 * the transport's response — the contract itself stays neutral.
 * </p>
 *
 * {@snippet :
 * // A generated "ship" use case for the Order entity.
 * public interface InputPortOrderShip extends Invocable<ShipCommand, Order> {
 *
 *     @Override
 *     Order invoke(ShipCommand command);
 * }
 * }
 *
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces, in domain terms.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface Invocable<IN, OUT> {

    /**
     * Executes the business action for the given command.
     *
     * @param  command The command carrying the action's input.
     * @return         The action's result in domain terms.
     */
    OUT invoke(IN command);
}
