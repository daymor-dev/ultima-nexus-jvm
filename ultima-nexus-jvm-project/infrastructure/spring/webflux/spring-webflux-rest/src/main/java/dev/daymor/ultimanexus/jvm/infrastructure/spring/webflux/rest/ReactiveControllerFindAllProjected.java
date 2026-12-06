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

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.ReactiveInputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive controller mixin serving one page of projected views of an entity.
 *
 * <p>
 * The reactive peer of the blocking projected collection controller. The page, its total and every cursor page are
 * confined to the rows the caller's scope admits.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/summaries")
 * public Mono<ResponseEntity<Page<TrackSummary>>> findAllProjected(FindAllQuery<TrackEntity> query) {
 *
 *     return ReactiveControllerFindAllProjected.super.findAllProjected(query);
 * }
 * }
 *
 * @param  <I> The ID type.
 * @param  <M> The source entity the projection views.
 * @param  <P> The projection record served in place of the entity.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveControllerFindAllProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends ReactiveRequestScope {

    /**
     * Returns the input port the projected read goes through.
     *
     * @return The input port.
     */
    ReactiveInputPortFindAllProjected<I, M, P> getReactiveInputPortFindAllProjected();

    /**
     * Serves one page of projected views.
     *
     * @param  query The page request and order.
     * @return       {@code 200} with the page.
     */
    default Mono<ResponseEntity<Page<P>>> findAllProjected(final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllProjected().findAllProjected(scope, query)).next()
            .map(page -> readCachePolicy().ok(page, null, null));
    }
}
