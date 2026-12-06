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

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.persistence.criteria.AbstractQuery;
import jakarta.persistence.criteria.CommonAbstractCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Bindable;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Renders a single {@link FilterCriterion} to a JPA Criteria
 * {@link Predicate}.
 *
 * <p>
 * Property paths use dotted notation
 * ({@code "address.city"}) and resolve via chained
 * {@link Path#get(String)} calls. The dispatch is table-driven —
 * each {@link Operator} value is bound to an
 * {@link OperatorRenderer} at class-init time, so adding a new
 * operator only requires extending the enum and registering one
 * lambda.
 * </p>
 *
 * <p>
 * Comparison operators ({@code GT}, {@code GTE}, {@code LT},
 * {@code LTE}, {@code BETWEEN}) require {@link Comparable}
 * values; string operators ({@code LIKE}, {@code STARTS_WITH},
 * {@code ENDS_WITH}, {@code CONTAINS}, the case-insensitive
 * {@code I_*} family, and the {@code NOT_*} variants of all of
 * these) require {@link String} values. The case-insensitive
 * family compiles to {@code lower(field) <op> lower(value)}; the
 * negation family compiles to {@code NOT (positive predicate)}.
 * </p>
 *
 * <p>
 * When the dotted path crosses a plural attribute (a JPA
 * {@code @OneToMany} / {@code @ManyToMany} / {@code @ElementCollection}
 * collection), the renderer switches to a correlated
 * {@link Subquery} that joins through the collection and applies
 * the leaf predicate inside an {@code EXISTS (...)} clause. This
 * avoids the cartesian-product duplicate-row problem that a
 * {@link From#join} on a {@code *ToMany} collection would cause and
 * keeps keyset-pagination stable.
 * </p>
 *
 * <p>
 * The class is the single source of truth for criterion-to-predicate
 * translation. {@link FilterSpecificationBuilder} dispatches every
 * inbound {@link FilterCriterion} through {@link #render} and
 * generated {@code {Entity}Specifications} utilities also delegate
 * here so the typed and dynamic surfaces share identical predicate
 * semantics — including escape rules and null handling.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "rawtypes", "unchecked", "PMD.GodClass", "PMD.TooManyMethods"
})
public final class CriterionPredicateFactory {

    /** Backslash-escape character for {@code LIKE} patterns. */
    private static final char ESCAPE_CHAR = '\\';

    /** Dotted-path segment separator. */
    private static final String PATH_SEPARATOR = "\\.";

    /** Subquery select-clause literal — one row is enough for {@code EXISTS}. */
    private static final long SUBQUERY_PROBE_VALUE = 1L;

    /** Shared message prefix for the unavailable-query diagnostic (forward + inverse subquery branches). */
    private static final String UNAVAILABLE_QUERY_PREFIX = "Filter criterion '";

    /** The dispatch table: one renderer per {@link Operator} value. */
    private static final Map<Operator, OperatorRenderer> RENDERERS = buildRenderers();

    private CriterionPredicateFactory() {

        // Not instantiable
    }

    /**
     * Renders the given criterion to a JPA {@link Predicate} using
     * the supplied root + builder, with no enclosing query
     * available. Use only when the criterion's path does not cross
     * a plural attribute — in particular for hand-rolled spec
     * compositions outside a {@code Specification.toPredicate(...)}
     * callback.
     *
     * @param  criterion The criterion to render.
     * @param  root      The JPA Criteria root.
     * @param  builder   The JPA Criteria builder.
     * @return           The rendered predicate.
     */
    public static Predicate render(final FilterCriterion criterion, final Root<?> root, final CriteriaBuilder builder) {

        return render(criterion, root, null, builder);
    }

    /**
     * Renders the given criterion to a JPA {@link Predicate}, using
     * the enclosing query when the dotted path crosses a plural
     * attribute and a correlated {@code EXISTS} subquery is needed.
     *
     * <p>
     * Equivalent to
     * {@link #render(FilterCriterion, Root, CommonAbstractCriteria, CriteriaBuilder, InverseRelationshipRegistry)}
     * with the {@linkplain InverseRelationshipRegistry#empty() empty
     * registry}; use only when the entity has no inverse-relationship
     * filter paths.
     * </p>
     *
     * @param  criterion The criterion to render.
     * @param  root      The JPA Criteria root.
     * @param  query     The enclosing criteria query — required
     *                   when the criterion's path crosses a plural
     *                   attribute. May be {@code null} for scalar
     *                   paths.
     * @param  builder   The JPA Criteria builder.
     * @return           The rendered predicate.
     */
    public static Predicate render(
        final FilterCriterion criterion, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder) {

        return render(criterion, root, query, builder, InverseRelationshipRegistry.empty());
    }

    /**
     * Renders the given criterion to a JPA {@link Predicate},
     * consulting an {@link InverseRelationshipRegistry} so that
     * paths whose first segment names an inverse relationship
     * compile to an {@code EXISTS} subquery rooted at the
     * registered owning-side entity.
     *
     * <p>
     * Dispatch order:
     * </p>
     * <ol>
     * <li>If the first dotted-path segment is registered as an
     * inverse, the criterion compiles to a correlated
     * {@code EXISTS (...)} subquery against
     * {@link InverseRelationshipRegistry.Registration#ownerEntityClass()},
     * correlated via {@link InverseRelationshipRegistry.Registration#ownerFieldName()}.
     * The remaining segments resolve as a path inside that
     * owner-rooted subquery (so {@code "tasks.id"} on a
     * {@code Project} filter becomes {@code EXISTS (SELECT 1 FROM
     * Task t WHERE t.project = :root AND t.id = :value)}).</li>
     * <li>Otherwise, if the path crosses a plural attribute on
     * the outer root (forward {@code @OneToMany} /
     * {@code @ManyToMany}), the existing forward-collection
     * subquery rendering applies.</li>
     * <li>Otherwise, the path resolves via chained
     * {@link Path#get(String)} calls and the operator renderer
     * fires with the leaf {@link Path}.</li>
     * </ol>
     *
     * @param  criterion The criterion to render.
     * @param  root      The JPA Criteria root.
     * @param  query     The enclosing criteria query — required
     *                   when the criterion's path crosses a plural
     *                   attribute or names an inverse relationship.
     *                   May be {@code null} for scalar forward
     *                   paths.
     * @param  builder   The JPA Criteria builder.
     * @param  registry  The inverse-relationship registry; pass
     *                   {@link InverseRelationshipRegistry#empty()}
     *                   when no inverse paths are configured.
     * @return           The rendered predicate.
     */
    public static Predicate render(
        final FilterCriterion criterion, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder, final InverseRelationshipRegistry registry) {

        final String[] segments = criterion.field().split(PATH_SEPARATOR);
        final InverseRelationshipRegistry.Registration inverse = registry.find(segments[0]);

        if (inverse != null) {

            return renderViaInverseSubquery(criterion, root, query, builder, segments, inverse);
        }
        final int collectionBoundary = findCollectionBoundary(root, segments);

        if (collectionBoundary >= 0) {

            return renderViaSubquery(criterion, root, query, builder, segments, collectionBoundary);
        }
        final Path<?> path = walk(root, segments, segments.length);
        return RENDERERS.get(criterion.operator()).render(path, criterion.values(), builder);
    }

    private static Map<Operator, OperatorRenderer> buildRenderers() {

        final Map<Operator, OperatorRenderer> table = new EnumMap<>(Operator.class);
        registerScalarComparisons(table);
        registerStringRenderers(table);
        registerCaseInsensitiveRenderers(table);
        registerNegationRenderers(table);
        registerCollectionRenderers(table);
        table.put(Operator.MATCHES, (path, values, builder) -> matchesPredicate(path, values.get(0), builder));
        return Collections.unmodifiableMap(new EnumMap<>(table));
    }

    private static void registerScalarComparisons(final Map<Operator, OperatorRenderer> table) {

        table.put(Operator.EQ, (path, values, builder) -> equalPredicate(path, values.get(0), builder));
        table.put(Operator.NEQ, (path, values, builder) -> notEqualPredicate(path, values.get(0), builder));
        table.put(Operator.GT,
            (path, values, builder) -> builder.greaterThan(asComparable(path), asComparableValue(values.get(0))));
        table.put(Operator.GTE, (path, values, builder) -> builder.greaterThanOrEqualTo(asComparable(path),
            asComparableValue(values.get(0))));
        table.put(Operator.LT,
            (path, values, builder) -> builder.lessThan(asComparable(path), asComparableValue(values.get(0))));
        table.put(Operator.LTE,
            (path, values, builder) -> builder.lessThanOrEqualTo(asComparable(path), asComparableValue(values.get(0))));
        table.put(Operator.BETWEEN, (path, values, builder) -> builder.between(asComparable(path),
            asComparableValue(values.get(0)), asComparableValue(values.get(1))));
        table.put(Operator.IN, (path, values, builder) -> {

            enforceInClauseCap(Operator.IN, values);
            return path.in(values);
        });
        table.put(Operator.IS_NULL, (path, values, builder) -> builder.isNull(path));
        table.put(Operator.IS_NOT_NULL, (path, values, builder) -> builder.isNotNull(path));
    }

    private static void registerStringRenderers(final Map<Operator, OperatorRenderer> table) {

        table.put(Operator.LIKE, (path, values, builder) -> likePredicate(path, asString(values.get(0)), builder));
        table.put(Operator.STARTS_WITH,
            (path, values, builder) -> likePredicate(path, escapeWildcards(asString(values.get(0))) + '%', builder));
        table.put(Operator.ENDS_WITH,
            (path, values, builder) -> likePredicate(path, '%' + escapeWildcards(asString(values.get(0))), builder));
        table.put(Operator.CONTAINS, (path, values, builder) -> likePredicate(path,
            '%' + escapeWildcards(asString(values.get(0))) + '%', builder));
    }

    private static void registerCaseInsensitiveRenderers(final Map<Operator, OperatorRenderer> table) {

        table.put(Operator.I_EQ,
            (path, values, builder) -> builder.equal(builder.lower(asStringExpression(path)), lowerValue(values)));
        table.put(Operator.I_NEQ,
            (path, values, builder) -> builder.notEqual(builder.lower(asStringExpression(path)), lowerValue(values)));
        table.put(Operator.I_LIKE, (path, values, builder) -> insensitiveLike(path, lowerValue(values), builder));
        table.put(Operator.I_STARTS_WITH,
            (path, values, builder) -> insensitiveLike(path, escapeWildcards(lowerValue(values)) + '%', builder));
        table.put(Operator.I_ENDS_WITH,
            (path, values, builder) -> insensitiveLike(path, '%' + escapeWildcards(lowerValue(values)), builder));
        table.put(Operator.I_CONTAINS,
            (path, values, builder) -> insensitiveLike(path, '%' + escapeWildcards(lowerValue(values)) + '%', builder));
    }

    private static void registerNegationRenderers(final Map<Operator, OperatorRenderer> table) {

        table.put(Operator.NOT_LIKE,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.LIKE).render(path, values, builder)));
        table.put(Operator.NOT_STARTS_WITH,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.STARTS_WITH).render(path, values, builder)));
        table.put(Operator.NOT_ENDS_WITH,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.ENDS_WITH).render(path, values, builder)));
        table.put(Operator.NOT_CONTAINS,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.CONTAINS).render(path, values, builder)));
        table.put(Operator.NOT_IN,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.IN).render(path, values, builder)));
        table.put(Operator.NOT_BETWEEN,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.BETWEEN).render(path, values, builder)));
        table.put(Operator.NOT_I_LIKE,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.I_LIKE).render(path, values, builder)));
        table.put(Operator.NOT_I_STARTS_WITH, (path, values, builder) -> builder
            .not(RENDERERS.get(Operator.I_STARTS_WITH).render(path, values, builder)));
        table.put(Operator.NOT_I_ENDS_WITH,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.I_ENDS_WITH).render(path, values, builder)));
        table.put(Operator.NOT_I_CONTAINS,
            (path, values, builder) -> builder.not(RENDERERS.get(Operator.I_CONTAINS).render(path, values, builder)));
    }

    private static void registerCollectionRenderers(final Map<Operator, OperatorRenderer> table) {

        table.put(Operator.MEMBER_OF,
            (path, values, builder) -> builder.isMember(values.get(0), asCollectionExpression(path)));
        table.put(Operator.CONTAINS_ALL, (path, values, builder) -> {

            enforceInClauseCap(Operator.CONTAINS_ALL, values);
            return containsAllPredicate(asCollectionExpression(path), values, builder);
        });
        table.put(Operator.SIZE_EQ,
            (path, values, builder) -> builder.equal(builder.size(asCollectionExpression(path)), asInt(values.get(0))));
        table.put(Operator.SIZE_GT, (path, values, builder) -> builder
            .greaterThan(builder.size(asCollectionExpression(path)), asInt(values.get(0))));
        table.put(Operator.SIZE_GTE, (path, values, builder) -> builder
            .greaterThanOrEqualTo(builder.size(asCollectionExpression(path)), asInt(values.get(0))));
        table.put(Operator.SIZE_LT, (path, values, builder) -> builder
            .lessThan(builder.size(asCollectionExpression(path)), asInt(values.get(0))));
        table.put(Operator.SIZE_LTE, (path, values, builder) -> builder
            .lessThanOrEqualTo(builder.size(asCollectionExpression(path)), asInt(values.get(0))));
        table.put(Operator.IS_EMPTY, (path, values, builder) -> builder.isEmpty(asCollectionExpression(path)));
        table.put(Operator.IS_NOT_EMPTY, (path, values, builder) -> builder.isNotEmpty(asCollectionExpression(path)));
    }

    private static void enforceInClauseCap(final Operator operator, final List<@Nullable Object> values) {

        final int maxSize = FilterRuntimePropertiesHolder.current().maxInClauseSize();

        if (values.size() > maxSize) {

            throw new InvalidInputException(operator
                + " operator received "
                + values.size()
                + " values but the configured maximum is "
                + maxSize
                + " (ultima-nexus.filter.max-in-clause-size) — split the request or raise the cap");
        }
    }

    private static
        Predicate matchesPredicate(final Path<?> path, final @Nullable Object value, final CriteriaBuilder builder) {

        return builder.isTrue(builder.function(FullTextSearchFunctionContributor.FTS_MATCHES, Boolean.class, path,
            builder.literal(asString(value))));
    }

    private static Expression<Collection<Object>> asCollectionExpression(final Path<?> path) {

        return (Expression<Collection<Object>>) (Expression) path;
    }

    private static Expression<String> asStringExpression(final Path<?> path) {

        return (Expression<String>) path;
    }

    private static String lowerValue(final List<@Nullable Object> values) {

        return asString(values.get(0)).toLowerCase(Locale.ROOT);
    }

    private static Predicate insensitiveLike(final Path<?> path, final String pattern, final CriteriaBuilder builder) {

        return builder.like(builder.lower(asStringExpression(path)), pattern, ESCAPE_CHAR);
    }

    private static Predicate containsAllPredicate(
        final Expression<Collection<Object>> collectionExpr, final List<@Nullable Object> values,
        final CriteriaBuilder builder) {

        if (values.isEmpty()) {

            return builder.conjunction();
        }
        Predicate combined = builder.isMember(values.get(0), collectionExpr);

        for (int idx = 1; idx < values.size(); idx++) {

            combined = builder.and(combined, builder.isMember(values.get(idx), collectionExpr));
        }
        return combined;
    }

    private static Integer asInt(final @Nullable Object value) {

        if (value == null) {

            throw new IllegalArgumentException("SIZE_* operator requires a non-null Integer value");
        }

        if (value instanceof final Integer integer) {

            return integer;
        }

        if (value instanceof final Number number) {

            return number.intValue();
        }
        throw new IllegalArgumentException(
            "SIZE_* operator requires a numeric value, got " + value.getClass().getName());
    }

    private static Path<?> walk(final Root<?> root, final String[] segments, final int limit) {

        Path<?> path = root;

        for (int idx = 0; idx < limit; idx++) {

            path = path.get(segments[idx]);
        }
        return path;
    }

    @SuppressWarnings("PMD.UseVarargs")
    private static int findCollectionBoundary(final Root<?> root, final String[] segments) {

        Path<?> path = root;

        for (int idx = 0; idx < segments.length - 1; idx++) {

            path = path.get(segments[idx]);

            if (isPluralAttribute(path)) {

                return idx;
            }
        }
        return -1;
    }

    private static boolean isPluralAttribute(final Path<?> path) {

        final Bindable<?> model = path.getModel();
        return model != null && model.getBindableType() == Bindable.BindableType.PLURAL_ATTRIBUTE;
    }

    private static Predicate renderViaSubquery(
        final FilterCriterion criterion, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder, final String[] segments, final int boundary) {

        if (!(query instanceof final AbstractQuery<?> abstractQuery)) {

            throw new IllegalStateException(UNAVAILABLE_QUERY_PREFIX
                + criterion.field()
                + "' crosses a collection boundary and requires the enclosing CriteriaQuery to be available — "
                + "render(criterion, root, query, builder) must be used instead of the no-query overload.");
        }
        final Subquery<Long> subquery = abstractQuery.subquery(Long.class);
        final Root<?> subRoot = subquery.from(root.getJavaType());
        From<?, ?> from = subRoot;

        for (int idx = 0; idx < boundary; idx++) {

            from = from.join(segments[idx]);
        }
        final From<?, ?> elementFrom = from.join(segments[boundary]);
        Path<?> leafPath = elementFrom;

        for (int idx = boundary + 1; idx < segments.length; idx++) {

            leafPath = leafPath.get(segments[idx]);
        }
        final Predicate leafPredicate
            = RENDERERS.get(criterion.operator()).render(leafPath, criterion.values(), builder);
        subquery.select(builder.literal(SUBQUERY_PROBE_VALUE))
            .where(builder.and(builder.equal(subRoot, root), leafPredicate));
        return builder.exists(subquery);
    }

    private static Predicate renderViaInverseSubquery(
        final FilterCriterion criterion, final Root<?> root, final @Nullable CommonAbstractCriteria query,
        final CriteriaBuilder builder, final String[] segments,
        final InverseRelationshipRegistry.Registration registration) {

        if (!(query instanceof final AbstractQuery<?> abstractQuery)) {

            throw new IllegalStateException(UNAVAILABLE_QUERY_PREFIX
                + criterion.field()
                + "' targets inverse relationship '"
                + segments[0]
                + "' and requires the enclosing CriteriaQuery to be available — "
                + "render(criterion, root, query, builder, registry) must be used instead of the no-query overload.");
        }
        final Subquery<Long> subquery = abstractQuery.subquery(Long.class);
        final Root<?> ownerRoot = subquery.from(registration.ownerEntityClass());
        Path<?> leafPath = ownerRoot;

        for (int idx = 1; idx < segments.length; idx++) {

            leafPath = leafPath.get(segments[idx]);
        }
        final Predicate leafPredicate
            = RENDERERS.get(criterion.operator()).render(leafPath, criterion.values(), builder);
        final Path<?> correlation = ownerRoot.get(registration.ownerFieldName());
        subquery.select(builder.literal(SUBQUERY_PROBE_VALUE))
            .where(builder.and(builder.equal(correlation, root), leafPredicate));
        return builder.exists(subquery);
    }

    private static
        Predicate equalPredicate(final Path<?> path, final @Nullable Object value, final CriteriaBuilder builder) {

        if (value == null) {

            return builder.isNull(path);
        }
        return builder.equal(path, value);
    }

    private static
        Predicate notEqualPredicate(final Path<?> path, final @Nullable Object value, final CriteriaBuilder builder) {

        if (value == null) {

            return builder.isNotNull(path);
        }
        return builder.notEqual(path, value);
    }

    private static Predicate likePredicate(final Path<?> path, final String pattern, final CriteriaBuilder builder) {

        return builder.like((Expression<String>) path, pattern, ESCAPE_CHAR);
    }

    private static Expression<Comparable> asComparable(final Path<?> path) {

        return (Expression<Comparable>) (Expression) path;
    }

    private static Comparable asComparableValue(final @Nullable Object value) {

        if (value == null) {

            throw new IllegalArgumentException("comparison operator requires a non-null value");
        }

        if (!(value instanceof Comparable)) {

            throw new IllegalArgumentException(
                "comparison operator requires Comparable value, got " + value.getClass().getName());
        }
        return (Comparable) value;
    }

    private static String asString(final @Nullable Object value) {

        if (!(value instanceof final String string)) {

            throw new IllegalArgumentException("string operator requires a String value, got " + describeType(value));
        }
        return string;
    }

    private static String describeType(final @Nullable Object value) {

        if (value == null) {

            return "null";
        }
        return value.getClass().getName();
    }

    private static String escapeWildcards(final String value) {

        final StringBuilder out = new StringBuilder(value.length());

        for (int idx = 0; idx < value.length(); idx++) {

            final char chr = value.charAt(idx);

            if (chr == '%' || chr == '_' || chr == ESCAPE_CHAR) {

                out.append(ESCAPE_CHAR);
            }
            out.append(chr);
        }
        return out.toString();
    }

    /**
     * Renders one operator's predicate. Implementations are stored
     * in {@link #RENDERERS} keyed by {@link Operator}.
     */
    @FunctionalInterface
    private interface OperatorRenderer {

        /**
         * Renders the predicate for a single operator.
         *
         * @param  path    The resolved JPA Criteria path.
         * @param  values  The criterion values.
         * @param  builder The JPA Criteria builder.
         * @return         The rendered predicate.
         */
        Predicate render(Path<?> path, List<@Nullable Object> values, CriteriaBuilder builder);
    }
}
