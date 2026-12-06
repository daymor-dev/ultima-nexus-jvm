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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.io.Serializable;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment implementing the filter-aware
 * count output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #count(FilterRequest)} which translates the framework
 * filter to a JPA {@link Specification} via
 * {@link FilterSpecificationBuilder} and delegates to
 * {@link JpaSpecificationExecutor#count(Specification)}. The
 * unfiltered {@code count()} verb stays bound to Spring Data's
 * derived {@code count()} on the underlying {@code JpaRepository},
 * so requests for the total row count avoid building a no-op
 * {@link Specification}.
 * </p>
 *
 * <p>
 * Implementing repositories may override {@link #customSpec()} to
 * layer a hand-rolled {@link Specification} (tenant scoping,
 * soft-delete filters, contextual access checks) on top of the
 * request-driven filter via
 * {@link Specification#and(Specification)}. The default returns
 * {@code null}, leaving the request-driven filter unchanged.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryCountFiltered<UUID, CompanyEntity> {
 *
 *     @Override
 *     default Specification<CompanyEntity> customSpec() {
 *
 *         return resolver.resolve();
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortCountFiltered
 * @see        FilterSpecificationBuilder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryCountFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, OutputPortCountFiltered<I>, JpaSpecificationExecutor<E> {

    /**
     * Returns an optional hand-rolled {@link Specification} to
     * compose with the request-driven filter via
     * {@link Specification#and(Specification)}. The default
     * returns {@code null} — no custom spec is applied.
     *
     * @return The custom specification to compose, or
     *         {@code null} when no custom composition is needed.
     */
    default @Nullable Specification<E> customSpec() {

        return null;
    }

    /**
     * Returns the per-entity {@link InverseRelationshipRegistry}
     * the {@link FilterSpecificationBuilder} consults so that
     * filter criteria whose first dotted-path segment names an
     * inverse relationship compile to {@code EXISTS} subqueries
     * rooted at the registered owning-side entity.
     *
     * <p>
     * The default returns {@link InverseRelationshipRegistry#empty()}
     * — appropriate for entities whose generated query config
     * declares no inverse-side filter paths. Generated
     * repositories override this to return their per-entity
     * {@code {Entity}InverseRegistry.INSTANCE} constant.
     * </p>
     *
     * @return The inverse-relationship registry; never
     *         {@code null}.
     */
    default InverseRelationshipRegistry inverseRegistry() {

        return InverseRelationshipRegistry.empty();
    }

    @Override
    default long count(final FilterRequest filter) {

        final Specification<E> spec = new FilterSpecificationBuilder<E>(inverseRegistry()).build(filter, customSpec());
        return count(spec);
    }

    @Override
    long count();
}
