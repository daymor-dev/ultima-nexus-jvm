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

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface for streaming a page of
 * entities.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code GET /} endpoint that delegates to the reactive filtered find-all
 * input port and streams the matching models, mapped through
 * {@link #findAllResponseMapper()}, as a {@link Flux}. A {@code Flux}
 * response is rendered as a JSON array by default and as Server-Sent Events
 * when the client negotiates {@code text/event-stream}, so a single endpoint
 * serves both materialised and streaming clients.
 * </p>
 *
 * <p>
 * This base surface binds {@code ?page=&size=} for offset paging and streams
 * the whole matching set unfiltered; richer typed-filter binding and
 * pagination metadata are layered by the cross-cutting reactive web
 * surfaces.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerFindAll<UUID, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortFindAllFiltered<UUID, Item> getReactiveInputPortFindAllFiltered() {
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
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response element type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveControllerFindAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    OUT> extends ReactiveRequestScope {

    /** The default page size when the {@code size} query parameter is absent. */
    int DEFAULT_PAGE_SIZE = 20;

    /**
     * Returns the reactive input port for the filtered find-all surface.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortFindAllFiltered<I, M> getReactiveInputPortFindAllFiltered();

    /**
     * Returns the function mapping each streamed model to a response
     * element.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> findAllResponseMapper();

    /**
     * Streams a page of entities reactively.
     *
     * @param  page The one-based page number (defaults to {@code 1}).
     * @param  size The maximum page size (defaults to
     *              {@link #DEFAULT_PAGE_SIZE}).
     * @return      A {@link Flux} streaming the mapped response elements.
     */
    @GetMapping({
        "", "/"
    })
    default Flux<OUT> findAll(
        @RequestParam(value = "page", defaultValue = "1") final long page,
        @RequestParam(value = "size", defaultValue = "" + DEFAULT_PAGE_SIZE) final int size) {

        final PageRequest request = PageRequest.ofPage(page, size, false);
        final FindAllQuery<M> query = FindAllQuery.of(request, Order.unsorted());

        return scoped(scope -> getReactiveInputPortFindAllFiltered().findAll(scope, FilterRequest.empty(), query))
            .map(findAllResponseMapper());
    }
}
