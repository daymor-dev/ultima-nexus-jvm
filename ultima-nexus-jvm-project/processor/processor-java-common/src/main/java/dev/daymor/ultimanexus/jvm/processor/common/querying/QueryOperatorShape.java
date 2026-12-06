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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * Classifies a string operator label into the wire-shape group
 * that drives both component emission (typed record) and
 * criterion folding ({@code toFilterRequest()} body) — letting
 * {@link QueryRequestRecordGenerator} stay a one-line dispatch
 * over the classified shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum QueryOperatorShape {

    /** Single-value of the property's Java type. */
    UNARY_TYPED {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            sink.add(
                new QueryRequestComponent(context.policy.componentName(dottedPath, OperatorNaming.pascal(context.op)),
                    context.boxedType, context.op, dottedPath));
        }
    },
    /** Single-value {@code String} (LIKE/STARTS_WITH/ENDS_WITH). */
    UNARY_STRING {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            sink.add(
                new QueryRequestComponent(context.policy.componentName(dottedPath, OperatorNaming.pascal(context.op)),
                    ClassName.get(String.class), context.op, dottedPath));
        }
    },
    /**
     * Two components: {@code {prop}BetweenStart}/{@code BetweenEnd} (or
     * {@code {prop}NotBetweenStart}/{@code NotBetweenEnd} for the
     * negation variant).
     */
    BETWEEN {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            final BetweenNaming naming = BetweenNaming.forOperator(context.op);
            sink.add(new QueryRequestComponent(context.policy.componentName(dottedPath, naming.startSuffix()),
                context.boxedType, naming.startLabel(), dottedPath));
            sink.add(new QueryRequestComponent(context.policy.componentName(dottedPath, naming.endSuffix()),
                context.boxedType, naming.endLabel(), dottedPath));
        }
    },
    /** {@code List<T>} component — Spring binds repeats natively (used by IN and CONTAINS_ALL). */
    VARIADIC_LIST {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            sink.add(
                new QueryRequestComponent(context.policy.componentName(dottedPath, OperatorNaming.pascal(context.op)),
                    ParameterizedTypeName.get(ClassName.get(List.class), context.boxedType), context.op, dottedPath));
        }
    },
    /** {@code Integer}-valued component for cardinality operators ({@code SIZE_*}). */
    UNARY_INTEGER {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            sink.add(
                new QueryRequestComponent(context.policy.componentName(dottedPath, OperatorNaming.pascal(context.op)),
                    ClassName.get(Integer.class), context.op, dottedPath));
        }
    },
    /**
     * {@code Boolean} component — presence + true triggers the predicate (used by
     * IS_NULL/IS_NOT_NULL/IS_EMPTY/IS_NOT_EMPTY).
     */
    NULLARY {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            sink.add(
                new QueryRequestComponent(context.policy.componentName(dottedPath, OperatorNaming.pascal(context.op)),
                    ClassName.get(Boolean.class), context.op, dottedPath));
        }
    },
    /** Unknown operator — skip silently for forward compatibility. */
    SKIP {

        @Override
        void contribute(
            final List<QueryRequestComponent> sink, final ComponentContext context, final String dottedPath) {

            // no-op — unknown operator is silently ignored
        }
    };

    /** Operator label for {@code IN}. */
    public static final String IN_LABEL = "IN";

    /** Operator label for {@code BETWEEN}. */
    public static final String BETWEEN_LABEL = "BETWEEN";

    /** Operator label for {@code IS_NULL}. */
    public static final String IS_NULL_LABEL = "IS_NULL";

    /** Operator label for {@code IS_NOT_NULL}. */
    public static final String IS_NOT_NULL_LABEL = "IS_NOT_NULL";

    /** Operator label for {@code CONTAINS} (string substring match). */
    public static final String CONTAINS_LABEL = "CONTAINS";

    /** Operator label for {@code MEMBER_OF} (collection element membership). */
    public static final String MEMBER_OF_LABEL = "MEMBER_OF";

    /** Operator label for {@code CONTAINS_ALL} (collection contains every value). */
    public static final String CONTAINS_ALL_LABEL = "CONTAINS_ALL";

    /** Operator label for {@code NOT_IN}. */
    public static final String NOT_IN_LABEL = "NOT_IN";

    /** Operator label for {@code NOT_BETWEEN}. */
    public static final String NOT_BETWEEN_LABEL = "NOT_BETWEEN";

    /** Operator label for {@code IS_EMPTY}. */
    public static final String IS_EMPTY_LABEL = "IS_EMPTY";

    /** Operator label for {@code IS_NOT_EMPTY}. */
    public static final String IS_NOT_EMPTY_LABEL = "IS_NOT_EMPTY";

    /** Operator label for {@code MATCHES} (PostgreSQL full-text search). */
    public static final String MATCHES_LABEL = "MATCHES";

    /** Operator label for the start half of a between range. */
    public static final String BETWEEN_START_LABEL = "BETWEEN_START";

    /** Operator label for the end half of a between range. */
    public static final String BETWEEN_END_LABEL = "BETWEEN_END";

    /** Operator label for the start half of a NOT-between range. */
    public static final String NOT_BETWEEN_START_LABEL = "NOT_BETWEEN_START";

    /** Operator label for the end half of a NOT-between range. */
    public static final String NOT_BETWEEN_END_LABEL = "NOT_BETWEEN_END";

    /** Component-name suffix for the start half of a between range. */
    static final String BETWEEN_START_SUFFIX = "BetweenStart";

    /** Component-name suffix for the end half of a between range. */
    static final String BETWEEN_END_SUFFIX = "BetweenEnd";

    /** Component-name suffix for the start half of a NOT-between range. */
    static final String NOT_BETWEEN_START_SUFFIX = "NotBetweenStart";

    /** Component-name suffix for the end half of a NOT-between range. */
    static final String NOT_BETWEEN_END_SUFFIX = "NotBetweenEnd";

    /** Lookup table mapping operator labels to their wire-shape group. */
    private static final Map<String, QueryOperatorShape> SHAPES = buildShapes();

    private static Map<String, QueryOperatorShape> buildShapes() {

        final Map<String, QueryOperatorShape> table = new HashMap<>();

        for (final String op: new String[] {
            "EQ", "NEQ", "GT", "GTE", "LT", "LTE", MEMBER_OF_LABEL
        }) {

            table.put(op, UNARY_TYPED);
        }

        for (final String op: new String[] {
            "LIKE", "STARTS_WITH", "ENDS_WITH", CONTAINS_LABEL, "I_EQ", "I_NEQ", "I_LIKE", "I_STARTS_WITH",
            "I_ENDS_WITH", "I_CONTAINS", "NOT_LIKE", "NOT_STARTS_WITH", "NOT_ENDS_WITH", "NOT_CONTAINS", "NOT_I_LIKE",
            "NOT_I_STARTS_WITH", "NOT_I_ENDS_WITH", "NOT_I_CONTAINS", MATCHES_LABEL
        }) {

            table.put(op, UNARY_STRING);
        }

        for (final String op: new String[] {
            "SIZE_EQ", "SIZE_GT", "SIZE_GTE", "SIZE_LT", "SIZE_LTE"
        }) {

            table.put(op, UNARY_INTEGER);
        }
        table.put(BETWEEN_LABEL, BETWEEN);
        table.put(NOT_BETWEEN_LABEL, BETWEEN);
        table.put(IN_LABEL, VARIADIC_LIST);
        table.put(NOT_IN_LABEL, VARIADIC_LIST);
        table.put(CONTAINS_ALL_LABEL, VARIADIC_LIST);
        table.put(IS_NULL_LABEL, NULLARY);
        table.put(IS_NOT_NULL_LABEL, NULLARY);
        table.put(IS_EMPTY_LABEL, NULLARY);
        table.put(IS_NOT_EMPTY_LABEL, NULLARY);
        return Map.copyOf(table);
    }

    /**
     * Returns the shape group for the given operator label, or
     * {@link #SKIP} when the label is unknown.
     *
     * @param  op the operator label.
     * @return    the shape group.
     */
    public static QueryOperatorShape classify(final String op) {

        return SHAPES.getOrDefault(op, SKIP);
    }

    /**
     * Contributes record components to {@code sink} for the given
     * property + operator pair.
     *
     * @param sink       the target component list.
     * @param context    the operator + boxed-type + naming-policy
     *                   context for component construction.
     * @param dottedPath the dotted property path.
     */
    abstract void contribute(List<QueryRequestComponent> sink, ComponentContext context, String dottedPath);

    /**
     * Carrier for the contextual data the shape needs to build a
     * {@link QueryRequestComponent}: the operator label, the boxed
     * Java type of the property's value, and the active naming
     * policy.
     *
     * @param  op        the operator label this component
     *                   represents.
     * @param  boxedType the boxed Java type of the property
     *                   (drives {@code UNARY_TYPED} and
     *                   {@code VARIADIC_LIST} component types).
     * @param  policy    the active naming policy controlling the
     *                   component wire-name.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record ComponentContext(String op, TypeName boxedType, ComponentNamingPolicy policy) {}

    /**
     * Component-name suffixes and operator labels for the start /
     * end halves of a between-range component pair, picked by the
     * BETWEEN shape based on whether the operator is positive
     * ({@code BETWEEN}) or negated ({@code NOT_BETWEEN}).
     *
     * @param  startSuffix the suffix appended to the property name
     *                     for the start component (e.g.
     *                     {@code "BetweenStart"} or
     *                     {@code "NotBetweenStart"}).
     * @param  endSuffix   the suffix appended to the property name
     *                     for the end component.
     * @param  startLabel  the operator label carried by the start
     *                     component (e.g. {@code BETWEEN_START} or
     *                     {@code NOT_BETWEEN_START}).
     * @param  endLabel    the operator label carried by the end
     *                     component.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    record BetweenNaming(String startSuffix, String endSuffix, String startLabel, String endLabel) {

        /** Naming for the positive {@code BETWEEN} operator. */
        private static final BetweenNaming POSITIVE
            = new BetweenNaming(BETWEEN_START_SUFFIX, BETWEEN_END_SUFFIX, BETWEEN_START_LABEL, BETWEEN_END_LABEL);

        /** Naming for the negation variant {@code NOT_BETWEEN}. */
        private static final BetweenNaming NEGATIVE = new BetweenNaming(NOT_BETWEEN_START_SUFFIX,
            NOT_BETWEEN_END_SUFFIX, NOT_BETWEEN_START_LABEL, NOT_BETWEEN_END_LABEL);

        /**
         * Returns the naming bundle for the given between operator
         * label.
         *
         * @param  op the operator label
         *            ({@code BETWEEN} or {@code NOT_BETWEEN}).
         * @return    the matching naming bundle.
         */
        static BetweenNaming forOperator(final String op) {

            if (NOT_BETWEEN_LABEL.equals(op)) {

                return NEGATIVE;
            }
            return POSITIVE;
        }
    }
}
