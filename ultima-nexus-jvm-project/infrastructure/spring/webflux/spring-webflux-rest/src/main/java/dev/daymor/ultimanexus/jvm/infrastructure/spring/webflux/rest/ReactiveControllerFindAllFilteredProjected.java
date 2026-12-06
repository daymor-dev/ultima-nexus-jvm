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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.ReactiveInputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive controller mixin serving one filtered page of projected views of an entity.
 *
 * <p>
 * The reactive peer of the blocking filtered projected collection controller. The filter narrows the rows; the
 * caller's scope is applied regardless of it.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/summaries")
 * public Mono<ResponseEntity<Page<TrackSummary>>> findAllProjected(
 *     TrackFilterRequest filter, FindAllQuery<TrackEntity> query) {
 *
 *     return ReactiveControllerFindAllFilteredProjected.super.findAllProjected(filter.toFilterRequest(), query);
 * }
 * }
 *
 * @param  <I> The ID type.
 * @param  <M> The source entity the projection views.
 * @param  <P> The projection record served in place of the entity.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveControllerFindAllFilteredProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends ReactiveControllerFindAllProjected<I, M, P> {

    /**
     * Returns the input port the filtered projected read goes through.
     *
     * @return The input port.
     */
    ReactiveInputPortFindAllFilteredProjected<I, M, P> getReactiveInputPortFindAllFilteredProjected();

    @Override
    default ReactiveInputPortFindAllFilteredProjected<I, M, P> getReactiveInputPortFindAllProjected() {

        return getReactiveInputPortFindAllFilteredProjected();
    }

    /**
     * Serves one page of projected views that match the filter.
     *
     * @param  filter The framework filter request.
     * @param  query  The page request and order.
     * @return        {@code 200} with the page.
     */
    default Mono<ResponseEntity<Page<P>>> findAllProjected(final FilterRequest filter, final FindAllQuery<M> query) {

        return scoped(scope -> getReactiveInputPortFindAllFilteredProjected().findAllProjected(scope, filter, query))
            .next()
            .map(page -> readCachePolicy().ok(page, null, null));
    }
}
