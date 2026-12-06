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
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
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
import org.springframework.data.jpa.repository.support.JpaEntityInformationSupport;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.CursorIdCodecHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.SpringDataPaginationBridge;

/**
 * Vendor-isolated runtime helper that executes projection queries
 * via the JPA Criteria API, preserving full filter parity with
 * the framework's regular filtered repositories.
 *
 * <p>
 * Generated {@code {Projection}RepositoryImpl} fragments delegate
 * to this helper rather than embedding Criteria-API calls directly,
 * keeping the generated code small and concentrating the
 * vendor-specific machinery in one place. The helper:
 * </p>
 * <ul>
 * <li>builds a Criteria query targeting the projection record,
 * rooted at the entity, with one {@link JoinType#LEFT} join per
 * declared singular relationship — so rows whose nullable
 * {@code *ToOne} target is {@code null} are preserved in the
 * page;</li>
 * <li>composes the row-wise projection via
 * {@link CriteriaBuilder#construct(Class, Selection[])} so only
 * the columns the projection record names are selected (no
 * over-fetching);</li>
 * <li>composes any caller-supplied {@link Specification} via
 * {@code spec.toPredicate(root, cq, cb)}, keeping byte-identical
 * semantics with {@code RepositoryFindAllFiltered} on the regular
 * read path;</li>
 * <li>supports both pagination modes uniformly: offset-mode
 * requests issue a sibling {@code SELECT count(*)} when totals are
 * requested, and cursor-mode requests layer Spring Data 4's
 * {@link KeysetScrollSpecification} keyset predicate + augmented
 * sort onto the same Criteria query.</li>
 * </ul>
 *
 * {@snippet :
 *
 * Page<CompanySummary> page = ProjectionCriteriaSupport.findAll(em, plan, filterSpecification, ownerScope, query);
 *
 * Optional<CompanySummary> one = ProjectionCriteriaSupport.findById(em, plan, id, ownerScope);
 * }
 *
 * @author Malcolm Rozé
 * @see    ProjectionPlan
 * @see    KeysetScrollSpecification
 * @see    SpringDataPaginationBridge
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.CouplingBetweenObjects", "PMD.ExcessiveImports", "PMD.TooManyMethods", "PMD.UseVarargs",
    "PMD.AvoidLiteralsInIfCondition"
})
public final class ProjectionCriteriaSupport {

    /** Alias used as the first segment of a root-rooted column path (compiled by the resolver to {@code "c"}). */
    static final String ROOT_ALIAS = "c";

    /** Path-segment separator used by the select expressions. */
    static final String PATH_SEPARATOR = "\\.";

    /** Argument name used by the {@code Objects.requireNonNull(plan, ...)} guards. */
    private static final String PLAN_ARG = "plan";

    private ProjectionCriteriaSupport() {

        // Not instantiable
    }

    /**
     * Loads one projected row for the entity with the given
     * identifier, when the row is inside the given scope.
     *
     * <p>
     * A row outside the scope is reported exactly as an absent
     * identifier is, so the caller cannot tell a row it may not read
     * from one that does not exist. The scope is joined to the
     * identifier in the statement that reads the row, not checked
     * afterwards.
     * </p>
     *
     * {@snippet :
     *
     * Optional<CompanySummary> one = ProjectionCriteriaSupport.findById(em, plan, id, ownerScope);
     * }
     *
     * @param  em    The active {@link EntityManager}.
     * @param  plan  The projection plan.
     * @param  id    The identifier of the entity to project.
     * @param  scope The rows the caller may read, or {@code null}
     *               for an entity whose rows are not narrowed.
     * @param  <I>   The identifier type.
     * @param  <E>   The entity type.
     * @param  <P>   The projection record type.
     * @return       An {@link Optional} carrying the projection when
     *               the row exists inside the scope.
     */
    public static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>> Optional<P>
        findById(
            final EntityManager em, final ProjectionPlan<I, E, P> plan, final I id,
            final @Nullable Specification<E> scope) {

        Objects.requireNonNull(em, "em");
        Objects.requireNonNull(plan, PLAN_ARG);
        Objects.requireNonNull(id, "id");
        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<P> cq = cb.createQuery(plan.projectionClass());
        final Root<E> root = cq.from(plan.rootClass());
        final Map<String, From<?, ?>> joins = createLeftJoins(root, plan.joinRelationships());
        cq.select(cb.construct(plan.projectionClass(), selections(root, joins, plan.selectExpressions())));
        applySpec(OnTheFlyProjectionResolver.byIdWithin(id, scope), root, cq, cb);
        return em.createQuery(cq).getResultList().stream().findFirst();
    }

    /**
     * Loads a page of projected rows matching the given query and
     * optional caller-supplied {@link Specification}.
     *
     * <p>
     * Branches on {@link FindAllQuery#request()} mode: offset-mode
     * runs a paginated {@code SELECT new P(...)} against the
     * Criteria query and (when totals are requested) a sibling
     * {@code SELECT count(*)}; cursor-mode layers Spring Data 4's
     * {@link KeysetScrollSpecification} keyset-predicate and
     * augmented {@code Sort} onto the same Criteria query.
     * </p>
     *
     * @param  em    The active {@link EntityManager}.
     * @param  plan  The projection plan.
     * @param  spec  The caller-supplied filter spec, or
     *               {@code null} for an unfiltered read.
     * @param  scope The rows the caller may read, or {@code null}
     *               for an entity whose rows are not narrowed. It
     *               narrows the page, its total and every cursor
     *               page; a filter can only narrow it further.
     * @param  query The page request, ordering, and filter carrier.
     * @param  <I>   The identifier type.
     * @param  <E>   The entity type.
     * @param  <P>   The projection record type.
     * @return       A framework {@link Page} of projection rows.
     */
    public static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>> Page<P>
        findAll(
            final EntityManager em, final ProjectionPlan<I, E, P> plan, final @Nullable Specification<E> spec,
            final @Nullable Specification<E> scope, final FindAllQuery<E> query) {

        Objects.requireNonNull(em, "em");
        Objects.requireNonNull(plan, PLAN_ARG);
        Objects.requireNonNull(query, "query");
        final PageRequest request = query.request();
        final Specification<E> narrowed = within(spec, scope);

        if (request instanceof final CursorPageRequest cursor) {

            return loadCursor(em, plan, narrowed, cursor, query.order());
        }
        return loadOffset(em, plan, narrowed, query);
    }

    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>> Page<P>
        loadOffset(
            final EntityManager em, final ProjectionPlan<I, E, P> plan, final @Nullable Specification<E> spec,
            final FindAllQuery<E> query) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<P> cq = cb.createQuery(plan.projectionClass());
        final Root<E> root = cq.from(plan.rootClass());
        final Map<String, From<?, ?>> joins = createLeftJoins(root, plan.joinRelationships());
        cq.select(cb.construct(plan.projectionClass(), selections(root, joins, plan.selectExpressions())));
        applySpec(spec, root, cq, cb);
        applySort(cq, cb, root, joins, SpringDataPaginationBridge.toSpringSort(query.order()));
        final PageRequest request = query.request();
        final Pageable pageable = SpringDataPaginationBridge.toPageable(request, query.order());
        final TypedQuery<P> typed = em.createQuery(cq);
        typed.setFirstResult((int) pageable.getOffset());
        typed.setMaxResults(pageable.getPageSize());
        final List<P> content = typed.getResultList();
        final org.springframework.data.domain.Page<P> springPage;

        if (request.requestTotal()) {

            final long total = countMatching(em, plan, spec);
            springPage = new PageImpl<>(content, pageable, total);
        } else {

            springPage = new PageImpl<>(content, pageable, content.size());
        }
        return SpringDataPaginationBridge.fromSpringPage(springPage, request);
    }

    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>> Page<P>
        loadCursor(
            final EntityManager em, final ProjectionPlan<I, E, P> plan, final @Nullable Specification<E> spec,
            final CursorPageRequest cursor, final Order<E> order) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<P> cq = cb.createQuery(plan.projectionClass());
        final Root<E> root = cq.from(plan.rootClass());
        final Map<String, From<?, ?>> joins = createLeftJoins(root, plan.joinRelationships());
        cq.select(cb.construct(plan.projectionClass(), selections(root, joins, plan.selectExpressions())));
        final KeysetScrollPosition position = SpringDataPaginationBridge.toScrollPosition(cursor, plan.rootClass());
        final Sort baseSort = SpringDataPaginationBridge.toSpringSort(order);
        final JpaEntityInformation<E, ?> entityInfo = entityInformation(em, plan.rootClass());
        final Sort scrollSort = KeysetScrollSpecification.createSort(position, baseSort, entityInfo);
        final KeysetScrollSpecification<E> keysetSpec = new KeysetScrollSpecification<>(position, baseSort, entityInfo);
        final List<Specification<E>> composed = new ArrayList<>(2);

        if (spec != null) {

            composed.add(spec);
        }
        composed.add(keysetSpec);
        applySpec(Specification.allOf(composed), root, cq, cb);
        applySort(cq, cb, root, joins, scrollSort);
        final Limit limit = SpringDataPaginationBridge.toLimit(cursor);
        final TypedQuery<P> typed = em.createQuery(cq);
        typed.setMaxResults(limit.max());
        final List<P> raw = typed.getResultList();
        final List<P> content;

        if (position.scrollsBackward()) {

            content = new ArrayList<>(raw);
            Collections.reverse(content);
        } else {

            content = raw;
        }
        return cursorPage(content, scrollSort, cursor, KeysetExtractor.forRecord(), plan.rootClass());
    }

    /**
     * Builds a framework {@link CursorPage} from a list of rows
     * and the augmented sort the keyset query was executed
     * against, reading each row's keyset values via the given
     * extractor.
     *
     * <p>
     * Package-private so the on-the-fly {@code ?fields=}
     * resolver can call it with a {@link KeysetExtractor#forMap()
     * map-row extractor}.
     * </p>
     *
     * @param  content     the result rows in their final
     *                     presentation order.
     * @param  scrollSort  the augmented sort the keyset query was
     *                     executed against.
     * @param  cursor      the originating cursor page request.
     * @param  extractor   the per-row keyset extractor.
     * @param  entityClass the entity class, for flattening an
     *                     {@code @EmbeddedId} keyset value, or
     *                     {@code null} for a plain scalar id.
     * @param  <R>         the row type.
     * @return             the framework cursor page.
     */
    static <R> Page<R> cursorPage(
        final List<R> content, final Sort scrollSort, final CursorPageRequest cursor,
        final KeysetExtractor<? super R> extractor, final @Nullable Class<?> entityClass) {

        final List<PageRequest.Cursor> cursors = new ArrayList<>(content.size());

        for (final R row: content) {

            cursors.add(rowCursor(row, scrollSort, extractor, entityClass));
        }
        return CursorPage.of(content, cursors, cursor);
    }

    private static <R> PageRequest.Cursor rowCursor(
        final R row, final Sort sort, final KeysetExtractor<? super R> extractor,
        final @Nullable Class<?> entityClass) {

        final Map<String, Object> keyset = new LinkedHashMap<>();

        for (final Sort.Order sortOrder: sort) {

            final Object value = extractor.read(row, sortOrder.getProperty());
            keyset.put(sortOrder.getProperty(), value);
        }
        return PageRequest.Cursor.forKeyset(CursorIdCodecHolder.flatten(entityClass, keyset));
    }

    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>> long
        countMatching(
            final EntityManager em, final ProjectionPlan<I, E, P> plan, final @Nullable Specification<E> spec) {

        final CriteriaBuilder cb = em.getCriteriaBuilder();
        final CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        final Root<E> root = cq.from(plan.rootClass());
        createLeftJoins(root, plan.joinRelationships());
        cq.select(cb.count(root));
        applySpec(spec, root, cq, cb);
        return em.createQuery(cq).getSingleResult();
    }

    static <E> Map<String, From<?, ?>> createLeftJoins(final Root<E> root, final Set<String> joinPaths) {

        if (joinPaths.isEmpty()) {

            return Map.of();
        }
        final Map<String, From<?, ?>> joins = new LinkedHashMap<>();
        final List<String> ordered = new ArrayList<>(joinPaths);
        ordered.sort(Comparator.comparingInt(path -> path.split(PATH_SEPARATOR).length));

        for (final String dottedPath: ordered) {

            joins.put(dottedPath, openLeftJoin(root, joins, dottedPath));
        }
        return joins;
    }

    private static <
        E> From<?, ?> openLeftJoin(final Root<E> root, final Map<String, From<?, ?>> joins, final String dottedPath) {

        final int lastSeparator = dottedPath.lastIndexOf('.');

        if (lastSeparator < 0) {

            return root.join(dottedPath, JoinType.LEFT);
        }
        final String parentPath = dottedPath.substring(0, lastSeparator);
        final From<?, ?> parent = joins.get(parentPath);

        if (parent == null) {

            throw new IllegalStateException("Projection join path '"
                + dottedPath
                + "' references unknown parent join '"
                + parentPath
                + "' (parent must be in the same join set)");
        }
        return parent.join(dottedPath.substring(lastSeparator + 1), JoinType.LEFT);
    }

    private static <E> Selection<?>[] selections(
        final Root<E> root, final Map<String, From<?, ?>> joins, final List<String> selectExpressions) {

        final Selection<?>[] selections = new Selection<?>[selectExpressions.size()];

        for (int idx = 0; idx < selectExpressions.size(); idx++) {

            selections[idx] = pathFor(root, joins, selectExpressions.get(idx));
        }
        return selections;
    }

    static <E> Path<?> pathFor(final Root<E> root, final Map<String, From<?, ?>> joins, final String selectExpression) {

        final String[] segments = selectExpression.split(PATH_SEPARATOR);
        final From<?, ?> from;
        final int firstScalarIdx;

        if (ROOT_ALIAS.equals(segments[0])) {

            from = root;
            firstScalarIdx = 1;
        } else {

            final int prefixLength = longestJoinPrefix(joins, segments);
            from = joins.get(joinKey(segments, prefixLength));
            firstScalarIdx = prefixLength;
        }
        Path<?> path = from;

        for (int idx = firstScalarIdx; idx < segments.length; idx++) {

            path = path.get(segments[idx]);
        }
        return path;
    }

    private static int longestJoinPrefix(final Map<String, From<?, ?>> joins, final String[] segments) {

        for (int length = segments.length; length > 0; length--) {

            if (joins.containsKey(joinKey(segments, length))) {

                return length;
            }
        }
        throw new IllegalStateException("Projection select-expression '"
            + String.join(".", segments)
            + "' has no matching join prefix in "
            + joins.keySet());
    }

    private static String joinKey(final String[] segments, final int length) {

        if (length == 1) {

            return segments[0];
        }
        return String.join(".", Arrays.copyOfRange(segments, 0, length));
    }

    /**
     * Joins a caller-supplied filter to the scope the caller may read.
     *
     * <p>
     * Spring Data JPA 4 refuses a {@code null} operand of {@code and}, so an absent side is left out rather than
     * joined.
     * </p>
     *
     * @param  spec  the filter, or {@code null}.
     * @param  scope the scope, or {@code null}.
     * @param  <E>   the entity type.
     * @return       both when both are present, the one present otherwise, {@code null} when neither is.
     */
    static <E> @Nullable Specification<E> within(
        final @Nullable Specification<E> spec, final @Nullable Specification<E> scope) {

        if (scope == null) {

            return spec;
        }

        if (spec == null) {

            return scope;
        }
        return spec.and(scope);
    }

    static <E, R> void applySpec(
        final @Nullable Specification<E> spec, final Root<E> root, final CriteriaQuery<R> cq,
        final CriteriaBuilder cb) {

        if (spec == null) {

            return;
        }
        final Predicate predicate = spec.toPredicate(root, cq, cb);

        if (predicate != null) {

            cq.where(predicate);
        }
    }

    static <E, R> void applySort(
        final CriteriaQuery<R> cq, final CriteriaBuilder cb, final Root<E> root, final Map<String, From<?, ?>> joins,
        final Sort sort) {

        if (sort.isUnsorted()) {

            return;
        }
        final List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();

        for (final Sort.Order sortOrder: sort) {

            final Path<?> path = pathFor(root, joins, ROOT_ALIAS + '.' + sortOrder.getProperty());

            if (sortOrder.isAscending()) {

                orders.add(cb.asc(path));
            } else {

                orders.add(cb.desc(path));
            }
        }
        cq.orderBy(orders);
    }

    static <E> JpaEntityInformation<E, ?> entityInformation(final EntityManager em, final Class<E> rootClass) {

        return JpaEntityInformationSupport.getEntityInformation(rootClass, em);
    }
}
