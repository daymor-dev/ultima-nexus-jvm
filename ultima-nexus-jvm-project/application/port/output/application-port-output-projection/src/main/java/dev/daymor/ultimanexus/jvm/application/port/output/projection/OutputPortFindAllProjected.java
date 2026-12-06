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

package dev.daymor.ultimanexus.jvm.application.port.output.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for retrieving a page of projected views of an
 * entity.
 *
 * <p>
 * {@code OutputPortFindAllProjected} is the outbound contract the
 * application layer uses to load a page of an entity's rows
 * narrowed to a {@link Projection} record {@code P}. The same
 * {@link FindAllQuery} carrier as the full read drives the page
 * request, ordering, and filter — only the row shape changes:
 * the returned {@link Page} carries {@code P} instances instead
 * of entities. Because a projection that traverses a singular
 * relationship is its own fetch plan, the carrier's
 * {@link FindAllQuery#fetchPlan()} is unused on this port — the
 * generated query already joins exactly the relationships the
 * projection's components reach.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanySummaryRepository
 *     extends OutputPortFindAllProjected<UUID, CompanyEntity, CompanySummary>, Repository<CompanyEntity, UUID> {
 *     // Default method provided by the Spring Data adapter runs
 *     // SELECT new com.example.CompanySummary(c.id, c.name) FROM
 *     // CompanyEntity c [WHERE <filter>] with the page request
 *     // and ordering applied.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the
 *             projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        FindAllQuery
 * @see        Page
 * @see        PageRequest
 * @see        Projection
 * @since      0.9.0
 */
public interface OutputPortFindAllProjected<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    P extends Projection<M>> {

    /**
     * Retrieves a page of projected views matching the given
     * query.
     *
     * <p>
     * Implementations honour {@link PageRequest#requestTotal()}
     * by skipping the count query when {@code false}. The
     * carrier's {@link FindAllQuery#fetchPlan()} is ignored —
     * the generated projection query joins exactly the singular
     * relationships its components reach.
     * </p>
     *
     * @param  query The page request, ordering, and filter.
     * @return       A page of projection records; never
     *               {@code null}. May be empty.
     */
    Page<P> findAllProjected(FindAllQuery<M> query);
}
