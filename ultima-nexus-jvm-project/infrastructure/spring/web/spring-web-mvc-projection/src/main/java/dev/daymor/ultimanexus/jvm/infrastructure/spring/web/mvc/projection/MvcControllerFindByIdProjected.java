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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindByIdProjected;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for the by-id projected
 * read endpoint.
 *
 * <p>
 * Implement this interface in a {@code @RestController} whose
 * source entity declares exactly one projection, then add a
 * {@code @GetMapping}-annotated override that supplies the
 * generated path segment (for example
 * {@code @GetMapping("/{id}/summary")}) and delegates to
 * {@code MvcControllerFindByIdProjected.super.findByIdProjected(id)}.
 * The base method delegates to the
 * {@link InputAdapterFindByIdProjected}, which routes the call
 * through its input and output {@code Adaptable} pipelines and
 * returns the wire-shape response directly. When the entity
 * declares more than one projection, the generated controller
 * emits one such {@code @GetMapping} method per projection
 * directly rather than implementing this interface (a class cannot
 * implement the same parameterised interface twice).
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanySummaryController
 *     implements MvcControllerFindByIdProjected<UUID, UUID, CompanyEntity, CompanySummary> {
 *
 *     private final InputAdapterFindByIdProjected<UUID, UUID, CompanyEntity, CompanySummary,
 *         ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public
 *         InputAdapterFindByIdProjected<UUID, UUID, CompanyEntity, CompanySummary, ResponseEntity<?>>
 *         getInputAdapterFindByIdProjected() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     @GetMapping("/{id}/summary")
 *     public ResponseEntity<?> findByIdProjected(@PathVariable("id") UUID id) {
 *
 *         return MvcControllerFindByIdProjected.super.findByIdProjected(id);
 *     }
 * }
 * }
 *
 * @param  <I>         The inbound ID of type Comparable and
 *                     Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable consumed by the input port.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     projection views.
 * @param  <P>         The {@link Projection} record returned in
 *                     place of the entity.
 * @author             Malcolm Rozé
 * @see                InputAdapterFindByIdProjected
 * @since              0.9.0
 */
public interface MvcControllerFindByIdProjected<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>,
    P extends Projection<M>> {

    /**
     * Returns the input adapter used to load the projected
     * entity.
     *
     * @return The input adapter.
     */
    InputAdapterFindByIdProjected<I, I_ADAPTED, M, P, ResponseEntity<?>> getInputAdapterFindByIdProjected();

    /**
     * Loads the projected view of the entity with the given
     * identifier by delegating to the input adapter pipeline.
     *
     * <p>
     * The generated controller overrides this with a
     * {@code @GetMapping}-annotated method carrying the
     * projection's path segment.
     * </p>
     *
     * @param  id The inbound identifier of the entity to project.
     * @return    A {@link ResponseEntity} carrying the projection
     *            record.
     */
    default ResponseEntity<?> findByIdProjected(final I id) {

        return getInputAdapterFindByIdProjected().findByIdProjected(id);
    }
}
