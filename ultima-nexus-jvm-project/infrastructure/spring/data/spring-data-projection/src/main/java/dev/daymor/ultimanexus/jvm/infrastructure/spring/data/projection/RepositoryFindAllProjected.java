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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection;

import java.io.Serializable;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment exposing the
 * framework's paginated projected output port.
 *
 * <p>
 * {@code RepositoryFindAllProjected} declares
 * {@link #findAllProjected(dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery)}
 * as a contract; the <em>generated</em> repository for each
 * projection supplies the implementation, translating the
 * framework {@code FindAllQuery} (page request, ordering, optional
 * filter) into a {@code @Query}-annotated JPQL constructor
 * expression — {@code SELECT new com.example.CompanySummary(c.id,
 * c.name) FROM CompanyEntity c [WHERE <filter>]} — paired with a
 * Spring Data {@code Pageable} and bridging the result back to the
 * framework {@code Page}. Because a projection whose components
 * reach into a singular relationship already implies the join, the
 * carrier's {@code FetchPlan} is unused on this fragment.
 * </p>
 *
 * {@snippet :
 * public interface CompanySummaryRepository extends RepositoryFindAllProjected<UUID, CompanyEntity, CompanySummary> {
 *     // Default method generated alongside the repository
 *     // converts FindAllQuery to a Pageable, runs
 *     // SELECT new com.example.CompanySummary(c.id, c.name) FROM CompanyEntity c,
 *     // and bridges the Spring Data Page<CompanySummary> back to
 *     // the framework Page.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type the projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllProjected
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindAllProjected<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>,
    P extends Projection<E>> extends Repository<E, I>, OutputPortFindAllProjected<I, E, P> {

    // The generated repository implements findAllProjected(FindAllQuery) via a @Query JPQL constructor expression.
}
