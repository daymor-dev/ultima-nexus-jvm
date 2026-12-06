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

package dev.daymor.ultimanexus.jvm.application.contract.filter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * An ordered list of {@link FilterCriterion} values combined by
 * either logical conjunction (default) or logical disjunction.
 *
 * <p>
 * A request matches a row when every criterion matches the row;
 * the request is empty when no criteria are provided, in which
 * case it matches every row. The criteria order is preserved so
 * persistence adapters can render predicates deterministically
 * for query plan caching, but order has no semantic effect.
 * </p>
 *
 * <p>
 * When {@link #combineWithOr()} returns {@code true}, the
 * persistence adapter combines the criteria with logical
 * disjunction ({@code OR}) instead of conjunction ({@code AND}).
 * This is exposed on the wire as the top-level {@code ?or=true}
 * query parameter; in code, callers can build a disjunctive
 * request via {@link #any(FilterCriterion...)} /
 * {@link #any(List)}. Mixed AND/OR boolean trees are intentionally
 * not supported by this contract — for arbitrary boolean
 * expressions, compose hand-rolled JPA {@code Specification}
 * predicates via the {@code customSpec} escape hatch.
 * </p>
 *
 * {@snippet :
 *
 * FilterRequest request = FilterRequest.of(FilterCriterion.of("name", Operator.LIKE, "Acme%"),
 *     FilterCriterion.of("status", Operator.EQ, "ACTIVE"));
 *
 * FilterRequest searchAcrossFields = FilterRequest.any(FilterCriterion.of("name", Operator.I_CONTAINS, "acme"),
 *     FilterCriterion.of("description", Operator.I_CONTAINS, "acme"));
 * }
 *
 * @param  criteria      The filter directives; defensively
 *                       copied. May be empty for "match all".
 * @param  combineWithOr {@code true} to combine the criteria
 *                       with logical disjunction; {@code false}
 *                       (the default) for logical conjunction.
 * @author               Malcolm Rozé
 * @see                  FilterCriterion
 * @since                0.9.0
 */
public record FilterRequest(List<FilterCriterion> criteria, boolean combineWithOr) {

    /** A shared empty request matching every row. */
    private static final FilterRequest EMPTY = new FilterRequest(List.of(), false);

    /**
     * Canonical constructor defensively copying {@code criteria}.
     */
    public FilterRequest {

        Objects.requireNonNull(criteria, "criteria");
        criteria = List.copyOf(criteria);
    }

    /**
     * Narrows this request by another: a row must satisfy both.
     *
     * <p>
     * A request is a flat list of criteria joined by AND or by OR, so a conjunction of two is expressible only
     * when neither is an alternative of several criteria. When one is, the conjunction would have to mix the two
     * joiners in one list, which silently changes what either means; it is refused instead.
     * </p>
     *
     * {@snippet :
     *
     * FilterRequest linked = FilterRequest.of(FilterCriterion.in("id", Operator.IN, ids));
     *
     * FilterRequest narrowed = userFilter.and(linked);
     * }
     *
     * @param  other                 the request that must also hold.
     * @return                       a request matching only rows both match; this one or {@code other} when the other
     *                               is empty.
     * @throws InvalidInputException when either request combines several criteria with OR.
     */
    public FilterRequest and(final FilterRequest other) {

        Objects.requireNonNull(other, "other");

        if (other.isEmpty()) {

            return this;
        }

        if (isEmpty()) {

            return other;
        }

        if (isAlternative() || other.isAlternative()) {

            throw new InvalidInputException(
                "or: a list scoped to a related row cannot also combine its filters with or; drop the or parameter");
        }
        final List<FilterCriterion> merged = new ArrayList<>(criteria.size() + other.criteria.size());
        merged.addAll(criteria);
        merged.addAll(other.criteria);
        return new FilterRequest(merged, false);
    }

    private boolean isAlternative() {

        return combineWithOr && criteria.size() > 1;
    }

    /**
     * Returns the empty filter request, which matches every row.
     *
     * @return a shared empty {@code FilterRequest}.
     */
    public static FilterRequest empty() {

        return EMPTY;
    }

    /**
     * Creates an AND-combined request from the given criteria.
     *
     * @param  criteria the filter directives to apply.
     * @return          a new {@code FilterRequest}.
     */
    public static FilterRequest of(final FilterCriterion... criteria) {

        return new FilterRequest(List.of(criteria), false);
    }

    /**
     * Creates an AND-combined request from the given criteria.
     *
     * @param  criteria the filter directives to apply.
     * @return          a new {@code FilterRequest}.
     */
    public static FilterRequest of(final List<FilterCriterion> criteria) {

        return new FilterRequest(criteria, false);
    }

    /**
     * Creates a request from the given criteria, switching between
     * conjunction and disjunction based on the supplied flag.
     *
     * <p>
     * Used by generated code that resolves the {@code combineWithOr}
     * flag from a wire-form parameter (e.g.
     * {@code Boolean.TRUE.equals(or)}) without having to branch
     * between {@link #of(List)} and {@link #any(List)} call sites.
     * </p>
     *
     * @param  criteria      the filter directives to apply.
     * @param  combineWithOr {@code true} for disjunction,
     *                       {@code false} for conjunction.
     * @return               a new {@code FilterRequest}.
     */
    public static FilterRequest of(final List<FilterCriterion> criteria, final boolean combineWithOr) {

        return new FilterRequest(criteria, combineWithOr);
    }

    /**
     * Creates an OR-combined request from the given criteria.
     *
     * @param  criteria the filter directives to apply with
     *                  disjunction.
     * @return          a new disjunctive {@code FilterRequest}.
     */
    public static FilterRequest any(final FilterCriterion... criteria) {

        return new FilterRequest(List.of(criteria), true);
    }

    /**
     * Creates an OR-combined request from the given criteria.
     *
     * @param  criteria the filter directives to apply with
     *                  disjunction.
     * @return          a new disjunctive {@code FilterRequest}.
     */
    public static FilterRequest any(final List<FilterCriterion> criteria) {

        return new FilterRequest(criteria, true);
    }

    /**
     * Returns whether this request is empty (matches every row).
     *
     * @return {@code true} if there are no criteria.
     */
    public boolean isEmpty() {

        return criteria.isEmpty();
    }
}
