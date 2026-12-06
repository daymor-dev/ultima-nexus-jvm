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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortAggregateFiltered;

/**
 * Reactive Spring WebFlux controller interface for filter-aware aggregation via
 * HTTP {@code GET /aggregate}.
 *
 * <p>
 * The reactive peer of the servlet aggregate controller: the endpoint binds the
 * typed aggregate-request record ({@code ?aggregate=...} and {@code ?groupBy=...})
 * alongside the entity's typed filter record (the same filter parameters as the
 * filtered find-all and {@code /count}), both through Spring's
 * {@code @ModelAttribute} data binding. The records ARE the allowlists: binding can
 * only populate the components they declare, and
 * {@link TypedAggregateRequest#toAggregateRequest()} rejects a projection or
 * group-by path outside the {@code @Aggregatable} / {@code @Groupable} fields.
 * </p>
 *
 * <p>
 * The response is the JSON array of named-value rows the blocking stack returns,
 * one row per group, so a client reads both stacks the same way.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/sales")
 * public class SaleController
 *     implements ReactiveControllerAggregateFiltered<SaleFilterRequest, SaleAggregateRequest, UUID> {
 *
 *     @Override
 *     public ReactiveInputPortAggregateFiltered<UUID> getReactiveInputPortAggregateFiltered() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <F> The typed filter-request record bound from the query string.
 * @param  <A> The typed aggregate-request record bound from the query string.
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveControllerCountFiltered
 * @see        TypedAggregateRequest
 * @since      0.9.0
 */
public interface ReactiveControllerAggregateFiltered<F extends TypedFilterRequest, A extends TypedAggregateRequest,
    I extends Comparable<? super I> & Serializable> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for the aggregate surface.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortAggregateFiltered<I> getReactiveInputPortAggregateFiltered();

    /**
     * Aggregates the entities matching the bound filter using the bound
     * projections and group-by paths.
     *
     * @param  aggregate The typed aggregate record bound from the query string.
     * @param  filter    The typed filter record bound from the query string.
     * @return           A {@link Mono} emitting {@code 200 OK} with one
     *                   named-value row per group.
     */
    @GetMapping("/aggregate")
    default Mono<ResponseEntity<List<Map<String, @Nullable Object>>>> aggregateFiltered(
        @ModelAttribute final A aggregate, @ModelAttribute final F filter) {

        final AggregateRequest request = aggregate.toAggregateRequest();
        final FilterRequest narrowed = filter.toFilterRequest();

        return scoped(scope -> getReactiveInputPortAggregateFiltered().aggregate(scope, request, narrowed))
            .collectList()
            .map(ResponseEntity::ok);
    }
}
