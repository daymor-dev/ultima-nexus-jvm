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
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface for listing the soft-deleted
 * entities.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code GET /deleted} endpoint that streams the entity's trash: the rows a
 * soft delete has hidden from every ordinary query, each addressable for
 * restore through {@link ReactiveControllerRestoreById}. Each model is mapped
 * through {@link #findAllDeletedResponseMapper()}, as the page surface does.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerFindAllDeleted<UUID, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortFindAllDeleted<UUID, Item> getReactiveInputPortFindAllDeleted() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Function<Item, ItemDto> findAllDeletedResponseMapper() {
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
 * @see          ReactiveControllerRestoreById
 * @since        0.9.0
 */
public interface ReactiveControllerFindAllDeleted<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, OUT> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for streaming the soft-deleted entities.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortFindAllDeleted<I, M> getReactiveInputPortFindAllDeleted();

    /**
     * Returns the function mapping each soft-deleted model to a response element.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> findAllDeletedResponseMapper();

    /**
     * Streams the soft-deleted entities reactively.
     *
     * @return A {@link Flux} streaming the mapped response elements.
     */
    @GetMapping("/deleted")
    default Flux<OUT> findAllDeleted() {

        // Deferred and scoped, as every other reactive read is: the port is called with the caller's scope when
        // something subscribes, so an owned entity's trash holds only the caller's rows.
        return scoped(scope -> getReactiveInputPortFindAllDeleted().findAllDeleted(scope))
            .map(findAllDeletedResponseMapper());
    }
}
