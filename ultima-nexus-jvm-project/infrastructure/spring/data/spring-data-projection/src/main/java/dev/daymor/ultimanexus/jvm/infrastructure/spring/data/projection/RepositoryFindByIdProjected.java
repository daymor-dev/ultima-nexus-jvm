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
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment exposing the
 * framework's by-id projected output port.
 *
 * <p>
 * {@code RepositoryFindByIdProjected} declares
 * {@link #findByIdProjected(Comparable)} as a contract; the
 * <em>generated</em> repository for each projection supplies the
 * implementation as a {@code @Query}-annotated JPQL constructor
 * expression — {@code SELECT new com.example.CompanySummary(c.id,
 * c.name) FROM CompanyEntity c WHERE c.id = :id} — so exactly the
 * columns the projection's components name are selected and no
 * over-fetching occurs. Spring Data cannot derive this method
 * from its name because the result type is a constructor-expression
 * projection rather than the entity or a property; the explicit
 * query is therefore mandatory on the concrete repository.
 * </p>
 *
 * {@snippet :
 * public interface CompanySummaryRepository extends RepositoryFindByIdProjected<UUID, CompanyEntity, CompanySummary> {
 *
 *     @Override
 *     @Query("SELECT new com.example.CompanySummary(c.id, c.name) FROM CompanyEntity c WHERE c.id = :id")
 *     Optional<CompanySummary> findByIdProjected(@Param("id") UUID id);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type the projection views.
 * @param  <P> The {@link Projection} record returned in place of
 *             the entity.
 * @author     Malcolm Rozé
 * @see        OutputPortFindByIdProjected
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindByIdProjected<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>,
    P extends Projection<E>> extends Repository<E, I>, OutputPortFindByIdProjected<I, E, P> {

    // The generated repository overrides findByIdProjected(I) with a @Query-annotated JPQL constructor expression.
}
