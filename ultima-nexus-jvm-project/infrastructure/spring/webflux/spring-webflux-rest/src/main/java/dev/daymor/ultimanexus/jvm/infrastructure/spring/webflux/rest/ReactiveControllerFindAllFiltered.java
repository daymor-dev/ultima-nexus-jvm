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
import java.util.function.Function;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllPaged;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface serving a filtered page of
 * entities as a materialised envelope, and the same query as a live element
 * stream.
 *
 * <p>
 * This is the filtered peer of {@link ReactiveControllerFindAllPaged}: an
 * entity whose fields are declared filterable binds a typed filter record
 * from the query string, so {@code ?nameEq=acme} narrows the page instead of
 * being ignored. The record is bound by Spring's {@code @ModelAttribute} data
 * binding, which applies query parameters to a command object on the reactive
 * stack exactly as it does on the servlet one, and
 * {@link TypedFilterRequest#toFilterRequest()} lowers it to the neutral
 * request the persistence chain consumes.
 * </p>
 *
 * <p>
 * Both response shapes sit on the same {@code GET /} path and are chosen by
 * content negotiation: {@code application/json} returns the {@link Page}
 * envelope, {@code text/event-stream} streams the rows as server-sent events
 * with no envelope and no count query.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/items")
 * public class ItemController implements ReactiveControllerFindAllFiltered<ItemFilterRequest, UUID, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortFindAllPaged<UUID, Item> getReactiveInputPortFindAllPaged() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Function<Item, ItemDto> findAllResponseMapper() {
 *
 *         return mapper::toDto;
 *     }
 * }
 * }
 *
 * @param  <F>   The typed filter-request record bound from the query string.
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response element type.
 * @author       Malcolm Rozé
 * @see          ReactiveControllerFindAllPaged
 * @see          TypedFilterRequest
 * @since        0.9.0
 */
public interface ReactiveControllerFindAllFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, M extends Identifiable<I>, OUT> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port assembling the page envelope.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortFindAllPaged<I, M> getReactiveInputPortFindAllPaged();

    /**
     * Returns the reactive input port streaming the matching rows.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortFindAllFiltered<I, M> getReactiveInputPortFindAllFiltered();

    /**
     * Returns the function mapping each model to a response element.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> findAllResponseMapper();

    /**
     * Returns the filtered page of entities as a materialised envelope.
     *
     * @param  filter The typed filter record bound from the query string.
     * @param  query  The page query bound from the pagination query
     *                parameters.
     * @return        A {@link Mono} emitting the page envelope.
     */
    @GetMapping(value = {
        "", "/"
    }, produces = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<Page<OUT>>> findAllPaged(@ModelAttribute final F filter, final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllPaged().findAllPage(scope, filter.toFilterRequest(), query))
            .next()
            .map(page -> readCachePolicy().ok(page.map(findAllResponseMapper()), null, null));
    }

    /**
     * Streams the matching entities as server-sent events, without an
     * envelope and without a count query.
     *
     * @param  filter The typed filter record bound from the query string.
     * @param  query  The page query bound from the pagination query
     *                parameters.
     * @return        A {@link Flux} streaming the mapped response elements.
     */
    @GetMapping(value = {
        "", "/"
    }, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    default Flux<OUT> findAllStreaming(@ModelAttribute final F filter, final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllFiltered().findAll(scope, filter.toFilterRequest(), query))
            .map(findAllResponseMapper());
    }
}
