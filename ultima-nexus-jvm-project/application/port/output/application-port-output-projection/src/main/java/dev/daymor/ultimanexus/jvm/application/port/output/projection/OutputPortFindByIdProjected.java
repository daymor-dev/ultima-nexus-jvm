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

package dev.daymor.ultimanexus.jvm.application.port.output.projection;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for loading a single projected view of an entity by
 * its identifier.
 *
 * <p>
 * {@code OutputPortFindByIdProjected} is the outbound contract the
 * application layer uses to fetch one row of an entity narrowed to
 * a {@link Projection} record {@code P} — only the columns the
 * projection's components name are selected, so no over-fetching
 * occurs. Infrastructure adapters implement it by issuing a
 * backend query whose result is a {@code P} instance (Spring Data
 * JPA via a JPQL constructor expression
 * {@code SELECT new com.example.CompanySummary(c.id, c.name) ...}).
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanySummaryRepository
 *     extends OutputPortFindByIdProjected<UUID, CompanyEntity, CompanySummary>, Repository<CompanyEntity, UUID> {
 *     // Default method provided by the Spring Data adapter runs
 *     // the generated JPQL constructor-expression query.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        Projection
 * @since      0.9.0
 */
public interface OutputPortFindByIdProjected<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    P extends Projection<M>> {

    /**
     * Retrieves the projected view of the entity with the given
     * identifier.
     *
     * @param  id The identifier of the entity to project.
     * @return    An {@link Optional} containing the projection
     *            record when the entity exists, or empty.
     */
    Optional<P> findByIdProjected(I id);
}
