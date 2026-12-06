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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllPaged;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface serving a page of entities as
 * a materialised envelope, and the same query as a live element stream.
 *
 * <p>
 * The two shapes are the same query rendered for two different clients, so
 * they sit on the same {@code GET /} path and are chosen by content
 * negotiation rather than by two competing paths:
 * </p>
 * <ul>
 * <li>The default — {@code application/json} — returns the {@link Page}
 * envelope: {@code content}, the {@code pageRequest} that produced it, and
 * {@code totalElementsOrNull} when the request asked for totals. This is the
 * shape a paging UI needs, and it matches the blocking stack's response byte
 * for byte.</li>
 * <li>{@code text/event-stream} returns the rows as they arrive, one
 * server-sent event each, with no envelope and no count query. This is the
 * shape a streaming client needs, and it never materialises the result set on
 * the heap.</li>
 * </ul>
 *
 * <p>
 * The pagination query — {@code ?page=&size=&sort=&total=&cursor=&after=&before=}
 * — is bound by the framework's reactive page-request argument resolver, so
 * both shapes honour offset and cursor pagination identically.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/items")
 * public class ItemController implements ReactiveControllerFindAllPaged<UUID, Item, ItemDto> {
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
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response element type.
 * @author       Malcolm Rozé
 * @see          ReactiveInputPortFindAllPaged
 * @since        0.9.0
 */
public interface ReactiveControllerFindAllPaged<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, OUT> extends ReactiveRequestScope {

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
     * Returns the page of entities as a materialised envelope.
     *
     * @param  query The page query bound from the pagination query
     *               parameters.
     * @return       A {@link Mono} emitting the page envelope.
     */
    @GetMapping(value = {
        "", "/"
    }, produces = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<Page<OUT>>> findAllPaged(final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllPaged().findAllPage(scope, FilterRequest.empty(), query))
            .next()
            .map(page -> readCachePolicy().ok(page.map(findAllResponseMapper()), null, null));
    }

    /**
     * Streams the matching entities as server-sent events, without an
     * envelope and without a count query.
     *
     * @param  query The page query bound from the pagination query
     *               parameters.
     * @return       A {@link Flux} streaming the mapped response elements.
     */
    @GetMapping(value = {
        "", "/"
    }, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    default Flux<OUT> findAllStreaming(final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllFiltered().findAll(scope, FilterRequest.empty(), query))
            .map(findAllResponseMapper());
    }
}
