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
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.ReactiveInputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive controller mixin serving one projected view of an entity by id.
 *
 * <p>
 * The reactive peer of the blocking projected by-id controller. The generated controller maps the path and delegates
 * here; the scope is resolved by {@link ReactiveRequestScope#scoped} (owner-resolving on an owned entity), so a row
 * of another owner answers {@code 404} like an absent one.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/{id}/summary")
 * public Mono<ResponseEntity<?>> findByIdProjected(@PathVariable UUID id) {
 *
 *     return ReactiveControllerFindByIdProjected.super.findByIdProjected(id);
 * }
 * }
 *
 * @param  <I> The ID type.
 * @param  <M> The source entity the projection views.
 * @param  <P> The projection record served in place of the entity.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveControllerFindByIdProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends ReactiveRequestScope {

    /**
     * Returns the input port the projected read goes through.
     *
     * @return The input port.
     */
    ReactiveInputPortFindByIdProjected<I, M, P> getReactiveInputPortFindByIdProjected();

    /**
     * Serves the projected view of the row with the given id.
     *
     * @param  id The row's identifier.
     * @return    {@code 200} with the projection, or {@code 404} when the row is absent or outside the caller's
     *            scope.
     */
    default Mono<ResponseEntity<P>> findByIdProjected(final I id) {

        return scoped(scope -> getReactiveInputPortFindByIdProjected().findByIdProjected(scope, id)).next()
            .map(projection -> readCachePolicy().ok(projection, null, null))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
