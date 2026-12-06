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
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaDelete;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortDeleteFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment implementing the predicate-driven
 * bulk-delete output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #deleteAllFiltered(FilterRequest, BulkLimits)}. When
 * {@link #cascadingRelationships()} returns {@code false} (the
 * default) <em>and</em> the request carries no row bound, the
 * fragment issues a single {@code DELETE ... WHERE ...} statement
 * via JPA Criteria {@code CriteriaDelete} — fast, but it bypasses
 * cascade, orphan removal, and {@code @Pre*}/{@code @Post*}
 * callbacks; after the statement the persistence context is
 * cleared (Hibernate documented behaviour: {@code executeUpdate}
 * does not synchronise the context). When the entity has cascading
 * children, orphan removal, or lifecycle callbacks — or the request
 * is bounded ({@code ?limit=N&order=col}, which a single
 * {@code CriteriaDelete} cannot express — it loads the matching
 * rows ordered by the bound column, takes the first {@code N}, and
 * removes them one at a time so the cascade machinery runs and the
 * bound is honoured deterministically.
 * </p>
 *
 * <p>
 * Only scalar-path filter criteria are accepted on the
 * single-statement path; a criterion crossing a plural attribute
 * or naming an inverse relationship is rejected by
 * {@link FilteredWritePredicateBuilder}.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryDeleteFiltered<UUID, CompanyEntity> {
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
 * @see        OutputPortDeleteFiltered
 * @see        FilteredWritePredicateBuilder
 * @see        FilteredWriteExecutorHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryDeleteFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, OutputPortDeleteFiltered<I> {

    /**
     * Returns the entity class the delete targets — required so the
     * runtime can build a {@code CriteriaDelete} rooted on the
     * entity. Generated repositories override this to return the
     * {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    /**
     * Returns whether this entity has cascading children, orphan
     * removal, or {@code @Pre*}/{@code @Post*} lifecycle callbacks
     * that a single {@code DELETE ... WHERE ...} statement would
     * bypass. The default returns {@code false}.
     *
     * @return {@code true} when the entity needs the cascade-safe
     *         load-and-remove path.
     */
    default boolean cascadingRelationships() {

        return false;
    }

    @Override
    default BulkResult<I> deleteAllFiltered(final FilterRequest filter, final BulkLimits limits) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        return FilteredWriteExecutorHolder.execute(entityManager -> {

            if (cascadingRelationships() || bounds.isBounded()) {

                return deleteByLoadAndRemove(entityManager, filter, bounds, null);
            }
            return deleteBySingleStatement(entityManager, filter);
        });
    }

    /**
     * Deletes every matching row that {@code writableRows} also admits.
     *
     * <p>
     * The peer a persistence adapter calls for an entity whose rows belong to a
     * subject. The rows are loaded and removed one by one — as a delete by id
     * removes an owned row — so cascades and entity listeners still run, and the
     * narrowing joins the whole query as a conjunct, so no criterion of the
     * caller's filter reaches a row the caller may not change.
     * </p>
     *
     * {@snippet :
     *
     * BulkResult<UUID> result = repository.deleteAllFiltered(filter, limits, ownership.writable());
     * }
     *
     * @param  filter       the predicate selecting the rows to delete.
     * @param  limits       the bulk limits, including the optional row bound.
     * @param  writableRows the rows the caller may change at all.
     * @return              a filtered result carrying the affected-row count.
     */
    default BulkResult<I> deleteAllFiltered(
        final FilterRequest filter, final BulkLimits limits, final Specification<E> writableRows) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        return FilteredWriteExecutorHolder
            .execute(entityManager -> deleteByLoadAndRemove(entityManager, filter, bounds, writableRows));
    }

    private BulkResult<I> deleteBySingleStatement(final EntityManager entityManager, final FilterRequest filter) {

        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaDelete<E> delete = builder.createCriteriaDelete(entityClass());
        final Root<E> root = delete.from(entityClass());
        final Predicate predicate = FilteredWritePredicateBuilder.build(filter, root, builder);

        if (predicate != null) {

            delete.where(predicate);
        }
        final int affected = entityManager.createQuery(delete).executeUpdate();
        entityManager.flush();
        entityManager.clear();
        return BulkResult.filtered(affected);
    }

    private BulkResult<I> deleteByLoadAndRemove(
        final EntityManager entityManager, final FilterRequest filter, final FilteredWriteBounds bounds,
        final @Nullable Specification<E> writableRows) {

        final List<E> rows
            = FilteredWriteRowLoader.loadWithin(entityManager, entityClass(), filter, bounds, writableRows);

        for (final E row: rows) {

            entityManager.remove(row);
        }
        entityManager.flush();
        return BulkResult.filtered(rows.size());
    }
}
