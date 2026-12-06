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

package dev.daymor.ultimanexus.jvm.adapter.output.pagination;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for retrieving a page of {@link Identifiable}
 * models from the persistence layer.
 *
 * <p>
 * {@code OutputAdapterFindAll} implements
 * {@link OutputPortFindAll} and delegates to a
 * data-source-specific query via {@link #findSourcePage}. An
 * {@link Adaptable} pipeline converts the {@link FindAllQuery}
 * to its source-side representation before the call and the
 * resulting source page after the call, enabling type-safe
 * mapping between the domain model and the persistence
 * representation.
 * </p>
 *
 * <p>
 * Implementations are expected to honour
 * {@link PageRequest#requestTotal()} by skipping the count query
 * when {@code false}, and to preserve
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.CursoredPage}
 * semantics when the source page is cursor-mode. The
 * {@link FindAllQuery#fetchPlan()} carrier propagates through to
 * the source-side query so the persistence layer can apply the
 * fetch graph.
 * </p>
 *
 * {@snippet :
 * public class MyAdapter implements OutputAdapterFindAll<UUID, Long, CompanyEntity, Company> {
 *
 *     @Override
 *     public Page<CompanyEntity> findSourcePage(FindAllQuery<CompanyEntity> sourceQuery) {
 *
 *         return repository.findAll(sourceQuery);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortFindAll
 * @since              0.9.0
 */
public interface OutputAdapterFindAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortFindAll<I, M> {

    /**
     * Retrieves a page of source objects matching the given query
     * from the data source.
     *
     * @param  sourceQuery The {@link FindAllQuery} translated to
     *                     the source representation.
     * @return             A page of source objects; never
     *                     {@code null}.
     */
    Page<S> findSourcePage(FindAllQuery<S> sourceQuery);

    /**
     * Returns the input adapter pipeline that translates the
     * {@link FindAllQuery} from the model representation to the
     * source representation.
     *
     * @return The input-side pipeline.
     */
    Adaptable<FindAllQuery<M>, FindAllQuery<S>, Page<M>> findAllInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting source page into a model page.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Page<S>, Page<M>, Page<M>> findAllOutputAdapters();

    @Override
    default Page<M> findAll(final FindAllQuery<M> query) {

        return Adaptable.adaptProcess(query, findAllInputAdapters(), findAllOutputAdapters(), this::findSourcePage);
    }
}
