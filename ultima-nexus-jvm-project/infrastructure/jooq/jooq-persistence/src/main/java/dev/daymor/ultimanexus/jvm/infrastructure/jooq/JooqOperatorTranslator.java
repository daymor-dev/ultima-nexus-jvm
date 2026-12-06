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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.List;

import org.jooq.Condition;
import org.jooq.Field;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;

/**
 * Translates one framework filter operator into a jOOQ condition.
 *
 * <p>
 * The scalar comparison operators — equality, ordering, range,
 * set-membership, string matching with its case-insensitive and negated
 * variants, and null tests — each map to the equivalent jOOQ call.
 * Collection-cardinality and regular-expression operators do not model
 * anything a flat relational column has, and are rejected with a message
 * that says so.
 * </p>
 *
 * {@snippet :
 *
 * Condition condition = JooqOperatorTranslator.translate(field, Operator.EQ, List.of("REF-1"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqConditionFactory
 * @since  0.9.0
 */
final class JooqOperatorTranslator {

    private JooqOperatorTranslator() {

        // Not instantiable
    }

    /**
     * Translates the operator into a condition over the column.
     *
     * @param  field    the column being compared.
     * @param  operator the framework filter operator.
     * @param  values   the criterion's values.
     * @return          the jOOQ condition.
     */
    @SuppressWarnings("PMD.CyclomaticComplexity")
    static
        Condition translate(final Field<Object> field, final Operator operator, final List<@Nullable Object> values) {

        return switch (operator) {

            case EQ -> field.eq(value(values, 0));
            case NEQ -> field.ne(value(values, 0));
            case GT -> field.gt(value(values, 0));
            case GTE -> field.ge(value(values, 0));
            case LT -> field.lt(value(values, 0));
            case LTE -> field.le(value(values, 0));
            case BETWEEN -> field.between(value(values, 0), value(values, 1));
            case NOT_BETWEEN -> field.notBetween(value(values, 0), value(values, 1));
            case IN -> field.in(values);
            case NOT_IN -> field.notIn(values);
            case IS_NULL -> field.isNull();
            case IS_NOT_NULL -> field.isNotNull();
            case LIKE -> field.like(text(values, 0));
            case NOT_LIKE -> field.notLike(text(values, 0));
            case STARTS_WITH -> field.like(text(values, 0) + "%");
            case ENDS_WITH -> field.like("%" + text(values, 0));
            case CONTAINS -> field.contains(text(values, 0));
            case NOT_CONTAINS -> field.notContains(text(values, 0));
            case I_EQ -> field.equalIgnoreCase(text(values, 0));
            case I_NEQ -> field.notEqualIgnoreCase(text(values, 0));
            case I_LIKE -> field.likeIgnoreCase(text(values, 0));
            case NOT_I_LIKE -> field.notLikeIgnoreCase(text(values, 0));
            case I_STARTS_WITH -> field.likeIgnoreCase(text(values, 0) + "%");
            case NOT_I_STARTS_WITH -> field.notLikeIgnoreCase(text(values, 0) + "%");
            case I_ENDS_WITH -> field.likeIgnoreCase("%" + text(values, 0));
            case NOT_I_ENDS_WITH -> field.notLikeIgnoreCase("%" + text(values, 0));
            case I_CONTAINS -> field.containsIgnoreCase(text(values, 0));
            case NOT_I_CONTAINS -> field.notContainsIgnoreCase(text(values, 0));
            default -> throw new IllegalArgumentException("Operator "
                + operator
                + " is not supported by the jOOQ backend — it applies to collection or "
                + "regular-expression matching, which a flat relational column does not model. "
                + "Use a scalar comparison operator instead.");
        };
    }

    private static @Nullable Object value(final List<@Nullable Object> values, final int index) {

        if (index >= values.size()) {

            throw new IllegalArgumentException("Missing filter value at index " + index + '.');
        }
        return values.get(index);
    }

    static String text(final List<@Nullable Object> values, final int index) {

        final Object raw = value(values, index);

        if (raw == null) {

            throw new IllegalArgumentException("String filter value at index " + index + " must not be null.");
        }
        return raw.toString();
    }
}
