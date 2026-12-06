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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for streaming the entities matching a filter
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking filtered find-all input port: it
 * returns a {@link Flow.Publisher} streaming the matching models — an
 * element stream rather than a materialised page — and delegates to the
 * reactive filtered find-all output port. The total element count, when a
 * caller needs it, comes from the separate reactive count port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Item> items = reactiveInputPortFindAllFiltered.findAll(filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Gets the reactive output port for the filtered find-all surface.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortFindAllFiltered<I, M> getReactiveOutputPortFindAllFiltered();

    /**
     * Streams the entities matching the filter for the given page query
     * reactively.
     *
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher streaming the matching models.
     */
    default Flow.Publisher<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return getReactiveOutputPortFindAllFiltered().findAll(filter, query);
    }

    /**
     * Streams the rows matching the filter, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope  The caller's resolved scope, unused here.
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher streaming the matching models.
     */
    default
        Flow.Publisher<M> findAll(final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        return findAll(filter, query);
    }
}
