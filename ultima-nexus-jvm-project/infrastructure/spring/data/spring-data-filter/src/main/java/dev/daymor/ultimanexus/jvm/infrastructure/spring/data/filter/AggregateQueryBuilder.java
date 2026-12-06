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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateFunction;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Translates a framework {@link AggregateRequest} composed with a
 * {@link FilterRequest} into a JPA Criteria {@code CriteriaQuery<Tuple>}
 * and executes it against the supplied {@link EntityManager}.
 *
 * <p>
 * The builder owns five concerns: dotted-path resolution into JPA
 * {@link Path} expressions, projection mapping
 * ({@code count(*)}, {@code count(field)}, {@code sum(field)},
 * {@code avg(field)}, {@code min(field)}, {@code max(field)}),
 * group-by emission, predicate composition through
 * {@link FilterSpecificationBuilder}, and post-execution row
 * marshalling into ordered named-value rows.
 * </p>
 *
 * <p>
 * The resulting SQL is a single {@code SELECT ... FROM entity
 * WHERE ... GROUP BY ...} executed in one round trip — there is
 * no row materialisation. When the request supplies an empty
 * {@link AggregateRequest#groupBy()} list, the query produces a
 * single-row scalar aggregation (SQL {@code GROUP BY ()}).
 * </p>
 *
 * <p>
 * Path-resolution failures (an unknown field, a wrong-type
 * aggregate target) raise {@link IllegalArgumentException} which
 * the calling repository wraps in {@link InvalidInputException} so
 * the web layer can map it to an HTTP {@code 400} response.
 * </p>
 *
 * @param  <E> The entity type the aggregate is bound to.
 * @author     Malcolm Rozé
 * @see        AggregateRequest
 * @see        FilterSpecificationBuilder
 * @since      0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class AggregateQueryBuilder<E> {

    /** The entity manager used to issue the criteria query. */
    private final EntityManager entityManager;

    /** The entity class the aggregate targets. */
    private final Class<E> entityClass;

    /** The inverse-relationship registry consulted for predicate composition. */
    private final InverseRelationshipRegistry inverseRegistry;

    /**
     * Constructs a builder for the given entity class with no
     * inverse-relationship registry.
     *
     * @param entityManager the entity manager.
     * @param entityClass   the entity class the aggregate targets.
     */
    public AggregateQueryBuilder(final EntityManager entityManager, final Class<E> entityClass) {

        this(entityManager, entityClass, InverseRelationshipRegistry.empty());
    }

    /**
     * Constructs a builder for the given entity class with the
     * supplied inverse-relationship registry.
     *
     * @param entityManager   the entity manager.
     * @param entityClass     the entity class the aggregate targets.
     * @param inverseRegistry the inverse-relationship registry.
     */
    public AggregateQueryBuilder(
        final EntityManager entityManager, final Class<E> entityClass,
        final InverseRelationshipRegistry inverseRegistry) {

        this.entityManager = Objects.requireNonNull(entityManager, "entityManager");
        this.entityClass = Objects.requireNonNull(entityClass, "entityClass");
        this.inverseRegistry = Objects.requireNonNull(inverseRegistry, "inverseRegistry");
    }

    /**
     * Builds and executes the aggregate query, returning the
     * marshalled rows in the order the database produced them.
     *
     * @param  aggregate the aggregate request; must define at
     *                   least one projection.
     * @param  filter    the filter request scoping the rows.
     * @param  custom    an optional hand-rolled spec composed via
     *                   {@link Specification#and(Specification)}.
     * @return           the resulting rows; empty when no rows
     *                   match the filter.
     */
    public List<Map<String, @Nullable Object>> execute(
        final AggregateRequest aggregate, final FilterRequest filter, final @Nullable Specification<E> custom) {

        Objects.requireNonNull(aggregate, "aggregate");
        Objects.requireNonNull(filter, "filter");

        if (aggregate.isEmpty()) {

            throw new InvalidInputException("aggregate request must define at least one projection");
        }
        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Tuple> query = builder.createTupleQuery();
        final Root<E> root = query.from(entityClass);

        final List<Selection<?>> selections = new ArrayList<>();
        final List<String> selectionKeys = new ArrayList<>();
        appendGroupBySelections(root, aggregate, selections, selectionKeys);
        appendAggregateSelections(builder, root, aggregate, selections, selectionKeys);
        query.select(builder.tuple(selections.toArray(new Selection<?>[0])));
        applyGroupBy(query, root, aggregate);
        applyFilter(builder, query, root, filter, custom);

        final List<Tuple> rows = entityManager.createQuery(query).getResultList();
        return marshall(rows, selectionKeys);
    }

    private static <E> void appendGroupBySelections(
        final Root<E> root, final AggregateRequest aggregate, final List<Selection<?>> selections,
        final List<String> keys) {

        for (final String groupBy: aggregate.groupBy()) {

            final Path<Object> path = resolvePath(root, groupBy);
            selections.add(path.alias(groupBy));
            keys.add(groupBy);
        }
    }

    private static <E> void appendAggregateSelections(
        final CriteriaBuilder builder, final Root<E> root, final AggregateRequest aggregate,
        final List<Selection<?>> selections, final List<String> keys) {

        for (final AggregateProjection projection: aggregate.projections()) {

            final String key = projection.responseKey();
            final Expression<?> expression = aggregateExpression(builder, root, projection);
            selections.add(expression.alias(key));
            keys.add(key);
        }
    }

    private static <
        E> void applyGroupBy(final CriteriaQuery<Tuple> query, final Root<E> root, final AggregateRequest aggregate) {

        final List<String> groupBy = aggregate.groupBy();

        if (groupBy.isEmpty()) {

            return;
        }
        final List<Expression<?>> expressions = new ArrayList<>(groupBy.size());

        for (final String path: groupBy) {

            expressions.add(resolvePath(root, path));
        }
        query.groupBy(expressions);
    }

    private void applyFilter(
        final CriteriaBuilder builder, final CriteriaQuery<Tuple> query, final Root<E> root, final FilterRequest filter,
        final @Nullable Specification<E> custom) {

        final FilterSpecificationBuilder<E> filterBuilder = new FilterSpecificationBuilder<>(inverseRegistry);
        final Specification<E> spec = filterBuilder.build(filter, custom);
        final Predicate predicate = spec.toPredicate(root, query, builder);

        if (predicate != null) {

            query.where(predicate);
        }
    }

    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private static List<Map<String, @Nullable Object>> marshall(final List<Tuple> rows, final List<String> keys) {

        final List<Map<String, @Nullable Object>> result = new ArrayList<>(rows.size());

        for (final Tuple tuple: rows) {

            final Map<String, @Nullable Object> values = new LinkedHashMap<>(keys.size());

            for (int idx = 0; idx < keys.size(); idx++) {

                values.put(keys.get(idx), tuple.get(idx));
            }
            result.add(Collections.unmodifiableMap(values));
        }
        return List.copyOf(result);
    }

    @SuppressWarnings("unchecked")
    private static <E> Path<Object> resolvePath(final Root<E> root, final String dottedPath) {

        Path<?> current = root;

        for (final String segment: dottedPath.split("\\.")) {

            current = current.get(segment);
        }
        return (Path<Object>) current;
    }

    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private static <E> Expression<?> aggregateExpression(
        final CriteriaBuilder builder, final Root<E> root, final AggregateProjection projection) {

        final AggregateFunction function = projection.function();

        if (function == AggregateFunction.COUNT && projection.field() == null) {

            return builder.count(root);
        }
        final Path<Object> path = resolvePath(root, Objects.requireNonNull(projection.field(), "field"));

        return switch (function) {

            case COUNT -> builder.count(path);
            case SUM -> builder.sum((Expression<Number>) (Expression) path);
            case AVG -> builder.avg((Expression<Number>) (Expression) path);
            case MIN -> builder.least((Expression<Comparable>) (Expression) path);
            case MAX -> builder.greatest((Expression<Comparable>) (Expression) path);
        };
    }
}
