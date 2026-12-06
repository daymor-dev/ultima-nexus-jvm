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
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

/**
 * A type-safe non-terminal path to a relationship — a singular
 * association ({@code @ManyToOne} / {@code @OneToOne}) or a
 * collection ({@code @OneToMany} / {@code @ManyToMany} /
 * {@code @ElementCollection}).
 *
 * <p>
 * {@code RelationPath} is the chaining node for multi-hop
 * predicates. Use {@link #through} to descend into the related
 * entity's path constants ({@code CompanyPaths.DEPARTMENTS.through(DepartmentPaths.NAME).startsWith("Eng")}).
 * For collection relationships ({@link Cardinality#COLLECTION}),
 * additional operators expose collection-level predicates
 * ({@link #isEmpty}, {@link #isNotEmpty}, {@link #sizeEq},
 * {@link #containsValue}, {@link #containsAll}).
 * </p>
 *
 * <p>
 * The persistence chain renders predicates that cross a collection
 * boundary as {@code EXISTS (subquery)} clauses to avoid the
 * cartesian-product duplication that a plain {@code JOIN} on a
 * {@code *ToMany} would cause; this is shared with the wire-form
 * surface and applies to programmatic predicates equally.
 * </p>
 *
 * {@snippet :
 *
 * FilterPredicate p = CompanyPaths.DEPARTMENTS.through(DepartmentPaths.NAME).startsWith("Eng");
 *
 * FilterPredicate q = CompanyPaths.TAGS.isNotEmpty();
 *
 * FilterPredicate r = CompanyPaths.TAGS.containsValue("premium");
 * }
 *
 * @param  <P> the related-paths type — typically the generated
 *             {@code {Related}Paths} class. Phantom marker for
 *             type-checked back-references.
 * @author     Malcolm Rozé
 * @see        FilterPredicate
 * @see        ScalarPath
 * @see        EmbeddablePath
 * @since      0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.AvoidFieldNameMatchingMethodName", "PMD.LinguisticNaming"
})
public final class RelationPath<P> {

    /** Parameter name used in null-checks for segment arguments. */
    private static final String SEGMENT = "segment";

    /** Error message when a segment argument is blank. */
    private static final String SEGMENT_BLANK_ERROR = "segment must not be blank";

    /** Parameter name used in null-checks for inner-path arguments. */
    private static final String INNER = "inner";

    /** The dotted segment for this relationship. */
    private final String segment;

    /** The relationship cardinality — drives operator availability. */
    private final Cardinality cardinality;

    private RelationPath(final String segment, final Cardinality cardinality) {

        this.segment = segment;
        this.cardinality = cardinality;
    }

    /**
     * Creates a singular-association {@code RelationPath}
     * ({@code @ManyToOne} / {@code @OneToOne}). Generated
     * {@code {Entity}Paths} constants call this factory.
     *
     * @param  segment the property segment ({@code "company"}).
     * @param  <P>     the related-paths type marker.
     * @return         the {@code RelationPath} value.
     */
    public static <P> RelationPath<P> singular(final String segment) {

        Objects.requireNonNull(segment, SEGMENT);

        if (segment.isBlank()) {

            throw new IllegalArgumentException(SEGMENT_BLANK_ERROR);
        }
        return new RelationPath<>(segment, Cardinality.SINGULAR);
    }

    /**
     * Creates a collection-association {@code RelationPath}
     * ({@code @OneToMany} / {@code @ManyToMany} /
     * {@code @ElementCollection}). Generated {@code {Entity}Paths}
     * constants call this factory.
     *
     * @param  segment the property segment ({@code "departments"}).
     * @param  <P>     the related-paths type marker.
     * @return         the {@code RelationPath} value.
     */
    public static <P> RelationPath<P> collection(final String segment) {

        Objects.requireNonNull(segment, SEGMENT);

        if (segment.isBlank()) {

            throw new IllegalArgumentException(SEGMENT_BLANK_ERROR);
        }
        return new RelationPath<>(segment, Cardinality.COLLECTION);
    }

    /**
     * Returns this relationship's segment string.
     *
     * @return the segment.
     */
    public String segment() {

        return segment;
    }

    /**
     * Returns this relationship's cardinality.
     *
     * @return the cardinality.
     */
    public Cardinality cardinality() {

        return cardinality;
    }

    /**
     * Returns a new {@code RelationPath} with the given prefix
     * prepended ({@code "{prefix}.{segment}"}). Cardinality is
     * preserved.
     *
     * @param  prefix the prefix to prepend.
     * @return        a new {@code RelationPath} with the prefixed
     *                segment.
     */
    public RelationPath<P> prefixedWith(final String prefix) {

        Objects.requireNonNull(prefix, "prefix");
        return new RelationPath<>(prefix + '.' + segment, cardinality);
    }

    /**
     * Chains through to a scalar leaf inside the related entity.
     *
     * @param  scalar the inner scalar path.
     * @param  <T>    the leaf Java type.
     * @return        a new {@link ScalarPath} targeting the inner
     *                leaf with this relationship's segment prefix.
     */
    public <T> ScalarPath<T> through(final ScalarPath<T> scalar) {

        Objects.requireNonNull(scalar, "scalar");
        return scalar.prefixedWith(segment);
    }

    /**
     * Chains through to another relationship inside the related
     * entity.
     *
     * @param  inner the inner relationship path.
     * @param  <Q>   the inner-paths type marker.
     * @return       a new {@code RelationPath} targeting the inner
     *               relationship with this segment prefix.
     */
    public <Q> RelationPath<Q> through(final RelationPath<Q> inner) {

        Objects.requireNonNull(inner, INNER);
        return inner.prefixedWith(segment);
    }

    /**
     * Chains through to an embeddable inside the related entity.
     *
     * @param  inner the inner embeddable path.
     * @param  <Q>   the inner-paths type marker.
     * @return       a new {@code EmbeddablePath} targeting the
     *               inner embeddable with this segment prefix.
     */
    public <Q> EmbeddablePath<Q> through(final EmbeddablePath<Q> inner) {

        Objects.requireNonNull(inner, INNER);
        return EmbeddablePath.<Q>of(segment + '.' + inner.segment());
    }

    /**
     * Empty-collection predicate
     * ({@code SIZE(collection) = 0}).
     *
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate isEmpty() {

        requireCollection(Operator.IS_EMPTY);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.IS_EMPTY));
    }

    /**
     * Non-empty-collection predicate
     * ({@code SIZE(collection) > 0}).
     *
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate isNotEmpty() {

        requireCollection(Operator.IS_NOT_EMPTY);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.IS_NOT_EMPTY));
    }

    /**
     * Collection-cardinality predicate
     * ({@code SIZE(collection) = size}).
     *
     * @param  size                  the expected size.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate sizeEq(final int size) {

        requireCollection(Operator.SIZE_EQ);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.SIZE_EQ, size));
    }

    /**
     * Collection-cardinality predicate
     * ({@code SIZE(collection) > size}).
     *
     * @param  size                  the strict lower bound.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate sizeGt(final int size) {

        requireCollection(Operator.SIZE_GT);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.SIZE_GT, size));
    }

    /**
     * Collection-cardinality predicate
     * ({@code SIZE(collection) >= size}).
     *
     * @param  size                  the inclusive lower bound.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate sizeGte(final int size) {

        requireCollection(Operator.SIZE_GTE);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.SIZE_GTE, size));
    }

    /**
     * Collection-cardinality predicate
     * ({@code SIZE(collection) < size}).
     *
     * @param  size                  the strict upper bound.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate sizeLt(final int size) {

        requireCollection(Operator.SIZE_LT);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.SIZE_LT, size));
    }

    /**
     * Collection-cardinality predicate
     * ({@code SIZE(collection) <= size}).
     *
     * @param  size                  the inclusive upper bound.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate sizeLte(final int size) {

        requireCollection(Operator.SIZE_LTE);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.SIZE_LTE, size));
    }

    /**
     * Collection-membership predicate
     * ({@code value MEMBER OF collection}). Use this on element
     * collections of basic types or on relationship collections to
     * test whether the collection contains a specific value.
     *
     * @param  value                 the candidate element.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate containsValue(final @Nullable Object value) {

        requireCollection(Operator.MEMBER_OF);
        return new FilterPredicate.Leaf(FilterCriterion.of(segment, Operator.MEMBER_OF, value));
    }

    /**
     * Collection-superset predicate (every value is a member of
     * the collection).
     *
     * @param  values                the candidate elements.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate containsAll(final Object... values) {

        requireCollection(Operator.CONTAINS_ALL);
        return new FilterPredicate.Leaf(
            FilterCriterion.in(segment, Operator.CONTAINS_ALL, new ArrayList<>(Arrays.asList(values))));
    }

    /**
     * Collection-superset predicate (every value is a member of
     * the collection).
     *
     * @param  values                the candidate elements.
     * @return                       the leaf predicate.
     * @throws IllegalStateException if this is a singular
     *                               relationship.
     */
    public FilterPredicate containsAll(final List<? extends @Nullable Object> values) {

        requireCollection(Operator.CONTAINS_ALL);
        return new FilterPredicate.Leaf(FilterCriterion.in(segment, Operator.CONTAINS_ALL, new ArrayList<>(values)));
    }

    private void requireCollection(final Operator operator) {

        if (cardinality != Cardinality.COLLECTION) {

            throw new IllegalStateException(
                operator + " is only valid on collection relationships, not on '" + segment + "' (singular)");
        }
    }

    /**
     * The relationship cardinality — controls which operators are
     * exposed.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Cardinality {

        /**
         * Singular association ({@code @ManyToOne} /
         * {@code @OneToOne}) — only chaining is meaningful.
         */
        SINGULAR,

        /**
         * Collection association ({@code @OneToMany} /
         * {@code @ManyToMany} / {@code @ElementCollection}) —
         * exposes collection-level operators in addition to
         * chaining.
         */
        COLLECTION
    }
}
