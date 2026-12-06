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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral reactive input port for a bulk business-action use case.
 *
 * <p>
 * The reactive peer of the blocking bulk action port: the action applies to
 * every row the command's filter selects. The port exposes the output port
 * that finds the matching rows and the one that writes each back, plus the
 * filter and the per-row mutation, and the generated implementation runs them
 * in one transaction bounded by the affected-row cap. The contract is the
 * JDK-native {@link Flow.Publisher}.
 * </p>
 *
 * {@snippet :
 * // A generated reactive bulk action: Session.expire() over every matching session
 * public interface ReactiveInputPortSessionExpire extends ReactiveInputPortBulkAction<UUID, Session, ExpireCommand> {
 *     // the generated bean implements invoke(...) over the two output ports
 * }
 * }
 *
 * @param  <I>  The ID of type Comparable and Serializable.
 * @param  <M>  The {@link Identifiable} domain model the action operates on.
 * @param  <IN> The command type carrying the action's filter and input.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public interface ReactiveInputPortBulkAction<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    IN> {

    /**
     * Gets the reactive output port used to find the rows the action applies to.
     *
     * @return The reactive filtered find-all output port.
     */
    ReactiveOutputPortFindAllFiltered<I, M> getReactiveOutputPortFindAllFiltered();

    /**
     * Gets the reactive output port used to write each mutated row back.
     *
     * @return The reactive update-by-id output port.
     */
    ReactiveOutputPortUpdateById<I, M> getReactiveOutputPortUpdateById();

    /**
     * Returns the filter selecting the rows the command applies to.
     *
     * @param  command The command.
     * @return         The filter.
     */
    FilterRequest filterOf(IN command);

    /**
     * Returns the most rows one invocation may write.
     *
     * @return The affected-row cap.
     */
    int maxAffectedRows();

    /**
     * Applies the action to one row.
     *
     * @param  entity  The matched row.
     * @param  command The command carrying the action's input.
     * @return         The row to write back.
     */
    M applyTo(M entity, IN command);

    /**
     * Invokes the action reactively, emitting the number of rows it wrote once
     * they are all persisted. A match above {@link #maxAffectedRows()} writes
     * nothing and fails the publisher.
     *
     * @param  command The command carrying the filter and the action's input.
     * @return         A publisher of the single result.
     */
    Flow.Publisher<BulkResult<M>> invoke(IN command);
}
