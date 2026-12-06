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
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.KeysetScrollPosition;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.query.KeysetScrollSpecification;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistry;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.SpringDataPaginationBridge;

/**
 * Vendor-isolated runtime resolver that executes ad-hoc
 * {@code ?fields=} projection queries via the JPA Criteria API,
 * returning {@link LinkedHashMap}-shaped tuple rows whose keys
 * preserve the order the request supplied.
 *
 * <p>
 * Mirrors {@link ProjectionCriteriaSupport} for typed projections
 * but targets {@link Tuple} instead of a constructor-expression
 * record class — this is the resolver pair the
 * {@code ?fields=id,name,company.name} syntax compiles to. Both
 * resolvers share the same underlying machinery (left-join
 * building, sort + keyset wiring, count query) via
 * package-private helpers on {@link ProjectionCriteriaSupport}.
 * Cursor pagination uses {@link KeysetExtractor#forMap()} to
 * read keyset values from the result map.
 * </p>
 *
 * <p>
 * Each {@link ProjectionLeafRegistry.Registration} contributes
 * one selection to the query, aliased by the request-supplied
 * field name (the camelCase or dotted spelling, whichever the
 * caller used). Joins are opened once per dotted prefix in the
 * union of every registration's
 * {@link ProjectionLeafRegistry.Registration#joinPaths()}, so a
 * field name like {@code company.headquarters.name} contributes
 * both {@code company} and {@code company.headquarters} as
 * {@link jakarta.persistence.criteria.JoinType#LEFT LEFT JOIN}s
 * and rows whose nullable {@code *ToOne} target is {@code null}
 * are preserved in the page.
 * </p>
 *
 * <p>
 * Stateless and thread-safe — instantiate one per Spring
 * application context and inject as a {@code @Bean}; the
 * {@link EntityManager} is supplied per call by the caller
 * (typically the controller-bound resolver bean).
 * </p>
 *
 * {@snippet :
 *
 * Page<Map<String, Object>> page
 *     = onTheFlyProjectionResolver.findAll(em, CompanyEntity.class, registrations, filterSpec, query);
 *
 * Optional<Map<String, Object>> one = onTheFlyProjectionResolver.findById(em, CompanyEntity.class, registrations, id);
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionCriteriaSupport
 * @see    ProjectionLeafRegistry
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports"
})
public final class OnTheFlyProjectionResolver {

    /** Identity property name used by {@link #findById}. */
    private static final String ID_PROPERTY = "id";

    /** Argument name used by the {@code Objects.requireNonNull(rootClass, ...)} guards. */
    private static final String ROOT_CLASS_ARG = "rootClass";

    /** Argument name used by the {@code Objects.requireNonNull(registrations, ...)} guards. */
    private static final String REGISTRATIONS_ARG = "registrations";

    /**
     * Loads one ad-hoc projected row for the entity with the
     * given identifier.
     *
     * @param  em            the active {@link EntityManager}.
     * @param  rootClass     the entity class to project from.
     * @param  registrations the resolved field-name →
     *                       registration map (insertion order
     *                       drives the result map's key order).
     * @param  id            the identifier of the entity to
     *                       project.
     * @param  <I>           the identifier type.
     * @param  <E>           the entity type.
     * @return               an {@link Optional} carrying the
     *                       row when it exists.
     */
    public <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> Optional<Map<String, Object>>
        findById(
            final EntityManager em, final Class<E> rootClass,
            final Map<String, ProjectionLeafRegistry.Registration> registrations, final I id) {

        return findById(em, rootClass, registrations, id, null);
    }

    /**
     * Loads one ad-hoc projected row for the entity with the given identifier,
     * when the row is inside the given scope.
     *
     * <p>
     * A row outside the scope is reported exactly as an absent identifier is,
     * so the caller cannot tell a row it may not read from one that does not
     * exist. The scope is joined to the identifier in the statement that reads
     * the row, not checked afterwards.
     * </p>
     *
     * @param  em            the active {@link EntityManager}.
     * @param  rootClass     the entity class to project from.
     * @param  registrations the resolved field-name →
     *                       registration map (insertion order
     *                       drives the result map's key order).
     * @param  id            the identifier of the entity to
     *                       project.
     * @param  scope         the rows the caller may read, or {@code null}
     *                       for an entity whose rows are not narrowed.
     * @param  <I>           the identifier type.
     * @param  <E>           the entity type.
     * @return               an {@link Optional} carrying the
     *                       row when it exists inside the scope.
     */
    public <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> Optional<Map<String, Object>>
        findById(
            final EntityManager em, final Class<E> rootClass,
            final Map<String, ProjectionLeafRegistry.Registration> registrations, final I id,
            final @Nullable Specification<E> scope) {

        Objects.requireNonNull(em, "em");
        Objects.requireNonNull(rootClass, ROOT_CLASS_ARG);
        Objects.requireNonNull(registrations, REGISTRATIONS_ARG);
        Objects.requireNonNull(id, "id");
        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        final Root<E> root = cq.from(rootClass);
        final Map<String, From<?, ?>> joins
            = ProjectionCriteriaSupport.createLeftJoins(root, joinPathsOf(registrations));
        cq.select(cb.tuple(selections(root, joins, registrations)));
        ProjectionCriteriaSupport.applySpec(byIdWithin(id, scope), root, cq, cb);
        return em.createQuery(cq).getResultList().stream().findFirst().map(OnTheFlyProjectionResolver::tupleToMap);
    }

    /**
     * Builds the specification selecting one row by identifier, inside the given scope when there is one.
     *
     * <p>
     * An entity whose rows are not narrowed has no scope, and Spring Data JPA 4 refuses a {@code null} operand of
     * {@code and}, so the identifier alone is the specification then.
     * </p>
     *
     * @param  id    the identifier.
     * @param  scope the rows the caller may read, or {@code null}.
     * @param  <E>   the entity type.
     * @return       the specification the lookup runs with.
     */
    static <E> Specification<E> byIdWithin(final Object id, final @Nullable Specification<E> scope) {

        final Specification<E> byId = (row, query, builder) -> builder.equal(row.get(ID_PROPERTY), id);

        if (scope == null) {

            return byId;
        }
        return byId.and(scope);
    }

    /**
     * Loads a page of ad-hoc projected rows matching the given
     * query and optional caller-supplied {@link Specification}.
     *
     * <p>
     * Branches on {@link FindAllQuery#request()} mode: offset-mode
     * runs a paginated tuple query plus a sibling
     * {@code SELECT count(*)} when totals are requested;
     * cursor-mode layers Spring Data 4's
     * {@link KeysetScrollSpecification} keyset-predicate and
     * augmented {@link Sort} onto the same Criteria query, then
     * extracts each row's cursor via {@link KeysetExtractor#forMap()}.
     * </p>
     *
     * @param  em            the active {@link EntityManager}.
     * @param  rootClass     the entity class to project from.
     * @param  registrations the resolved field-name →
     *                       registration map.
     * @param  spec          the caller-supplied filter spec, or
     *                       {@code null} for an unfiltered read.
     * @param  query         the page request, ordering, and
     *                       filter carrier.
     * @param  <I>           the identifier type.
     * @param  <E>           the entity type.
     * @return               a framework {@link Page} of map rows.
     */
    public <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> Page<Map<String, Object>> findAll(
            final EntityManager em, final Class<E> rootClass,
            final Map<String, ProjectionLeafRegistry.Registration> registrations, final @Nullable Specification<E> spec,
            final FindAllQuery<E> query) {

        Objects.requireNonNull(em, "em");
        Objects.requireNonNull(rootClass, ROOT_CLASS_ARG);
        Objects.requireNonNull(registrations, REGISTRATIONS_ARG);
        Objects.requireNonNull(query, "query");
        final PageRequest request = query.request();

        if (request instanceof final CursorPageRequest cursor) {

            return loadCursor(em, rootClass, registrations, spec, cursor, query.order());
        }
        return loadOffset(em, rootClass, registrations, spec, query);
    }

    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> Page<Map<String, Object>> loadOffset(
            final EntityManager em, final Class<E> rootClass,
            final Map<String, ProjectionLeafRegistry.Registration> registrations, final @Nullable Specification<E> spec,
            final FindAllQuery<E> query) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        final Root<E> root = cq.from(rootClass);
        final Map<String, From<?, ?>> joins
            = ProjectionCriteriaSupport.createLeftJoins(root, joinPathsOf(registrations));
        cq.select(cb.tuple(selections(root, joins, registrations)));
        ProjectionCriteriaSupport.applySpec(spec, root, cq, cb);
        ProjectionCriteriaSupport.applySort(cq, cb, root, joins,
            SpringDataPaginationBridge.toSpringSort(query.order()));
        final PageRequest request = query.request();
        final Pageable pageable = SpringDataPaginationBridge.toPageable(request, query.order());
        final TypedQuery<Tuple> typed = em.createQuery(cq);
        typed.setFirstResult((int) pageable.getOffset());
        typed.setMaxResults(pageable.getPageSize());
        final List<Map<String, Object>> content = mapRows(typed.getResultList());
        final org.springframework.data.domain.Page<Map<String, Object>> springPage;

        if (request.requestTotal()) {

            final long total = countMatching(em, rootClass, registrations, spec);
            springPage = new PageImpl<>(content, pageable, total);
        } else {

            springPage = new PageImpl<>(content, pageable, content.size());
        }
        return SpringDataPaginationBridge.fromSpringPage(springPage, request);
    }

    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> Page<Map<String, Object>> loadCursor(
            final EntityManager em, final Class<E> rootClass,
            final Map<String, ProjectionLeafRegistry.Registration> registrations, final @Nullable Specification<E> spec,
            final CursorPageRequest cursor, final Order<E> order) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        final Root<E> root = cq.from(rootClass);
        final Map<String, From<?, ?>> joins
            = ProjectionCriteriaSupport.createLeftJoins(root, joinPathsOf(registrations));
        cq.select(cb.tuple(selections(root, joins, registrations)));
        final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(cursor, rootClass);
        final Sort baseSort = SpringDataPaginationBridge.toSpringSort(order);
        final JpaEntityInformation<E, ?> entityInfo = ProjectionCriteriaSupport.entityInformation(em, rootClass);
        final Sort scrollSort = KeysetScrollSpecification.createSort(position, baseSort, entityInfo);
        final KeysetScrollSpecification<E> keysetSpec = new KeysetScrollSpecification<>(position, baseSort, entityInfo);
        final List<Specification<E>> composed = new ArrayList<>(2);

        if (spec != null) {

            composed.add(spec);
        }
        composed.add(keysetSpec);
        ProjectionCriteriaSupport.applySpec(Specification.allOf(composed), root, cq, cb);
        ProjectionCriteriaSupport.applySort(cq, cb, root, joins, scrollSort);
        final Limit limit = SpringDataPaginationBridge.toLimit(cursor);
        final TypedQuery<Tuple> typed = em.createQuery(cq);
        typed.setMaxResults(limit.max());
        final List<Map<String, Object>> raw = mapRows(typed.getResultList());
        final List<Map<String, Object>> content;

        if (position.scrollsBackward()) {

            content = new ArrayList<>(raw);
            Collections.reverse(content);
        } else {

            content = raw;
        }
        return ProjectionCriteriaSupport.cursorPage(content, scrollSort, cursor, KeysetExtractor.forMap(), rootClass);
    }

    private static <I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> long countMatching(
        final EntityManager em, final Class<E> rootClass,
        final Map<String, ProjectionLeafRegistry.Registration> registrations, final @Nullable Specification<E> spec) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        final Root<E> root = cq.from(rootClass);
        ProjectionCriteriaSupport.createLeftJoins(root, joinPathsOf(registrations));
        cq.select(cb.count(root));
        ProjectionCriteriaSupport.applySpec(spec, root, cq, cb);
        return em.createQuery(cq).getSingleResult();
    }

    private static Set<String> joinPathsOf(final Map<String, ProjectionLeafRegistry.Registration> registrations) {

        final Set<String> joins = new LinkedHashSet<>();

        for (final ProjectionLeafRegistry.Registration registration: registrations.values()) {

            joins.addAll(registration.joinPaths());
        }
        return joins;
    }

    private static <E> Selection<?>[] selections(
        final Root<E> root, final Map<String, From<?, ?>> joins,
        final Map<String, ProjectionLeafRegistry.Registration> registrations) {

        final Selection<?>[] selections = new Selection<?>[registrations.size()];
        int idx = 0;

        for (final Map.Entry<String, ProjectionLeafRegistry.Registration> entry: registrations.entrySet()) {

            final Path<?> path = ProjectionCriteriaSupport.pathFor(root, joins, entry.getValue().selectExpression());
            selections[idx] = path.alias(entry.getKey());
            idx++;
        }
        return selections;
    }

    private static List<Map<String, Object>> mapRows(final List<Tuple> tuples) {

        final List<Map<String, Object>> rows = new ArrayList<>(tuples.size());

        for (final Tuple tuple: tuples) {

            rows.add(tupleToMap(tuple));
        }
        return rows;
    }

    private static Map<String, Object> tupleToMap(final Tuple tuple) {

        final List<TupleElement<?>> elements = tuple.getElements();
        final Map<String, Object> row = new LinkedHashMap<>(elements.size());

        for (int idx = 0; idx < elements.size(); idx++) {

            row.put(elements.get(idx).getAlias(), tuple.get(idx));
        }
        return row;
    }
}
