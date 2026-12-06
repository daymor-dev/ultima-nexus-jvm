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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceOwnedWrites;

/**
 * Decides, for a bulk write on an entity declaring row ownership, whether the
 * caller may change each row the request addresses.
 *
 * <p>
 * The single-row writes are narrowed where the row is addressed: a row outside
 * the caller's writable scope is absent to them, so the update, patch or delete
 * answers {@code 404} exactly as for an identifier that never existed. A bulk
 * request addresses many rows at once, and under a per-item transaction strategy
 * each row commits on its own — so a refusal found at the third item would leave
 * the first two applied. The owned bulk services therefore ask the same question
 * of every addressed row <em>before</em> the first write, through
 * {@link BulkTransactionExecutor#verify(Runnable)}, and reject the whole request
 * when any answer is no.
 * </p>
 *
 * <p>
 * A row is writable when it is in the caller's read scope and
 * {@link ServiceOwnedWrites#writable(Object)} accepts it: the caller's own rows,
 * and the shared ones only for a caller who may write those — or, for an entity
 * owned through a parent, the rows whose parent the caller may write.
 * A row the caller cannot read is reported exactly as a row the caller may read
 * but not change, so the refusal never tells the two apart.
 * </p>
 *
 * {@snippet :
 *
 * getBulkTransactionExecutor().verify(() -> ids.forEach(this::requireWritable));
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceOwnedWrites
 * @since      0.9.0
 */
public interface ServiceOwnedBulkWrites<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceOwnedWrites<M> {

    /**
     * Returns the output port used to load each addressed row within the
     * caller's read scope.
     *
     * @return the find port; never {@code null}.
     */
    OutputPortFindById<I, M> getOutputPortFindById();

    /**
     * Loads the row the caller may change under that identifier.
     *
     * <p>
     * A {@code null} scope means the entity declares no ownership at runtime, a
     * wiring state rather than a permission: the row is then returned whenever it
     * exists.
     * </p>
     *
     * @param  id                the addressed row's identifier.
     * @return                   the row, as the caller may read it.
     * @throws NotFoundException when no row the caller may change carries that
     *                           identifier.
     */
    default M writableTarget(final I id) {

        return getOutputPortFindById().findById(id)
            .filter(this::writable)
            .orElseThrow(() -> new NotFoundException(getModelName(), id));
    }

    /**
     * Refuses an identifier naming no row the caller may change.
     *
     * @param  id                the addressed row's identifier.
     * @throws NotFoundException when no row the caller may change carries that
     *                           identifier.
     */
    default void requireWritable(final I id) {

        if (getOutputPortFindById().findById(id).filter(this::writable).isEmpty()) {

            throw new NotFoundException(getModelName(), id);
        }
    }

    /**
     * Refuses a create naming the identifier of a row the caller may read but not
     * change.
     *
     * <p>
     * A create carrying an identifier is stored over the row holding it, so an
     * identifier naming a shared row a reader may not change would otherwise be
     * refused only when its item is written. An identifier naming no row the
     * caller can read passes here: the store still refuses it, when its item is
     * written, if it names another subject's row.
     * </p>
     *
     * @param  model             the item as the request supplied it.
     * @throws NotFoundException when the item names a row the caller may read but
     *                           not change.
     */
    default void requireWritableWhenPresent(final M model) {

        final I id = model.getId();

        if (id != null && getOutputPortFindById().findById(id).filter(row -> !writable(row)).isPresent()) {

            throw new NotFoundException(getModelName(), id);
        }
    }
}
