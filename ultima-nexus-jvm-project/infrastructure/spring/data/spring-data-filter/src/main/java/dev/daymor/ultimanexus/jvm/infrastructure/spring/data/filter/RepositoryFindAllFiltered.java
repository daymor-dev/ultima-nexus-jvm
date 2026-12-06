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
import org.springframework.data.repository.NoRepositoryBean;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.FetchPlanResolverHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.RepositoryFindAll;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.SpringDataPaginationBridge;

/**
 * Spring Data repository fragment implementing the filtered
 * paginated output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #findAll(FilterRequest, FindAllQuery)} which translates
 * the framework filter to a JPA {@link Specification} via
 * {@link FilterSpecificationBuilder} and delegates to the
 * fluent-query mechanism inherited from {@link RepositoryFindAll}
 * so the same {@link FetchPlan} resolution and offset / cursor
 * support apply uniformly to filtered reads.
 * </p>
 *
 * <p>
 * Implementing repositories may override {@link #customSpec()}
 * to layer a hand-rolled {@link Specification} (tenant scoping,
 * soft-delete filters, contextual access checks) on top of the
 * request-driven filter via {@link Specification#and(Specification)}.
 * The default returns {@code null}, leaving the request-driven
 * filter unchanged.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryFindAllFiltered<UUID, CompanyEntity> {
 *
 *     @Override
 *     default Specification<CompanyEntity> customSpec() {
 *
 *         return resolver.resolve();
 *     }
 *
 *     @Override
 *     default Class<CompanyEntity> entityClass() {
 *
 *         return CompanyEntity.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortFindAllFiltered
 * @see        FilterSpecificationBuilder
 * @see        RepositoryFindAll
 * @see        SpringDataPaginationBridge
 * @see        FetchPlanResolverHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindAllFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryFindAll<I, E>, OutputPortFindAllFiltered<I, E> {

    /**
     * Returns an optional hand-rolled {@link Specification} to
     * compose with the request-driven filter via
     * {@link Specification#and(Specification)}.
     *
     * <p>
     * The default returns {@code null} — no custom spec is
     * applied. Override this method (typically in generated code
     * delegating to a custom-spec resolver bean) to layer
     * tenant-scoping, soft-delete, or other contextual predicates
     * on every filtered query without expressing them as
     * {@link dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion}
     * values.
     * </p>
     *
     * @return The custom specification to compose, or {@code null}
     *         when no custom composition is needed.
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
    default Page<E> findAll(final FilterRequest filter, final FindAllQuery<E> query) {

        final Order<E> order = query.order();
        final Specification<E> spec
            = new FilterSpecificationBuilder<E>(inverseRegistry()).build(filter, customSpec(), order);
        return findAll(spec, query);
    }

    @Override
    default Page<E> findAll(final FindAllQuery<E> query) {

        return findAll(FilterRequest.empty(), query);
    }
}
