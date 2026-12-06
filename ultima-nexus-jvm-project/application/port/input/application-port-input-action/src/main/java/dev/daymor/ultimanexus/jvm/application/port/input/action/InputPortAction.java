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

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral input port for an instance business-action use case.
 *
 * <p>
 * {@code InputPortAction} is the use-case base a generated per-action
 * input port (for example {@code InputPortOrderShip}) extends. It frames
 * the action as an {@link Invocable} from a typed command to a typed
 * result and supplies the building blocks every instance action needs:
 * the output ports that load the target entity and persist a mutated
 * result, plus a {@link #loadEntity(Comparable)} helper that raises a
 * {@link NotFoundException} for an unknown identifier.
 * </p>
 *
 * <p>
 * The base names <strong>no transport</strong>. The generated port
 * implements {@link #invoke(Object)} with the orchestration appropriate
 * to the action's shape — load then call the user's method then save for
 * a self-mutation, load then call for a read-only computation — calling
 * the user-written domain method as the pure business step. Because the
 * use case is expressed only through this neutral port, the same action
 * is driven by a REST controller today and by a message listener or HTTP
 * client adapter when those transports are wired, with no change to the
 * port.
 * </p>
 *
 * {@snippet :
 * // A generated self-mutation action: Order.ship(String trackingNumber)
 * public interface InputPortOrderShip extends InputPortAction<UUID, Order, ShipCommand, Order> {
 *
 *     @Override
 *     default Order invoke(ShipCommand command) {
 *
 *         Order entity = loadEntity(command.id());
 *         Order result = entity.ship(command.trackingNumber()); // the user's pure method
 *         return getOutputPortSave().save(result);
 *     }
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} domain model the action operates on.
 * @param  <IN>  The command type carrying the action's input.
 * @param  <OUT> The result type the action produces, in domain terms.
 * @author       Malcolm Rozé
 * @see          Invocable
 * @since        0.9.0
 */
public interface InputPortAction<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, IN, OUT>
    extends Invocable<IN, OUT> {

    /**
     * Gets the output port used to load the action's target entity.
     *
     * @return The find-by-id output port.
     */
    OutputPortFindById<I, M> getOutputPortFindById();

    /**
     * Gets the output port used to persist a mutated result.
     *
     * <p>
     * Read-only actions never call this; a generated self-mutation
     * action calls it once with the value the user's method returned.
     * </p>
     *
     * @return The save output port.
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Gets the domain model class, used to build a descriptive
     * {@link NotFoundException} when the target entity is absent.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Loads the action's target entity, raising a
     * {@link NotFoundException} when no entity carries the identifier.
     *
     * @param  id                The identifier of the target entity.
     * @return                   The loaded entity.
     * @throws NotFoundException When no entity carries the identifier.
     */
    default M loadEntity(final I id) {

        return getOutputPortFindById().findById(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));
    }
}
