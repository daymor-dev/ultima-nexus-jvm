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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;

/**
 * Reactive Spring WebFlux controller interface for testing entity existence
 * by its identifier.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code HEAD /{id}} endpoint that delegates to the reactive exists-by-id
 * input port. The default method bridges the port's
 * {@code java.util.concurrent.Flow.Publisher} to Reactor and emits an empty
 * {@code 200 OK} when the entity exists, or {@code 404 Not Found}
 * otherwise.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerExistsById<UUID> {
 *
 *     @Override
 *     public ReactiveInputPortExistsById<UUID> getReactiveInputPortExistsById() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveControllerExistsById<I extends Comparable<? super I> & Serializable>
    extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for testing existence by ID.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortExistsById<I> getReactiveInputPortExistsById();

    /**
     * Tests whether an entity with the given ID exists reactively.
     *
     * @param  id The ID to test.
     * @return    A {@link Mono} emitting empty {@code 200 OK} when the entity
     *            exists, or {@code 404 Not Found} otherwise.
     */
    @RequestMapping(value = "/{id}", method = RequestMethod.HEAD)
    default Mono<ResponseEntity<Void>> existsById(@PathVariable("id") final I id) {

        return scoped(scope -> getReactiveInputPortExistsById().existsById(scope, id)).next()
            .map(ReactiveControllerExistsById::toExistenceResponse);
    }

    /**
     * Maps an existence flag to its empty-body HTTP response.
     *
     * @param  exists Whether the entity exists.
     * @return        {@code 200 OK} when present, {@code 404 Not Found}
     *                otherwise.
     */
    private static ResponseEntity<Void> toExistenceResponse(final Boolean exists) {

        if (Boolean.TRUE.equals(exists)) {

            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }
}
