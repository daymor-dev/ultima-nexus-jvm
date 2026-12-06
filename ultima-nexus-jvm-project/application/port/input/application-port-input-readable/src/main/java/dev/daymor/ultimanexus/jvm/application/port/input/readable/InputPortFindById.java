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

package dev.daymor.ultimanexus.jvm.application.port.input.readable;

import java.io.Serializable;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.Readable;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for finding an entity by its identifier.
 *
 * <p>
 * {@code InputPortFindById} provides a default implementation of
 * the {@link Readable} contract that delegates to an
 * {@link OutputPortFindById} and throws a
 * {@link NotFoundException} when the entity does not exist.
 * Application services only need to supply the output port and the
 * model class; the lookup-or-throw logic is handled automatically.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class MyService implements InputPortFindById<UUID, Item> {
 *
 *     private final MyOutputPort outputPort;
 *
 *     @Override
 *     public OutputPortFindById<UUID, Item> getOutputPortFindById() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public Class<Item> getModelClass() {
 *
 *         return Item.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        Readable
 * @since      0.9.0
 */
public interface InputPortFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends Readable<I, M> {

    /**
     * Gets the output port for finding an object by its ID.
     *
     * @return The output port.
     */
    OutputPortFindById<I, M> getOutputPortFindById();

    /**
     * Gets the model class.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Returns the output port used to load the freshness coordinates
     * ({@code @Version} / last-modified) of the resource for RFC 7232
     * conditional reads. Returns {@code null} by default — services
     * for entities without conditional-request validators do not load
     * a snapshot.
     *
     * @return The version-snapshot output port, or {@code null} when
     *         conditional reads are not supported.
     */
    @Nullable
    default OutputPortLoadVersionSnapshot<I> getOutputPortLoadVersionSnapshot() {

        return null;
    }

    /**
     * Retrieves an {@link Identifiable} with the specified ID.
     *
     * @param  id                The ID of the {@link Identifiable} to
     *                           retrieve.
     * @return                   The retrieved {@link Identifiable}.
     * @throws NotFoundException If no {@link Identifiable} with the
     *                           specified ID exists in the data storage.
     */
    @Override
    default M findById(final I id) {

        return getOutputPortFindById().findById(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));
    }

    /**
     * Retrieves an {@link Identifiable} together with the freshness
     * coordinates captured in the same lookup, so a controller can set
     * proactive {@code ETag} / {@code Last-Modified} response headers
     * from a body that omits those persistence-side columns. Delegates
     * to {@link OutputPortFindById#findByIdVersioned(Comparable)}.
     *
     * @param  id                The ID of the {@link Identifiable} to
     *                           retrieve.
     * @return                   The retrieved model paired with its
     *                           freshness snapshot.
     * @throws NotFoundException If no {@link Identifiable} with the
     *                           specified ID exists in the data storage.
     */
    default VersionedResult<M> findByIdVersioned(final I id) {

        return getOutputPortFindById().findByIdVersioned(id)
            .orElseThrow(() -> new NotFoundException(getModelClass(), id));
    }
}
