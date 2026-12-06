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

import dev.daymor.ultimanexus.jvm.adapter.input.projection.InputAdapterFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for the paginated projected
 * read endpoint with filter binding.
 *
 * <p>
 * Implement this interface in a {@code @RestController} whose
 * source entity declares
 * {@code @Queryable(filterable = true, projections = { ... })}
 * and add a {@code @GetMapping}-annotated override that supplies
 * the generated path segment and delegates to
 * {@code MvcControllerFindAllFilteredProjected.super.findAllProjected(filter, query)}.
 * The base method delegates to the
 * {@link InputAdapterFindAllFilteredProjected}, which routes the
 * call through its output {@code Adaptable} pipeline and returns
 * the wire-shape response directly. The unfiltered overload from
 * {@link MvcControllerFindAllProjected} is inherited and remains
 * available as a delegation target.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanySummaryController
 *     implements MvcControllerFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     private final InputAdapterFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary,
 *         ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public
 *         InputAdapterFindAllFilteredProjected<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>>
 *         getInputAdapterFindAllFilteredProjected() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     @GetMapping("/summaries")
 *     public ResponseEntity<?> findAllProjected(CompanyFilterRequest filter, FindAllQuery<CompanyEntity> query) {
 *
 *         return MvcControllerFindAllFilteredProjected.super.findAllProjected(filter, query);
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
 * @see                MvcControllerFindAllProjected
 * @see                InputAdapterFindAllFilteredProjected
 * @since              0.9.0
 */
public interface MvcControllerFindAllFilteredProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, P extends Projection<M>> extends MvcControllerFindAllProjected<I_ADAPTED, M, P> {

    /**
     * Returns the filter-aware input adapter used to load pages of
     * projected entities.
     *
     * @return The input adapter.
     */
    InputAdapterFindAllFilteredProjected<I_ADAPTED, M, P, ResponseEntity<?>> getInputAdapterFindAllFilteredProjected();

    /**
     * Runs the projected page query for the given filter by
     * delegating to the input adapter pipeline.
     *
     * <p>
     * The generated controller overrides this with a
     * {@code @GetMapping}-annotated method carrying the
     * projection's path segment.
     * </p>
     *
     * @param  filter The filter request bound from
     *                {@code ?<field>_<operator>=<value>} query
     *                parameters.
     * @param  query  The page request, ordering, and filter
     *                carrier bound by the framework's argument
     *                resolver.
     * @return        A {@link ResponseEntity} carrying the page of
     *                projection records.
     */
    default ResponseEntity<?> findAllProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        return getInputAdapterFindAllFilteredProjected().findAllProjected(filter, query);
    }
}
