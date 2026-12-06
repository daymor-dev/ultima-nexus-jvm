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

package dev.daymor.ultimanexus.jvm.adapter.input.filter;

import java.io.Serializable;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving a page of entities matching a
 * typed {@link TypedFilterRequest} record.
 *
 * <p>
 * {@code InputAdapterFindAllFiltered} bridges an external
 * interface (typically a REST controller) to an
 * {@link InputPortFindAllFiltered} input port. The {@code F}
 * type parameter binds the per-entity typed filter-request
 * record; its {@link TypedFilterRequest#toFilterRequest()}
 * method folds the record into the framework-neutral
 * {@link FilterRequest} consumed by the persistence chain.
 * The result {@link Page} is converted to the outbound wire
 * format by an {@link Adaptable} pipeline.
 * </p>
 *
 * <p>
 * The input {@link Adaptable} pipeline folds the typed filter
 * record into the framework {@link FilterRequest}; the output
 * pipeline maps the result {@link Page} to the outbound response
 * type. The pagination query is threaded through the canonical
 * {@link Adaptable#adaptProcess(Object, Adaptable, Adaptable,
 * java.util.function.Function) adaptProcess} routing as a
 * per-request parameter.
 * </p>
 *
 * {@snippet :
 * public class CompanyInputAdapter
 *     implements InputAdapterFindAllFiltered<CompanyFilterRequest, UUID, CompanyEntity, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<CompanyFilterRequest, FilterRequest, ResponseEntity<?>> findAllFilteredInputAdapters() {
 *
 *         return Adaptable.from(CompanyFilterRequest::toFilterRequest);
 *     }
 *
 *     @Override
 *     public Adaptable<Page<CompanyEntity>, ResponseEntity<?>, ResponseEntity<?>> findAllFilteredOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortFindAllFiltered
 * @see                TypedFilterRequest
 * @since              0.9.0
 */
public interface InputAdapterFindAllFiltered<F extends TypedFilterRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port used to load filtered pages of
     * entities.
     *
     * @return The input port.
     */
    InputPortFindAllFiltered<I_ADAPTED, M> getInputPortFindAllFiltered();

    /**
     * Returns the input adapter pipeline that folds the typed
     * filter record into a framework {@link FilterRequest} before
     * the persistence chain runs.
     *
     * @return The input-side pipeline.
     */
    Adaptable<F, FilterRequest, OUT> findAllFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting {@link Page} of models into the outbound
     * response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Page<M>, OUT, OUT> findAllFilteredOutputAdapters();

    /**
     * Retrieves a page of models using the given framework
     * filter and query by delegating to the input port.
     *
     * @param  filter The structured predicate.
     * @param  query  The page request and ordering directives.
     * @return        A page of models.
     */
    default Page<M> findModelPage(final FilterRequest filter, final FindAllQuery<M> query) {

        return getInputPortFindAllFiltered().findAll(filter, query);
    }

    /**
     * Retrieves a filtered page of entities by routing the typed
     * filter record through the input and output {@link Adaptable}
     * pipelines: the input pipeline folds it into a framework
     * {@link FilterRequest} and the output pipeline maps the result
     * page to the outbound response type. This is the primary entry
     * point for the typed-record Spring MVC controller surface.
     *
     * @param  filter The typed filter record.
     * @param  query  The combined page request and ordering bound
     *                from query parameters.
     * @return        The outbound response built from the result
     *                page.
     */
    default OUT findAllFiltered(final F filter, final FindAllQuery<M> query) {

        return Adaptable.adaptProcess(filter, findAllFilteredInputAdapters(), findAllFilteredOutputAdapters(),
            folded -> findModelPage(folded, query));
    }

    /**
     * Retrieves a filtered page of entities directly from a
     * framework {@link FilterRequest} and the supplied pagination
     * query, bypassing the typed-record surface. Intended for
     * programmatic callers (for example generated sub-resource
     * controllers that pin a relationship id criterion) that do
     * not bind the typed record from query parameters.
     *
     * @param  filter The structured predicate.
     * @param  query  The combined page request and ordering.
     * @return        The outbound response built from the result
     *                page.
     */
    default OUT findAllFiltered(final FilterRequest filter, final FindAllQuery<M> query) {

        final Page<M> page = findModelPage(filter, query);
        return findAllFilteredOutputAdapters().adapt(page).fold(Function.identity(), Function.identity());
    }

    /**
     * Convenience overload for callers that hold the page request
     * and ordering separately (typically generated sub-resource
     * controllers).
     *
     * @param  filter  The typed filter record.
     * @param  request The page request.
     * @param  order   The page ordering.
     * @return         The outbound response built from the
     *                 result page.
     */
    default OUT findAllFiltered(final F filter, final PageRequest request, final Order<M> order) {

        return findAllFiltered(filter, FindAllQuery.of(request, order));
    }

    /**
     * Convenience overload for callers that hold the structured
     * predicate, page request, and ordering separately.
     *
     * @param  filter  The structured predicate.
     * @param  request The page request.
     * @param  order   The page ordering.
     * @return         The outbound response built from the
     *                 result page.
     */
    default OUT findAllFiltered(final FilterRequest filter, final PageRequest request, final Order<M> order) {

        return findAllFiltered(filter, FindAllQuery.of(request, order));
    }
}
