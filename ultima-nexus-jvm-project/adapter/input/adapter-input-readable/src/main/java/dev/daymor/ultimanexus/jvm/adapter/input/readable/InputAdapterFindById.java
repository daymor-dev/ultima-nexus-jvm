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

package dev.daymor.ultimanexus.jvm.adapter.input.readable;

import java.io.Serializable;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving an entity by its identifier.
 *
 * <p>
 * {@code InputAdapterFindById} bridges the external interface
 * (for example, a REST controller) to the
 * {@link InputPortFindById} input port. It uses
 * {@link Adaptable} pipelines to convert the incoming identifier
 * and the outgoing model, enabling type-safe composition between
 * the web layer and the application layer.
 * </p>
 *
 * {@snippet :
 * public class MyController implements InputAdapterFindById<String, UUID, Item, Dto> {
 *
 *     @Override
 *     public Adaptable<String, UUID, Dto> findByIdInputAdapters() {
 *
 *         return Adaptable.from(UUID::fromString);
 *     }
 *
 *     @Override
 *     public Adaptable<Item, Dto, Dto> findByIdOutputAdapters() {
 *
 *         return Adaptable.from(mapper::toDto);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The output type.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface InputAdapterFindById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Gets the input port for finding an object by its ID.
     *
     * @return The input port.
     */
    InputPortFindById<I_ADAPTED, M> getInputPortFindById();

    /**
     * Gets the model by ID.
     *
     * @param  id The ID of the model to retrieve.
     * @return    The model.
     */
    default M findModelById(final I_ADAPTED id) {

        return getInputPortFindById().findById(id);
    }

    /**
     * Gets the input adapters to adapt the ID before querying the model.
     *
     * @return The input adapters.
     */
    Adaptable<I, I_ADAPTED, OUT> findByIdInputAdapters();

    /**
     * Gets the output adapters to adapt the model after querying the
     * model.
     *
     * @return The output adapters.
     */
    Adaptable<M, OUT, OUT> findByIdOutputAdapters();

    /**
     * Retrieves an object with the specified ID.
     *
     * @param  id The ID of the object to retrieve.
     * @return    An output.
     */
    default OUT findById(final I id) {

        return Adaptable.adaptProcess(id, findByIdInputAdapters(), findByIdOutputAdapters(), this::findModelById);
    }

    /**
     * Returns the output port used to load the freshness coordinates
     * ({@code @Version} / last-modified) of the persisted resource
     * for RFC 7232 conditional reads. Returns {@code null} by default
     * — controllers for entities without conditional-request
     * validators do not load a snapshot and emit the full response
     * directly.
     *
     * @return The version-snapshot output port, or {@code null} when
     *         conditional reads are not supported.
     */
    @Nullable
    default OutputPortLoadVersionSnapshot<I_ADAPTED> getOutputPortLoadVersionSnapshot() {

        return null;
    }

    /**
     * Adapts the inbound ID and loads the persisted resource's
     * freshness coordinates ({@code @Version} / last-modified) without
     * fetching or wrapping the full model. Used by MVC controllers
     * that evaluate RFC 7232 conditional preconditions before deciding
     * whether to emit a full 200 response or a 304 Not Modified
     * short-circuit. The version and timestamp are read at the
     * persistence boundary (from the entity), so the application-layer
     * model never has to expose them.
     *
     * @param  id The ID of the resource.
     * @return    The resource's {@link VersionSnapshot}, or
     *            {@code null} if the input adapter short-circuits
     *            (returns a stopped result), no snapshot port is
     *            configured, or no resource has the given ID.
     */
    @Nullable
    default VersionSnapshot loadVersionSnapshot(final I id) {

        final OutputPortLoadVersionSnapshot<I_ADAPTED> snapshotPort = getOutputPortLoadVersionSnapshot();

        if (snapshotPort == null) {

            return null;
        }
        return findByIdInputAdapters().adapt(id)
            .fold(adaptedId -> snapshotPort.loadVersionSnapshot(adaptedId).orElse(null), ignored -> null);
    }
}
