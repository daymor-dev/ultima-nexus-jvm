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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterAggregateFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;

/**
 * Spring MVC controller interface for filter-aware aggregation
 * via HTTP {@code GET /aggregate}.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose
 * a {@code GET /aggregate} endpoint that accepts the typed
 * aggregate-request record (binding {@code ?aggregate=...} and
 * {@code ?groupBy=...} query parameters) alongside the entity's
 * typed filter-request record (binding the same filter parameters
 * as the paginated find endpoint). Both records are populated by
 * Spring's implicit {@code @ModelAttribute} data binding from
 * query parameters.
 * </p>
 *
 * <p>
 * The records ARE the allowlists: Spring binding can only populate
 * components that exist on each record, so requests for unknown
 * filter components or aggregable / groupable fields are
 * structurally impossible.
 * </p>
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <A>         The typed aggregate-request record bound
 *                     from query parameters.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @author             Malcolm Rozé
 * @see                InputAdapterAggregateFiltered
 * @see                TypedAggregateRequest
 * @since              0.9.0
 */
public interface MvcControllerAggregateFiltered<F extends TypedFilterRequest, A extends TypedAggregateRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> {

    /**
     * Returns the input adapter the controller delegates to.
     *
     * @return the input adapter.
     */
    InputAdapterAggregateFiltered<F, A, I_ADAPTED, ResponseEntity<?>> getInputAdapterAggregateFiltered();

    /**
     * Aggregates entities matching the bound filter using the
     * bound aggregate projections + group-by paths.
     *
     * @param  aggregate the typed aggregate record bound from
     *                   query parameters.
     * @param  filter    the typed filter record bound from query
     *                   parameters.
     * @return           a {@link ResponseEntity} carrying the JSON
     *                   array of named-value rows.
     */
    @GetMapping("/aggregate")
    default ResponseEntity<?> aggregateFiltered(@ModelAttribute final A aggregate, @ModelAttribute final F filter) {

        return getInputAdapterAggregateFiltered().aggregateFiltered(aggregate, filter);
    }
}
