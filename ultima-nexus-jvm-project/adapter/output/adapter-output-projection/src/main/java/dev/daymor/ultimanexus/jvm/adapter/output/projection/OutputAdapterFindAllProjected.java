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

package dev.daymor.ultimanexus.jvm.adapter.output.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for loading a page of projected views of an
 * entity from the persistence layer.
 *
 * <p>
 * {@code OutputAdapterFindAllProjected} implements
 * {@link OutputPortFindAllProjected} and delegates straight to a
 * data-source-specific page query via
 * {@link #findSourceProjectionPage(FindAllQuery)}. As with the
 * by-id adapter there is no {@code Adaptable} pipeline and no
 * source-to-model mapping — a {@link Projection} record is the
 * query's row shape and the wire shape, and the carrier's
 * {@link FindAllQuery#fetchPlan()} is unused because a projection
 * that traverses a singular relationship is its own fetch plan.
 * </p>
 *
 * {@snippet :
 * public class MyProjectedAdapter implements OutputAdapterFindAllProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     public Page<CompanySummary> findSourceProjectionPage(FindAllQuery<CompanyEntity> query) {
 *
 *         return repository.findAllProjected(query);
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllProjected
 * @since      0.9.0
 */
public interface OutputAdapterFindAllProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends OutputPortFindAllProjected<I, M, P> {

    /**
     * Retrieves a page of projected views matching the given
     * query from the data source.
     *
     * @param  query The page request, ordering, and filter.
     * @return       A page of projection records; never
     *               {@code null}.
     */
    Page<P> findSourceProjectionPage(FindAllQuery<M> query);

    @Override
    default Page<P> findAllProjected(final FindAllQuery<M> query) {

        return findSourceProjectionPage(query);
    }
}
