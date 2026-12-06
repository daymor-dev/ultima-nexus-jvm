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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

/**
 * A type-safe terminal path to a scalar property.
 *
 * <p>
 * Each {@code ScalarPath} carries the dotted property path the
 * persistence chain understands ({@code "name"},
 * {@code "company.name"}, {@code "address.city"}) and its leaf
 * Java type. Operator methods produce {@link FilterPredicate} leaves
 * wrapping a {@link FilterCriterion} that targets that path.
 * </p>
 *
 * <p>
 * Generated {@code {Entity}Paths} classes expose {@code ScalarPath}
 * constants for each filterable scalar; callers chain through
 * {@link RelationPath#through} or {@link EmbeddablePath#through}
 * to produce {@code ScalarPath} values for nested leaves.
 * </p>
 *
 * <p>
 * Negative variants ({@code NOT LIKE}, {@code NOT IN}, etc.) are
 * not exposed as separate methods — compose them with
 * {@link FilterPredicates#not}, e.g.
 * {@code FilterPredicates.not(path.like("Acme%"))}.
 * </p>
 *
 * {@snippet :
 *
 * FilterPredicate p = CompanyPaths.NAME.eq("Acme");
 *
 * FilterPredicate q = CompanyPaths.STATUS.in(List.of("ACTIVE", "PENDING"));
 *
 * FilterPredicate nested = CompanyPaths.DEPARTMENTS.through(DepartmentPaths.NAME).startsWith("Eng");
 * }
 *
 * @param  <T> The leaf Java type — used to type the value
 *             parameter of typed operators ({@link #eq},
 *             {@link #gt}, {@link #in}). String-pattern operators
 *             ({@link #like}, {@link #contains}, {@link #iContains})
 *             accept {@code String} regardless of {@code T}, so a
 *             {@code ScalarPath<UUID>} cannot use them.
 * @author     Malcolm Rozé
 * @see        FilterPredicate
 * @see        RelationPath
 * @see        EmbeddablePath
 * @since      0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.AvoidFieldNameMatchingMethodName", "PMD.LinguisticNaming"
})
public final class ScalarPath<T> {

    /** The dotted property path the persistence chain consumes. */
    private final String path;

    private ScalarPath(final String path) {

        this.path = path;
    }

    /**
     * Creates a {@code ScalarPath} for the given dotted property
     * path. Generated {@code {Entity}Paths} constants call this
     * factory; user code seldom does.
     *
     * @param  path the dotted property path; must not be blank.
     * @param  <T>  the leaf Java type.
     * @return      the {@code ScalarPath} value.
     */
    public static <T> ScalarPath<T> of(final String path) {

        Objects.requireNonNull(path, "path");

        if (path.isBlank()) {

            throw new IllegalArgumentException("path must not be blank");
        }
        return new ScalarPath<>(path);
    }

    /**
     * Returns the dotted property path this scalar targets.
     *
     * @return the dotted property path.
     */
    public String path() {

        return path;
    }

    /**
     * Returns a new {@code ScalarPath} with the given prefix
     * prepended ({@code "{prefix}.{this.path}"}).
     *
     * @param  prefix the prefix to prepend.
     * @return        a new {@code ScalarPath} with the prefixed
     *                path.
     */
    public ScalarPath<T> prefixedWith(final String prefix) {

        Objects.requireNonNull(prefix, "prefix");
        return new ScalarPath<>(prefix + '.' + path);
    }

    /**
     * Equality predicate ({@code path = value}).
     *
     * @param  value the value to compare against; may be
     *               {@code null} for {@code IS NULL} semantics.
     * @return       the leaf predicate.
     */
    public FilterPredicate eq(final @Nullable T value) {

        return leaf(Operator.EQ, value);
    }

    /**
     * Inequality predicate ({@code path <> value}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate neq(final @Nullable T value) {

        return leaf(Operator.NEQ, value);
    }

    /**
     * Greater-than predicate ({@code path > value}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate gt(final T value) {

        return leaf(Operator.GT, value);
    }

    /**
     * Greater-than-or-equal predicate ({@code path >= value}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate gte(final T value) {

        return leaf(Operator.GTE, value);
    }

    /**
     * Less-than predicate ({@code path < value}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate lt(final T value) {

        return leaf(Operator.LT, value);
    }

    /**
     * Less-than-or-equal predicate ({@code path <= value}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate lte(final T value) {

        return leaf(Operator.LTE, value);
    }

    /**
     * Inclusive-range predicate
     * ({@code path BETWEEN low AND high}).
     *
     * @param  low  the inclusive lower bound.
     * @param  high the inclusive upper bound.
     * @return      the leaf predicate.
     */
    public FilterPredicate between(final T low, final T high) {

        return new FilterPredicate.Leaf(FilterCriterion.of(path, Operator.BETWEEN, low, high));
    }

    /**
     * Set-membership predicate ({@code path IN (values)}).
     *
     * <p>
     * The list may contain {@code null} elements; use
     * {@link java.util.Arrays#asList} or
     * {@link java.util.Collections#singletonList} to build a
     * null-tolerant list literal at the call site.
     * </p>
     *
     * @param  values the membership candidates.
     * @return        the leaf predicate.
     */
    public FilterPredicate in(final List<? extends @Nullable T> values) {

        return inMany(Operator.IN, values);
    }

    /**
     * SQL {@code LIKE} predicate with caller-supplied wildcards.
     *
     * @param  pattern the pattern (use {@code %} / {@code _}).
     * @return         the leaf predicate.
     */
    public FilterPredicate like(final String pattern) {

        return leaf(Operator.LIKE, pattern);
    }

    /**
     * Prefix-match predicate ({@code path LIKE 'value%'}).
     *
     * @param  value the prefix; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate startsWith(final String value) {

        return leaf(Operator.STARTS_WITH, value);
    }

    /**
     * Suffix-match predicate ({@code path LIKE '%value'}).
     *
     * @param  value the suffix; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate endsWith(final String value) {

        return leaf(Operator.ENDS_WITH, value);
    }

    /**
     * Substring-match predicate ({@code path LIKE '%value%'}).
     *
     * @param  value the substring; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate contains(final String value) {

        return leaf(Operator.CONTAINS, value);
    }

    /**
     * Case-insensitive equality
     * ({@code lower(path) = lower(value)}).
     *
     * @param  value the value to compare against.
     * @return       the leaf predicate.
     */
    public FilterPredicate iEq(final String value) {

        return leaf(Operator.I_EQ, value);
    }

    /**
     * Case-insensitive {@code LIKE}
     * ({@code lower(path) LIKE lower(pattern)}).
     *
     * @param  pattern the pattern (use {@code %} / {@code _}).
     * @return         the leaf predicate.
     */
    public FilterPredicate iLike(final String pattern) {

        return leaf(Operator.I_LIKE, pattern);
    }

    /**
     * Case-insensitive prefix-match.
     *
     * @param  value the prefix; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate iStartsWith(final String value) {

        return leaf(Operator.I_STARTS_WITH, value);
    }

    /**
     * Case-insensitive suffix-match.
     *
     * @param  value the suffix; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate iEndsWith(final String value) {

        return leaf(Operator.I_ENDS_WITH, value);
    }

    /**
     * Case-insensitive substring-match.
     *
     * @param  value the substring; framework escapes wildcards.
     * @return       the leaf predicate.
     */
    public FilterPredicate iContains(final String value) {

        return leaf(Operator.I_CONTAINS, value);
    }

    /**
     * Null-check predicate ({@code path IS NULL}).
     *
     * @return the leaf predicate.
     */
    public FilterPredicate isNull() {

        return new FilterPredicate.Leaf(FilterCriterion.of(path, Operator.IS_NULL));
    }

    /**
     * Not-null-check predicate ({@code path IS NOT NULL}).
     *
     * @return the leaf predicate.
     */
    public FilterPredicate isNotNull() {

        return new FilterPredicate.Leaf(FilterCriterion.of(path, Operator.IS_NOT_NULL));
    }

    /**
     * Full-text-search match predicate
     * ({@code fts_matches(path, query)}). Only meaningful when the
     * leaf is a generated full-text-search vector.
     *
     * @param  query the search query string.
     * @return       the leaf predicate.
     */
    public FilterPredicate matches(final String query) {

        return leaf(Operator.MATCHES, query);
    }

    private FilterPredicate leaf(final Operator operator, final @Nullable Object value) {

        return new FilterPredicate.Leaf(FilterCriterion.of(path, operator, value));
    }

    private FilterPredicate inMany(final Operator operator, final List<? extends @Nullable Object> values) {

        return new FilterPredicate.Leaf(FilterCriterion.in(path, operator, new ArrayList<>(values)));
    }
}
