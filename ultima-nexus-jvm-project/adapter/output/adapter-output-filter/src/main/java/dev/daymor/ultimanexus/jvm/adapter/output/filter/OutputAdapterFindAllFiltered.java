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

package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for retrieving a page of {@link Identifiable}
 * models matching a structured filter from the persistence
 * layer.
 *
 * <p>
 * {@code OutputAdapterFindAllFiltered} implements
 * {@link OutputPortFindAllFiltered} and delegates to a
 * data-source-specific query via
 * {@link #findSourcePage(FilterRequest, FindAllQuery)}. Two
 * {@link Adaptable} pipelines convert the filter and query
 * before the call and the resulting source page after the call,
 * enabling type-safe mapping between the domain model and the
 * persistence representation.
 * </p>
 *
 * <p>
 * The filter and query are pair-wrapped internally via the
 * package-private {@link FilterPair} record so the
 * {@link Adaptable} chain carries a single value through both
 * the input pipeline and the model→source translation. The pair
 * never crosses the public API surface — callers only see
 * {@link FilterRequest} and {@link FindAllQuery} on the
 * {@link #findAll(FilterRequest, FindAllQuery)} entry point.
 * </p>
 *
 * {@snippet :
 * public class MyAdapter implements OutputAdapterFindAllFiltered<UUID, Long, CompanyEntity, Company> {
 *
 *     @Override
 *     public Page<CompanyEntity> findSourcePage(FilterRequest filter, FindAllQuery<CompanyEntity> query) {
 *
 *         return repository.findAll(filter, query);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortFindAllFiltered
 * @since              0.9.0
 */
public interface OutputAdapterFindAllFiltered<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortFindAllFiltered<I, M> {

    /**
     * Retrieves a page of source objects matching the given
     * filter, paging, and ordering from the data source.
     *
     * @param  filter The structured predicate translated to the
     *                source representation.
     * @param  query  The page request and ordering translated to
     *                the source representation.
     * @return        A page of source objects; never
     *                {@code null}.
     */
    Page<S> findSourcePage(FilterRequest filter, FindAllQuery<S> query);

    /**
     * Returns the input adapter pipeline that translates the
     * filter and query from the model representation to the
     * source representation.
     *
     * @return The input-side pipeline.
     */
    Adaptable<FilterPair<M>, FilterPair<S>, Page<M>> findAllFilteredInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting source page into a model page.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Page<S>, Page<M>, Page<M>> findAllFilteredOutputAdapters();

    @Override
    default Page<M> findAll(final FilterRequest filter, final FindAllQuery<M> query) {

        return Adaptable.adaptProcess(new FilterPair<>(filter, query), findAllFilteredInputAdapters(),
            findAllFilteredOutputAdapters(),
            sourceFiltered -> findSourcePage(sourceFiltered.filter(), sourceFiltered.query()));
    }
}
