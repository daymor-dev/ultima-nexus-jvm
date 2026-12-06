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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The comparison operators a filter criterion can apply to a
 * property.
 *
 * <p>
 * Each operator declares its expected {@link Arity} so that the
 * {@link Filter} annotation, resolvers parsing the wire format,
 * and persistence adapters compiling the predicate share a single
 * source of truth for how many values the operator consumes.
 * </p>
 *
 * <p>
 * The operator vocabulary is organised in three concentric
 * families:
 * </p>
 * <ul>
 * <li>The base scalar / collection operators (e.g.
 * {@link #EQ}, {@link #LIKE}, {@link #BETWEEN},
 * {@link #IN}, {@link #MEMBER_OF}, {@link #SIZE_EQ}).</li>
 * <li>The case-insensitive {@code I_*} family ({@link #I_EQ},
 * {@link #I_NEQ}, {@link #I_LIKE}, {@link #I_STARTS_WITH},
 * {@link #I_ENDS_WITH}, {@link #I_CONTAINS}) — string-only
 * variants that compile to {@code lower(field) <op> lower(value)}.</li>
 * <li>The {@code NOT_*} negation family ({@link #NOT_LIKE},
 * {@link #NOT_STARTS_WITH}, {@link #NOT_ENDS_WITH},
 * {@link #NOT_CONTAINS}, {@link #NOT_IN}, {@link #NOT_BETWEEN}
 * and the case-insensitive variants {@link #NOT_I_LIKE} ...) —
 * each compiles to the negation of the corresponding positive
 * predicate.</li>
 * </ul>
 *
 * {@snippet :
 *
 * if (Operator.BETWEEN.arity().acceptsValues(2)) {
 *
 *     // ok
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum Operator {

    /** Equality: {@code field = value}. */
    EQ(Arity.UNARY),

    /** Inequality: {@code field <> value}. */
    NEQ(Arity.UNARY),

    /** SQL {@code LIKE} with caller-provided pattern (including wildcards). */
    LIKE(Arity.UNARY),

    /** {@code field LIKE 'value%'} — value must not contain wildcards. */
    STARTS_WITH(Arity.UNARY),

    /** {@code field LIKE '%value'} — value must not contain wildcards. */
    ENDS_WITH(Arity.UNARY),

    /** {@code field LIKE '%value%'} — value must not contain wildcards. */
    CONTAINS(Arity.UNARY),

    /** Greater-than: {@code field > value}. */
    GT(Arity.UNARY),

    /** Greater-than-or-equal: {@code field >= value}. */
    GTE(Arity.UNARY),

    /** Less-than: {@code field < value}. */
    LT(Arity.UNARY),

    /** Less-than-or-equal: {@code field <= value}. */
    LTE(Arity.UNARY),

    /** Inclusive range: {@code field BETWEEN low AND high}. */
    BETWEEN(Arity.BINARY),

    /** Set membership: {@code field IN (v1, v2, ...)}. */
    IN(Arity.VARIADIC),

    /** Null check: {@code field IS NULL}. Carries no values. */
    IS_NULL(Arity.NULLARY),

    /** Null check: {@code field IS NOT NULL}. Carries no values. */
    IS_NOT_NULL(Arity.NULLARY),

    /**
     * Case-insensitive equality: {@code lower(field) = lower(value)}.
     * Restricted to {@code String} properties.
     */
    I_EQ(Arity.UNARY),

    /**
     * Case-insensitive inequality: {@code lower(field) <> lower(value)}.
     * Restricted to {@code String} properties.
     */
    I_NEQ(Arity.UNARY),

    /**
     * Case-insensitive {@code LIKE} with caller-provided pattern:
     * {@code lower(field) LIKE lower(value)}. Wildcards in the
     * pattern remain caller-controlled.
     */
    I_LIKE(Arity.UNARY),

    /**
     * Case-insensitive prefix match:
     * {@code lower(field) LIKE lower(value) || '%'}. Wildcards in
     * the value are escaped.
     */
    I_STARTS_WITH(Arity.UNARY),

    /**
     * Case-insensitive suffix match:
     * {@code lower(field) LIKE '%' || lower(value)}. Wildcards in
     * the value are escaped.
     */
    I_ENDS_WITH(Arity.UNARY),

    /**
     * Case-insensitive substring match:
     * {@code lower(field) LIKE '%' || lower(value) || '%'}.
     * Wildcards in the value are escaped.
     */
    I_CONTAINS(Arity.UNARY),

    /** Negation of {@link #LIKE}: {@code field NOT LIKE pattern}. */
    NOT_LIKE(Arity.UNARY),

    /** Negation of {@link #STARTS_WITH}. */
    NOT_STARTS_WITH(Arity.UNARY),

    /** Negation of {@link #ENDS_WITH}. */
    NOT_ENDS_WITH(Arity.UNARY),

    /** Negation of {@link #CONTAINS} (string substring). */
    NOT_CONTAINS(Arity.UNARY),

    /** Negation of {@link #IN}: {@code field NOT IN (v1, v2, ...)}. */
    NOT_IN(Arity.VARIADIC),

    /** Negation of {@link #BETWEEN}: {@code field NOT BETWEEN low AND high}. */
    NOT_BETWEEN(Arity.BINARY),

    /** Negation of {@link #I_LIKE}. */
    NOT_I_LIKE(Arity.UNARY),

    /** Negation of {@link #I_STARTS_WITH}. */
    NOT_I_STARTS_WITH(Arity.UNARY),

    /** Negation of {@link #I_ENDS_WITH}. */
    NOT_I_ENDS_WITH(Arity.UNARY),

    /** Negation of {@link #I_CONTAINS}. */
    NOT_I_CONTAINS(Arity.UNARY),

    /** Collection element membership: {@code value MEMBER OF field}. */
    MEMBER_OF(Arity.UNARY),

    /** Collection contains every supplied value: conjunction of {@code MEMBER OF} predicates. */
    CONTAINS_ALL(Arity.VARIADIC),

    /** Collection cardinality equals: {@code SIZE(field) = value}. */
    SIZE_EQ(Arity.UNARY),

    /** Collection cardinality strict greater than: {@code SIZE(field) > value}. */
    SIZE_GT(Arity.UNARY),

    /** Collection cardinality greater than or equal: {@code SIZE(field) >= value}. */
    SIZE_GTE(Arity.UNARY),

    /** Collection cardinality strict less than: {@code SIZE(field) < value}. */
    SIZE_LT(Arity.UNARY),

    /** Collection cardinality less than or equal: {@code SIZE(field) <= value}. */
    SIZE_LTE(Arity.UNARY),

    /** Collection emptiness: {@code field IS EMPTY}. Carries no values. */
    IS_EMPTY(Arity.NULLARY),

    /** Collection non-emptiness: {@code field IS NOT EMPTY}. Carries no values. */
    IS_NOT_EMPTY(Arity.NULLARY),

    /**
     * PostgreSQL full-text search match:
     * {@code search_vector @@ plainto_tsquery('english', value)}.
     *
     * <p>
     * Auto-registered on the synthetic {@code searchVector}
     * property of entities that declare
     * {@code @Schema(searchable = ...)} or annotate at least one
     * field with {@code @Searchable}. The single value carries
     * the user-supplied search term as a {@link String}.
     * </p>
     */
    MATCHES(Arity.UNARY);

    /** The number of values this operator consumes. */
    private final Arity valueArity;

    Operator(final Arity arityValue) {

        this.valueArity = arityValue;
    }

    /**
     * Returns the value-count contract for this operator.
     *
     * @return the operator's arity.
     */
    public Arity arity() {

        return valueArity;
    }

    /**
     * The number of values an {@link Operator} consumes from a
     * filter criterion.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Arity {

        /** No values (e.g. {@code IS NULL}). */
        NULLARY,

        /** Exactly one value (e.g. {@code EQ}, {@code GT}). */
        UNARY,

        /** Exactly two values (e.g. {@code BETWEEN}). */
        BINARY,

        /** One or more values (e.g. {@code IN}). */
        VARIADIC;

        /**
         * Returns whether the given value count satisfies this
         * arity.
         *
         * @param  count the number of values supplied.
         * @return       {@code true} if {@code count} is valid for
         *               this arity.
         */
        public boolean acceptsValues(final int count) {

            return switch (this) {

                case NULLARY -> count == 0;
                case UNARY -> count == 1;
                case BINARY -> count == 2;
                case VARIADIC -> count >= 1;
            };
        }
    }
}
