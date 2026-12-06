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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use input port for retrieving a single projected view
 * of an entity by its identifier.
 *
 * <p>
 * {@code InputPortFindByIdProjected} provides a default
 * {@link #findByIdProjected(Comparable)} that delegates to an
 * {@link OutputPortFindByIdProjected} and throws
 * {@link NotFoundException} — carrying the source entity's class
 * name — when no row matches. Application services only supply
 * the output port and the entity class; the delegation and the
 * miss handling are automatic. The method name carries the
 * {@code Projected} suffix so a service can implement this port
 * alongside the full {@code InputPortFindById} without a
 * signature clash.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanySummaryService implements InputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final CompanySummaryRepository repository;
 *
 *     @Override
 *     public OutputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary> getOutputPortFindByIdProjected() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public Class<CompanyEntity> getModelClass() {
 *
 *         return CompanyEntity.class;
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
 * @see        Projection
 * @since      0.9.0
 */
public interface InputPortFindByIdProjected<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    P extends Projection<M>> {

    /**
     * Returns the output port used to load the projected entity.
     *
     * @return The output port.
     */
    OutputPortFindByIdProjected<I, M, P> getOutputPortFindByIdProjected();

    /**
     * Returns the source entity class, used to build the
     * not-found message.
     *
     * @return The entity class.
     */
    Class<M> getModelClass();

    /**
     * Retrieves the projected view of the entity with the given
     * identifier.
     *
     * @param  id                The identifier of the entity to
     *                           project.
     * @return                   The projection record.
     * @throws NotFoundException When no entity with the given
     *                           identifier exists.
     */
    default P findByIdProjected(final I id) {

        return getOutputPortFindByIdProjected().findByIdProjected(id)
            .orElseThrow(() -> new NotFoundException(getModelClass(), id));
    }
}
