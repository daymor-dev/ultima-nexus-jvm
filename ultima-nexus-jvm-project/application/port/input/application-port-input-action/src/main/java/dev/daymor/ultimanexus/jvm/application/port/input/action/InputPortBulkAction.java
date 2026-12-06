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
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.action.Invocable;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Transport-neutral input port for a <em>bulk-mutation</em> business
 * action — a self-mutation applied across the set of entities matching a
 * request filter.
 *
 * <p>
 * A bulk action runs a user's self-mutation method over every entity the
 * filter selects. This base frames it as an {@link Invocable} from a typed
 * command (carrying the {@link FilterRequest} and the action parameters)
 * to a {@link BulkResult}, and supplies the iterative orchestration: it
 * loads the matching rows — refusing with a
 * {@link BulkSafetyViolationException} when they exceed {@link #maxAffectedRows()}, since a
 * silently truncated run is worse than a refused one — hands each
 * entity to {@link #applyTo(Identifiable, Object)} — which the generated
 * port implements by calling the user's method and merging its result back
 * onto the managed entity — persists every mutated row through
 * {@link #getOutputPortSave()}, and reports the affected-row count. The
 * iterative strategy is correct for any action; a generated port may
 * instead override {@link #invoke(Object)} with a set-based statement when
 * the action is a uniform column assignment.
 * </p>
 *
 * {@snippet :
 * // A generated bulk action: Order.cancel() over ?status.eq=PENDING
 * public interface InputPortOrderCancel extends InputPortBulkAction<UUID, Order, CancelCommand> {
 *
 *     @Override
 *     default Order applyTo(Order entity, CancelCommand command) {
 *
 *         return entity.cancel(); // the user's pure method, merged back by the generated port
 *     }
 * }
 * }
 *
 * @param  <I>  The ID of type Comparable and Serializable.
 * @param  <M>  The {@link Identifiable} domain model the action mutates.
 * @param  <IN> The command type carrying the filter and the action input.
 * @author      Malcolm Rozé
 * @see         Invocable
 * @see         InputPortAction
 * @since       0.9.0
 */
public interface InputPortBulkAction<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, IN>
    extends Invocable<IN, BulkResult<M>> {

    /**
     * Gets the output port used to load the entities the filter matches.
     *
     * @return The find-all-filtered output port.
     */
    OutputPortFindAllFiltered<I, M> getOutputPortFindAllFiltered();

    /**
     * Gets the output port used to persist a mutated entity.
     *
     * @return The save output port.
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Returns the request filter selecting the entities to mutate.
     *
     * @param  command The action command.
     * @return         The filter; never {@code null}.
     */
    FilterRequest filterOf(IN command);

    /**
     * Returns the maximum number of rows a single bulk action may mutate,
     * a safety bound against an unbounded filter.
     *
     * @return The affected-row cap.
     */
    int maxAffectedRows();

    /**
     * Applies the user's action method to one loaded entity and returns
     * the mutated entity to persist.
     *
     * @param  entity  The loaded entity.
     * @param  command The action command carrying the parameters.
     * @return         The mutated entity to save.
     */
    M applyTo(M entity, IN command);

    /**
     * Loads the filtered set (capped), applies the action to each entity,
     * and persists the mutated rows, returning the affected-row count.
     *
     * @param  command The action command.
     * @return         The bulk result with the affected-row count.
     */
    @Override
    default BulkResult<M> invoke(final IN command) {

        final int cap = maxAffectedRows();
        // One row past the cap tells "exactly at the cap" from "more than the cap" without counting.
        final FindAllQuery<M> query = FindAllQuery.of(PageRequest.ofSize(Math.incrementExact(cap)), Order.unsorted());
        final List<M> matched = getOutputPortFindAllFiltered().findAll(filterOf(command), query).content();

        if (matched.size() > cap) {

            throw new BulkSafetyViolationException("The filter matches more than the "
                + cap
                + " rows one action may write; narrow the filter so a partial run cannot go unnoticed.");
        }

        for (final M entity: matched) {

            getOutputPortSave().save(applyTo(entity, command));
        }
        return BulkResult.filtered(matched.size());
    }
}
