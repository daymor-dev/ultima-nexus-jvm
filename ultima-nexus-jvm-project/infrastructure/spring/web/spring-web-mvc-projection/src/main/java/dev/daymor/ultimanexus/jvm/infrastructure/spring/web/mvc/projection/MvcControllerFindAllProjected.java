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

import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindAllProjected;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for the paginated projected
 * read endpoint.
 *
 * <p>
 * Implement this interface in a {@code @RestController} whose
 * source entity declares exactly one projection, then add a
 * {@code @GetMapping}-annotated override that supplies the
 * generated path segment (for example
 * {@code @GetMapping("/summaries")}) and delegates to
 * {@code MvcControllerFindAllProjected.super.findAllProjected(query)}.
 * The base method delegates to the
 * {@link InputAdapterFindAllProjected}, which routes the page
 * query through its input and output {@code Adaptable} pipelines
 * and returns the wire-shape response directly. When the entity
 * declares more than one projection, the generated controller
 * emits one such {@code @GetMapping} method per projection
 * directly rather than implementing this interface (a class
 * cannot implement the same parameterised interface twice). The
 * {@link FindAllQuery} is bound from
 * {@code ?page=&size=&sort=&<filter>} query parameters by the
 * framework's argument resolver.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanySummaryController implements MvcControllerFindAllProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final InputAdapterFindAllProjected<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public
 *         InputAdapterFindAllProjected<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>>
 *         getInputAdapterFindAllProjected() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     @GetMapping("/summaries")
 *     public ResponseEntity<?> findAllProjected(FindAllQuery<CompanyEntity> query) {
 *
 *         return MvcControllerFindAllProjected.super.findAllProjected(query);
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     projection views.
 * @param  <P>         The {@link Projection} record returned in
 *                     place of the entity.
 * @author             Malcolm Rozé
 * @see                InputAdapterFindAllProjected
 * @since              0.9.0
 */
public interface MvcControllerFindAllProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, P extends Projection<M>> {

    /**
     * Returns the input adapter used to load pages of projected
     * entities.
     *
     * @return The input adapter.
     */
    InputAdapterFindAllProjected<I_ADAPTED, M, P, ResponseEntity<?>> getInputAdapterFindAllProjected();

    /**
     * Runs the projected page query by delegating to the input
     * adapter pipeline.
     *
     * <p>
     * The generated controller overrides this with a
     * {@code @GetMapping}-annotated method carrying the
     * projection's path segment.
     * </p>
     *
     * @param  query The page request, ordering, and filter bound
     *               by the framework's argument resolver.
     * @return       A {@link ResponseEntity} carrying the page of
     *               projection records.
     */
    default ResponseEntity<?> findAllProjected(final FindAllQuery<M> query) {

        return getInputAdapterFindAllProjected().findAllProjected(query);
    }
}
