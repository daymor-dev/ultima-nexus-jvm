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

import java.util.Map;
import java.util.Objects;

import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

/**
 * Translates a business key into the condition that selects the one row holding it.
 *
 * <p>
 * A single-column key is the value itself; a compound key is a map from each key property to its value, in the shape
 * the
 * generated lookups pass it. Every column takes part, so a partial key never matches a row. The value is bound as the
 * column's own type, and an enum is compared by its name, the way the entity stores it.
 * </p>
 *
 * {@snippet :
 *
 * Condition bySku = JooqBusinessKey.condition("SKU-1", Map.of("sku", TABLE.SKU));
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOwnedRows
 * @since  0.9.0
 */
public final class JooqBusinessKey {

    /** The number of key columns of a key that is its own value. */
    private static final int SINGLE = 1;

    private JooqBusinessKey() {

        // Not instantiable
    }

    /**
     * Builds the condition selecting the row with the key.
     *
     * @param  businessKey              the key: the value of the only column, or a map of every column's value for a
     *                                  compound key.
     * @param  columns                  the key columns by their entity property, in declaration order.
     * @return                          the condition, which holds only when every column equals its value.
     * @throws IllegalArgumentException when a compound key lacks a column or a key has no column.
     */
    public static Condition condition(final Object businessKey, final Map<String, ? extends Field<?>> columns) {

        Objects.requireNonNull(businessKey, "businessKey");

        if (columns.isEmpty()) {

            throw new IllegalArgumentException("A business key needs at least one column");
        }

        if (columns.size() == SINGLE) {

            return equal(columns.values().iterator().next(), businessKey);
        }

        if (!(businessKey instanceof final Map<?, ?> values)) {

            throw new IllegalArgumentException("A compound business key is a map of its property values");
        }
        Condition condition = DSL.noCondition();

        for (final Map.Entry<String, ? extends Field<?>> column: columns.entrySet()) {

            if (!values.containsKey(column.getKey())) {

                throw new IllegalArgumentException("The business key lacks the property " + column.getKey());
            }
            condition = condition.and(equal(column.getValue(), values.get(column.getKey())));
        }
        return condition;
    }

    @SuppressWarnings("unchecked")
    private static Condition equal(final Field<?> column, final @Nullable Object value) {

        final Field<Object> typed = (Field<Object>) column;

        if (value == null) {

            return typed.isNull();
        }

        if (value instanceof final Enum<?> constant) {

            return typed.eq(DSL.val(constant.name(), typed));
        }
        return typed.eq(DSL.val(value, typed));
    }
}
