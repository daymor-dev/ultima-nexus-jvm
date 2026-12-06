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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllPaged;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface assembling a materialised {@link Page}
 * from the element-streaming find-all port and the filtered count port.
 *
 * <p>
 * The source ports already exist and already carry the whole query; this
 * interface only composes them. It issues the same queries the blocking stack
 * issues for the same request — the row query always, the count query only
 * when {@link PageRequest#requestTotal()} is {@code true} and the entity has a
 * count port — so opting into the envelope costs exactly what it costs on the
 * blocking stack and nothing more. An entity that never opted into counting
 * gets a page with no total, which is what {@link Page#hasTotals()} is for.
 * </p>
 *
 * <p>
 * When the request is cursor-mode the assembled page is a {@link CursorPage}
 * carrying one cursor per row, built from
 * {@link ReactiveCursorSupport#cursorsFor(List, FindAllQuery, java.util.function.BiFunction)}
 * over {@link #keysetOf(Identifiable, String)}. A generated service supplies
 * that accessor as a direct getter call per sort property, so building a
 * cursor costs no reflection.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class ItemService implements ReactiveServiceFindAllPaged<UUID, Item> {
 *
 *     @Override
 *     public Object keysetOf(Item model, String property) {
 *
 *         return switch (property) {
 *
 *             case "name" -> model.getName();
 *             default -> model.getId();
 *         };
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllPaged
 * @see        ReactiveCursorSupport
 * @since      0.9.0
 */
public interface ReactiveServiceFindAllPaged<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortFindAllPaged<I, M>, ReactiveInputPortFindAllFiltered<I, M> {

    /**
     * Counts the rows matching the filter, or reports that this entity cannot
     * count them.
     *
     * <p>
     * Returns {@code null} by default, which yields a page with no total —
     * the shape {@link Page#hasTotals()} exists to describe. An entity that
     * did not opt into the count surface has no count port to call, and
     * inventing one would mean issuing a query it never asked the framework to
     * generate; a service that does have the port overrides this to supply it.
     * </p>
     *
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the matching count, or {@code null}
     *                when this entity cannot count.
     */
    default Flow.@Nullable Publisher<Long> countMatching(final FilterRequest filter) {

        return null;
    }

    /**
     * Counts the rows matching the filter that the caller may reach.
     *
     * <p>
     * Defaults to the unscoped count, which is correct for an entity declaring no
     * ownership. An owned entity's service overrides it, and must: a total counted without
     * the scope tells a caller how many rows exist that the page beside it will never show.
     * </p>
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the matching count, or {@code null} when this
     *                entity cannot count.
     */
    default Flow.@Nullable Publisher<Long> countMatching(final OwnershipScope scope, final FilterRequest filter) {

        return countMatching(filter);
    }

    /**
     * Reads the value of one sort property off a row, so a cursor can be
     * built for it.
     *
     * <p>
     * Returns the row's id by default, which is the tiebreaker every cursor
     * ends with and the only key an unsorted query needs. A generated service
     * overrides it with a direct getter call per sort property.
     * </p>
     *
     * @param  model    The row.
     * @param  property The sort property to read.
     * @return          The property's value on that row.
     */
    default Object keysetOf(final M model, final String property) {

        return model.getId();
    }

    @Override
    default Flow.Publisher<Page<M>> findAllPage(final FilterRequest filter, final FindAllQuery<M> query) {

        return findAllPage(OwnershipScope.closed(), filter, query);
    }

    /**
     * Assembles a page of the rows the caller may reach, with a total counted the same way.
     *
     * <p>
     * The rows and the total are read with one scope value, so the page and its total
     * describe the same set. An owned entity whose total were counted unscoped would report
     * how many rows exist rather than how many it is showing.
     * </p>
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @param  query  The page query (request, order, fetch plan).
     * @return        A publisher emitting the single page.
     */
    @Override
    default Flow.Publisher<Page<M>> findAllPage(
        final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        final Mono<Page<M>> page = ReactorFlow.toFlux(findAll(scope, filter, query))
            .collectList()
            .flatMap(rows -> withTotal(rows, scope, filter, query));

        return ReactorFlow.toFlow(page);
    }

    private Mono<Page<M>> withTotal(
        final List<M> rows, final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        final Flow.Publisher<Long> counted;

        if (query.request().requestTotal()) {

            counted = countMatching(scope, filter);
        } else {

            counted = null;
        }

        if (counted == null) {

            return Mono.just(assemble(rows, query, null));
        }
        return Flux.from(ReactorFlow.toFlux(counted))
            .next()
            .defaultIfEmpty(0L)
            .map(total -> assemble(rows, query, total));
    }

    private Page<M> assemble(final List<M> rows, final FindAllQuery<M> query, final Long totalOrNull) {

        final PageRequest request = query.request();

        if (request instanceof final CursorPageRequest cursorRequest) {

            return new CursorPage<>(rows, ReactiveCursorSupport.cursorsFor(rows, query, this::keysetOf), cursorRequest,
                totalOrNull);
        }
        return new OffsetPage<>(rows, request, totalOrNull);
    }
}
