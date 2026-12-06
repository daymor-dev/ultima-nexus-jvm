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

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortCountFiltered;

/**
 * Reactive Spring WebFlux controller interface counting the entities that
 * match a typed filter record via HTTP {@code GET /count}.
 *
 * <p>
 * The reactive peer of the servlet filtered count controller: the endpoint
 * accepts the same typed filter parameters as the filtered find-all, so
 * {@code GET /count?nameEq=acme} answers the number of matching rows rather
 * than the table total. The record is bound by Spring's
 * {@code @ModelAttribute} data binding, which applies query parameters to a
 * command object on the reactive stack exactly as it does on the servlet
 * one, and {@link TypedFilterRequest#toFilterRequest()} lowers it to the
 * neutral request the persistence chain consumes. A request with no filter
 * parameters binds an empty record, which matches every row, so the one
 * handler serves both the total and the filtered count.
 * </p>
 *
 * <p>
 * The typed record IS the allowlist: binding can only populate components
 * the record declares, so a parameter naming an undeclared filter is never
 * applied.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerCountFiltered<ItemFilterRequest, UUID> {
 *
 *     @Override
 *     public ReactiveInputPortCountFiltered<UUID> getReactiveInputPortCountFiltered() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <F> The typed filter-request record bound from the query string.
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveControllerFindAllFiltered
 * @see        TypedFilterRequest
 * @since      0.9.0
 */
public interface ReactiveControllerCountFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for the filtered count surface.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortCountFiltered<I> getReactiveInputPortCountFiltered();

    /**
     * Counts the entities matching the bound typed filter record reactively.
     *
     * @param  filter The typed filter record bound from the query string.
     * @return        A {@link Mono} emitting {@code 200 OK} with the matching
     *                count.
     */
    @GetMapping("/count")
    default Mono<ResponseEntity<Long>> count(@ModelAttribute final F filter) {

        return scoped(scope -> getReactiveInputPortCountFiltered().count(scope, filter.toFilterRequest())).next()
            .map(total -> readCachePolicy().ok(total, null, null));
    }
}
