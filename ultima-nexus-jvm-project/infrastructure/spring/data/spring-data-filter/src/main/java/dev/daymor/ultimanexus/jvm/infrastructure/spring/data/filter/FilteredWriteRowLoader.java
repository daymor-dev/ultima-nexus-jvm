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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Loads the rows a predicate-driven filtered write will operate on,
 * applying the per-request {@link FilteredWriteBounds} ordering and
 * row bound.
 *
 * <p>
 * Used by the load-then-modify path of the filtered-write repository
 * fragments — always for {@code UPDATE_FILTERED}, and for
 * {@code DELETE_FILTERED} / {@code PATCH_FILTERED} whenever a
 * single-statement {@code CriteriaDelete} / {@code CriteriaUpdate}
 * cannot be used (a cascading entity, a non-flattenable patch, or a
 * bounded write, since neither statement can portably carry a
 * {@code LIMIT}). When {@link FilteredWriteBounds#isBounded()}, the
 * query orders by {@link FilteredWriteBounds#orderBy()} ascending and
 * caps the result with {@code setMaxResults}, so "affect the N oldest
 * rows" is deterministic.
 * </p>
 *
 * <p>
 * The ordering attribute is resolved as a (possibly dotted) scalar
 * path against the entity root, matching how
 * {@code RepositoryPatchFiltered} resolves assignment paths. An
 * attribute name that does not resolve is rejected with an
 * {@link InvalidInputException} so the web layer maps it to HTTP 400.
 * The class is stateless and thread-safe.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FilteredWriteBounds
 * @see    FilteredWritePredicateBuilder
 * @since  0.9.0
 */
public final class FilteredWriteRowLoader {

    private FilteredWriteRowLoader() {

        // Not instantiable
    }

    /**
     * Loads every row matching {@code filter}, ordered by
     * {@code bounds.orderBy()} ascending when a row bound is present,
     * capped to {@code bounds.limit()} when bounded.
     *
     * @param  <E>                   the entity type.
     * @param  entityManager         the transaction-aware entity
     *                               manager; never {@code null}.
     * @param  entityClass           the entity class; never
     *                               {@code null}.
     * @param  filter                the filter request; never
     *                               {@code null}.
     * @param  bounds                the per-request bounds; never
     *                               {@code null}.
     * @return                       the matching rows, ordered and
     *                               capped per {@code bounds}.
     * @throws InvalidInputException when {@code bounds.orderBy()}
     *                               does not resolve to a scalar
     *                               path on the entity.
     */
    public static <E> List<E> load(
        final EntityManager entityManager, final Class<E> entityClass, final FilterRequest filter,
        final FilteredWriteBounds bounds) {

        return loadWithin(entityManager, entityClass, filter, bounds, null);
    }

    /**
     * Loads the matching rows, narrowed by {@code writableRows} when one is given.
     *
     * <p>
     * The narrowing is a conjunct of the whole query rather than one more
     * criterion inside the caller's filter: a filter combining its criteria with
     * {@code OR} would otherwise let any one of them reach rows outside it.
     * </p>
     *
     * @param  <E>           the entity type.
     * @param  entityManager the transaction-aware entity manager.
     * @param  entityClass   the entity class.
     * @param  filter        the filter request.
     * @param  bounds        the per-request bounds.
     * @param  writableRows  the rows the write may reach, or {@code null} when it
     *                       may reach every row the filter matches.
     * @return               the matching rows.
     */
    static <E> List<E> loadWithin(
        final EntityManager entityManager, final Class<E> entityClass, final FilterRequest filter,
        final FilteredWriteBounds bounds, final @Nullable Specification<E> writableRows) {

        Objects.requireNonNull(entityManager, "entityManager");
        Objects.requireNonNull(entityClass, "entityClass");
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(bounds, "bounds");

        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<E> query = builder.createQuery(entityClass);
        final Root<E> root = query.from(entityClass);
        final Predicate predicate
            = narrowed(FilteredWritePredicateBuilder.build(filter, root, builder), writableRows, root, query, builder);

        if (predicate != null) {

            query.where(predicate);
        }
        final String orderBy = bounds.orderBy();

        if (orderBy != null) {

            query.orderBy(builder.asc(resolveOrderPath(root, orderBy)));
        }
        final TypedQuery<E> typed = entityManager.createQuery(query.select(root));
        final Integer limit = bounds.limit();

        if (limit != null) {

            typed.setMaxResults(limit);
        }
        return typed.getResultList();
    }

    private static <E> @Nullable Predicate narrowed(
        final @Nullable Predicate filtered, final @Nullable Specification<E> writableRows, final Root<E> root,
        final CriteriaQuery<E> query, final CriteriaBuilder builder) {

        final List<Predicate> conjuncts = new ArrayList<>(2);

        if (filtered != null) {

            conjuncts.add(filtered);
        }

        if (writableRows != null) {

            final Predicate scope = writableRows.toPredicate(root, query, builder);

            if (scope != null) {

                conjuncts.add(scope);
            }
        }
        return conjunction(conjuncts, builder);
    }

    private static @Nullable Predicate conjunction(final List<Predicate> conjuncts, final CriteriaBuilder builder) {

        return switch (conjuncts.size()) {

            case 0 -> null;
            case 1 -> conjuncts.getFirst();
            default -> builder.and(conjuncts.toArray(Predicate[]::new));
        };
    }

    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    private static Path resolveOrderPath(final Root<?> root, final String dottedPath) {

        final String[] segments = dottedPath.split("\\.");
        Path path = root;

        try {

            for (final String segment: segments) {

                path = path.get(segment);
            }
        } catch (final IllegalArgumentException | IllegalStateException | PersistenceException cause) {

            throw new InvalidInputException(
                "?order=" + dottedPath + " is not a valid scalar attribute of the entity for a bounded write", cause);
        }
        return path;
    }
}
