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
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port assembling a materialised {@link Page} of entities
 * non-blockingly.
 *
 * <p>
 * The element-streaming find-all port emits rows one by one, which is what a
 * streaming client wants and what keeps a large result set off the heap. A
 * client that instead wants the page envelope — {@code content} plus the
 * {@code pageRequest} that produced it, plus the total when it was asked for —
 * needs those rows collected and paired with a count. That is what this port
 * does, and it is deliberately a separate port so choosing the envelope is an
 * explicit act: a caller who does not need it never pays for the collection or
 * the count query.
 * </p>
 *
 * <p>
 * The page is assembled from the two ports the stack already has — the
 * element stream and the filtered count — so the reactive stack issues exactly
 * the same two queries the blocking stack issues for the same request, and the
 * count is skipped entirely when {@link PageRequest#requestTotal()} is
 * {@code false}.
 * </p>
 *
 * <p>
 * The returned page is a {@link CursoredPage} when the request was
 * cursor-mode, so the caller can read the per-row cursors back out; it is an
 * offset page otherwise.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Page<Item>> page = reactiveInputPortFindAllPaged.findAllPage(filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllFiltered
 * @see        Page
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllPaged<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Assembles the page of entities matching the filter for the given query.
     *
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher emitting the single assembled page.
     */
    Flow.Publisher<Page<M>> findAllPage(FilterRequest filter, FindAllQuery<M> query);

    /**
     * Assembles a page of the matching rows, ignoring the scope.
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
     * @return        A publisher emitting the single page.
     */
    default Flow.Publisher<Page<M>> findAllPage(
        final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        return findAllPage(filter, query);
    }
}
