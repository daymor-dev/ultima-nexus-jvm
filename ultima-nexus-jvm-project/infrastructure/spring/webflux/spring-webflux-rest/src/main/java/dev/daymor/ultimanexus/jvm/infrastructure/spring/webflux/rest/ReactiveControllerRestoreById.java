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
import org.springframework.web.bind.annotation.PostMapping;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;

/**
 * Reactive Spring WebFlux controller interface for restoring a soft-deleted
 * entity by its identifier.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code POST /{id}/restore} endpoint that delegates to the reactive restore
 * input port, the inverse of {@link ReactiveControllerDeleteById}. Restore is a
 * {@code POST} rather than a {@code DELETE} because it is a non-idempotent
 * state transition on a sub-resource of the entity. It emits
 * {@code 204 No Content} once the entity is visible again, and
 * {@code 404 Not Found} when no soft-deleted entity carries the id.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerRestoreById<UUID> {
 *
 *     @Override
 *     public ReactiveInputPortRestoreById<UUID> getReactiveInputPortRestoreById() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveControllerDeleteById
 * @since      0.9.0
 */
public interface ReactiveControllerRestoreById<I extends Comparable<? super I> & Serializable>
    extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for restoring an entity by its ID.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortRestoreById<I> getReactiveInputPortRestoreById();

    /**
     * Restores a soft-deleted entity by its ID reactively.
     *
     * @param  id The ID of the entity to restore.
     * @return    A {@link Mono} emitting {@code 204 No Content} once the
     *            restore completes.
     */
    @PostMapping("/{id}/restore")
    default Mono<ResponseEntity<Void>> restoreById(@PathVariable("id") final I id) {

        // Deferred and scoped, as the delete is: the port is called with the caller's scope when something subscribes,
        // not while the handler method body runs. An entity without row ownership ignores the scope; an owned one
        // restores only the caller's rows, so an id that belongs to somebody else answers 404.
        return scoped(scope -> getReactiveInputPortRestoreById().restoreById(scope, id))
            .then(Mono.fromSupplier(WriteReplies::noContent));
    }
}
