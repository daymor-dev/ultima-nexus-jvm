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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import java.io.Serializable;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.FluentQuery;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment implementing the
 * framework paginated output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #findAll(FindAllQuery)} which routes the query through
 * Spring Data's
 * {@link JpaSpecificationExecutor#findBy(Specification, java.util.function.Function)}
 * fluent-query API for both offset and cursor modes. The fluent
 * query supports the {@code project(Collection<String>)} hook
 * which Spring Data translates into a JPA {@code EntityGraph}
 * hint on the underlying query so {@link FetchPlan#paths()} is
 * honoured uniformly across both modes — no separate code path is
 * needed for unfiltered vs filtered reads, and no hand-written
 * {@code @EntityGraph} annotations are required on individual
 * repository methods.
 * </p>
 *
 * <p>
 * To enable {@link FetchPlan} resolution, the implementing
 * repository overrides {@link #entityClass()} to return the
 * concrete entity class — generated repositories do this
 * automatically. When {@link #entityClass()} returns {@code null}
 * (the default), {@link FetchPlan#paths()} is silently ignored
 * and lazy loading remains the default.
 * </p>
 *
 * <p>
 * <strong>Type-name collision:</strong> framework {@code Page} and
 * {@code PageRequest} share simple names with Spring Data's
 * {@code org.springframework.data.domain.*} counterparts. Because
 * Java has no {@code import as}, framework types are imported (they
 * dominate signatures) and Spring Data types are referenced by
 * fully-qualified name in method bodies.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryFindAll<UUID, CompanyEntity> {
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
 * @see        OutputPortFindAll
 * @see        SpringDataPaginationBridge
 * @see        FetchPlanResolverHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindAll<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, JpaSpecificationExecutor<E>, OutputPortFindAll<I, E> {

    /**
     * Returns the entity class this fragment operates on, used to
     * resolve {@link FetchPlan} property paths against the JPA
     * metamodel for {@code MultipleBagFetchException} guarding and
     * Spring Data {@code project(Collection)} application.
     *
     * <p>
     * The default returns {@code null} — fetch plans are silently
     * ignored (lazy loading remains the default). Generated
     * repositories override this to return their entity class so
     * {@code ?expand=...} requests are honoured.
     * </p>
     *
     * @return The entity class, or {@code null} when fetch-plan
     *         resolution is disabled for this repository.
     */
    default @Nullable Class<E> entityClass() {

        return null;
    }

    /**
     * Returns the per-entity baseline fetch plan added to every
     * paginated read regardless of the request-supplied
     * {@link FetchPlan}.
     *
     * <p>
     * The default returns {@link FetchPlan#empty()}. Generated
     * repositories override this when the source entity declares
     * {@code @Queryable(defaultExpand = {...})} so a relationship
     * is always loaded eagerly without forcing every caller to
     * supply {@code ?expand=...}. Per-request paths union with the
     * baseline rather than overriding it.
     * </p>
     *
     * @return The baseline fetch plan, never {@code null}.
     */
    default FetchPlan defaultFetchPlan() {

        return FetchPlan.empty();
    }

    @Override
    default Page<E> findAll(final FindAllQuery<E> query) {

        return findAll(Specification.unrestricted(), query);
    }

    /**
     * Routes the given {@link Specification} through the same
     * fluent-query mechanism as {@link #findAll(FindAllQuery)},
     * honouring {@link FetchPlan} and offset / cursor pagination.
     *
     * <p>
     * This entry point is used by sub-resource endpoints (such as
     * the generated {@code @ManyToMany} find-linked controller) that
     * need to compose a runtime predicate (e.g. {@code linkedTo(ownerId)})
     * with the standard pagination + fetch-graph machinery without
     * round-tripping through a request-driven
     * {@code dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest}.
     * </p>
     *
     * @param  spec  The specification to apply. Use
     *               {@link Specification#unrestricted()} to match
     *               every row.
     * @param  query The page request, ordering, and fetch plan.
     * @return       A page of matching results; never {@code null}.
     */
    default Page<E> findAll(final Specification<E> spec, final FindAllQuery<E> query) {

        final Order<E> order = query.order();
        final PageRequest request = query.request();
        final FetchPlan combinedPlan = defaultFetchPlan().merge(query.fetchPlan());
        final Set<String> fetchProperties = FetchPlanResolverHolder.resolveProperties(entityClass(), combinedPlan);

        if (request instanceof final CursorPageRequest cursor) {

            final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(cursor, entityClass());
            final Limit limit = SpringDataPaginationBridge.toLimit(cursor);
            final org.springframework.data.domain.Sort sort = SpringDataPaginationBridge.toSpringSort(order);
            final Window<E> window = findBy(spec,
                fluentQuery -> applyFetch(fluentQuery, fetchProperties).sortBy(sort)
                    .limit(limit.max())
                    .scroll(position));
            return SpringDataPaginationBridge.fromWindow(window, cursor, entityClass());
        }
        final Pageable pageable = SpringDataPaginationBridge.toPageable(request, order);
        final org.springframework.data.domain.Page<E> springPage
            = findBy(spec, fluentQuery -> applyFetch(fluentQuery, fetchProperties).page(pageable));
        return SpringDataPaginationBridge.fromSpringPage(springPage, request);
    }

    private static <T> FluentQuery.FetchableFluentQuery<T> applyFetch(
        final FluentQuery.FetchableFluentQuery<T> fluentQuery, final Set<String> properties) {

        if (properties.isEmpty()) {

            return fluentQuery;
        }
        return fluentQuery.project(properties);
    }
}
