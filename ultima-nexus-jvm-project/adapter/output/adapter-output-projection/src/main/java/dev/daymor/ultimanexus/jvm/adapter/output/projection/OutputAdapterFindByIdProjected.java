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

package dev.daymor.ultimanexus.jvm.adapter.output.projection;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for loading a single projected view of an entity
 * by its identifier from the persistence layer.
 *
 * <p>
 * {@code OutputAdapterFindByIdProjected} implements
 * {@link OutputPortFindByIdProjected} and delegates straight to a
 * data-source-specific lookup via {@link #findSourceProjection(Comparable)}.
 * Unlike the full-entity output adapters there is no
 * {@code Adaptable} pipeline and no source-to-model mapping — a
 * {@link Projection} record is the query's result shape as well
 * as the wire shape, so the adapter is the seam where future
 * cross-cutting concerns (field-level masking, audit) can hook in
 * while keeping the persistence backend out of the application
 * and adapter layers.
 * </p>
 *
 * {@snippet :
 * public class MyProjectedAdapter implements OutputAdapterFindByIdProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     public Optional<CompanySummary> findSourceProjection(UUID id) {
 *
 *         return repository.findByIdProjected(id);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindByIdProjected
 * @since      0.9.0
 */
public interface OutputAdapterFindByIdProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends OutputPortFindByIdProjected<I, M, P> {

    /**
     * Retrieves the projected view of the entity with the given
     * identifier from the data source.
     *
     * @param  id The identifier of the entity to project.
     * @return    An {@link Optional} containing the projection
     *            record when the entity exists, or empty.
     */
    Optional<P> findSourceProjection(I id);

    @Override
    default Optional<P> findByIdProjected(final I id) {

        return findSourceProjection(id);
    }
}
