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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;

/**
 * A single filter directive: a property, an {@link Operator}, and
 * the values the operator consumes.
 *
 * <p>
 * Multiple {@code FilterCriterion} values are composed into a
 * {@link FilterRequest} by logical conjunction (each criterion
 * narrows the result set further). The constructor enforces that
 * the {@code values} count matches the operator's
 * {@link Operator.Arity}. Individual list entries may be
 * {@code null} so callers can express patterns such as
 * {@code field IN (a, null, c)}.
 * </p>
 *
 * {@snippet :
 *
 * FilterCriterion byName = FilterCriterion.of("name", Operator.EQ, "Acme");
 *
 * FilterCriterion byRange = FilterCriterion.of("createdAt", Operator.BETWEEN, start, end);
 *
 * FilterCriterion isActive = FilterCriterion.of("deletedAt", Operator.IS_NULL);
 * }
 *
 * @param  field    The property name. Must not be {@code null} or
 *                  blank.
 * @param  operator The operator to apply.
 * @param  values   The values the operator consumes; defensively
 *                  copied, may contain {@code null} entries.
 * @author          Malcolm Rozé
 * @see             Operator
 * @see             FilterRequest
 * @since           0.9.0
 */
public record FilterCriterion(String field, Operator operator, List<@Nullable Object> values) {

    /**
     * Canonical constructor performing null and arity validation
     * and defensively copying {@code values}.
     */
    public FilterCriterion {

        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(values, "values");

        if (field.isBlank()) {

            throw new IllegalArgumentException("field must not be blank");
        }
        values = Collections.unmodifiableList(new ArrayList<>(values));

        if (!operator.arity().acceptsValues(values.size())) {

            throw new IllegalArgumentException("operator "
                + operator
                + " requires arity "
                + operator.arity()
                + " but received "
                + values.size()
                + " value(s)");
        }
    }

    /**
     * Creates a criterion for an operator that consumes a single
     * value (e.g. {@link Operator#EQ}, {@link Operator#LIKE}).
     *
     * @param  field    the property name.
     * @param  operator the operator; must accept a single value.
     * @param  value    the value the operator consumes; may be
     *                  {@code null}.
     * @return          a new {@code FilterCriterion}.
     */
    public static FilterCriterion of(final String field, final Operator operator, final @Nullable Object value) {

        return new FilterCriterion(field, operator, Collections.singletonList(value));
    }

    /**
     * Creates a criterion for {@link Operator#BETWEEN}.
     *
     * @param  field    the property name.
     * @param  operator the operator; must be {@link Operator#BETWEEN}.
     * @param  low      the inclusive lower bound; may be {@code null}.
     * @param  high     the inclusive upper bound; may be
     *                  {@code null}.
     * @return          a new {@code FilterCriterion}.
     */
    public static FilterCriterion of(
        final String field, final Operator operator, final @Nullable Object low, final @Nullable Object high) {

        return new FilterCriterion(field, operator, Arrays.asList(low, high));
    }

    /**
     * Creates a criterion for an operator that consumes no values
     * ({@link Operator#IS_NULL}, {@link Operator#IS_NOT_NULL}).
     *
     * @param  field    the property name.
     * @param  operator the operator; must be a nullary operator.
     * @return          a new {@code FilterCriterion}.
     */
    public static FilterCriterion of(final String field, final Operator operator) {

        return new FilterCriterion(field, operator, List.of());
    }

    /**
     * Creates a criterion for {@link Operator#IN} with a list of
     * values.
     *
     * @param  field    the property name.
     * @param  operator the operator; must be {@link Operator#IN}.
     * @param  values   the values the operator consumes; the list
     *                  may contain {@code null} entries.
     * @return          a new {@code FilterCriterion}.
     */
    public static FilterCriterion in(final String field, final Operator operator, final List<@Nullable Object> values) {

        return new FilterCriterion(field, operator, values);
    }
}
