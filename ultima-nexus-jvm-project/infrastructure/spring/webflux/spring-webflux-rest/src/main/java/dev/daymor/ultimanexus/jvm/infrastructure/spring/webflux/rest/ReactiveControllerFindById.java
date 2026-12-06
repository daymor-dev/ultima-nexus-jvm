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
import java.time.Instant;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface for finding an entity by its
 * identifier.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code GET /{id}} endpoint that delegates to the reactive find-by-id input
 * port. The default method bridges the port's
 * {@code java.util.concurrent.Flow.Publisher} to Reactor, maps the single
 * found model through {@link #findByIdResponseMapper()}, and emits
 * {@code 200 OK} with the body — or {@code 404 Not Found} when the port
 * completes empty.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerFindById<UUID, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortFindById<UUID, Item> getReactiveInputPortFindById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Function<Item, ItemDto> findByIdResponseMapper() {
 *
 *         return mapper::toDto;
 *     }
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response body type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveControllerFindById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    OUT> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for finding an entity by its ID.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortFindById<I, M> getReactiveInputPortFindById();

    /**
     * Returns the function mapping the found model to the response body.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> findByIdResponseMapper();

    /**
     * Returns the optimistic-lock version the found model was stored at, which is published as the {@code ETag}.
     *
     * <p>
     * The default returns {@code null} and sets no {@code ETag}: a model with no version has nothing to name. The
     * generated controller of a {@code versioned = true} entity overrides it with the entity's version.
     * </p>
     *
     * @param  model The found model.
     * @return       The version, or {@code null} when the model has none.
     */
    default @Nullable Long versionOf(final M model) {

        return null;
    }

    /**
     * Returns the instant the found model was last modified, which is published as the {@code Last-Modified}.
     *
     * <p>
     * The default returns {@code null} and sets no {@code Last-Modified}: a model that records no modification has
     * nothing to name. The generated controller of an {@code auditable = true} entity overrides it with the entity's
     * last-modification instant. WebFlux answers {@code 304 Not Modified} itself when the request's
     * {@code If-Modified-Since} is not older than this instant.
     * </p>
     *
     * @param  model The found model.
     * @return       The last-modification instant, or {@code null} when the model has none.
     */
    default @Nullable Instant lastModifiedOf(final M model) {

        return null;
    }

    /**
     * Finds an entity by its ID reactively.
     *
     * @param  id The ID of the entity to find.
     * @return    A {@link Mono} emitting {@code 200 OK} with the mapped body (and the {@code ETag} of a versioned
     *            model and the {@code Last-Modified} of an audited one) when found, or {@code 404 Not Found} when
     *            absent.
     */
    @GetMapping("/{id}")
    default Mono<ResponseEntity<OUT>> findById(@PathVariable("id") final I id) {

        return scoped(scope -> getReactiveInputPortFindById().findById(scope, id)).next()
            .map(model -> readCachePolicy().ok(findByIdResponseMapper().apply(model), versionOf(model),
                lastModifiedOf(model)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
