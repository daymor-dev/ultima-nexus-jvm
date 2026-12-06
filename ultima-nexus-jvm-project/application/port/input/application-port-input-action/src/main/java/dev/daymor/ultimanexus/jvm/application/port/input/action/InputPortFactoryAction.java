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

package dev.daymor.ultimanexus.jvm.application.port.input.action;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral input port for a <em>static-factory</em> business
 * action — one that builds and persists a new entity with no target to
 * load.
 *
 * <p>
 * A static factory ({@code static Order createDraft(String reference)})
 * has no instance to operate on, so this base, unlike
 * {@link InputPortAction}, requires only the save seam — there is no
 * find-by-id port and no {@code loadEntity}. The generated port
 * implements {@link #invoke(Object)} by calling the user's static method
 * and persisting the returned value through {@link #getOutputPortSave()}.
 * It names no transport, so the same factory action is driven by a REST
 * collection endpoint today and by a message listener or HTTP client
 * adapter when those transports are wired.
 * </p>
 *
 * {@snippet :
 * // A generated static-factory action: Order.createDraft(String reference)
 * public interface InputPortOrderCreateDraft extends InputPortFactoryAction<Order, CreateDraftCommand, Order> {
 *
 *     @Override
 *     default Order invoke(CreateDraftCommand command) {
 *
 *         Order created = Order.createDraft(command.reference()); // the user's static method
 *         return getOutputPortSave().save(created);
 *     }
 * }
 * }
 *
 * @param  <M>   The {@link Identifiable} domain model the factory produces.
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces, in domain terms.
 * @author       Malcolm Rozé
 * @see          Invocable
 * @see          InputPortAction
 * @since        0.9.0
 */
public interface InputPortFactoryAction<M extends Identifiable<?>, IN, OUT> extends Invocable<IN, OUT> {

    /**
     * Gets the output port used to persist the produced entity.
     *
     * @return The save output port.
     */
    OutputPortSave<M> getOutputPortSave();
}
