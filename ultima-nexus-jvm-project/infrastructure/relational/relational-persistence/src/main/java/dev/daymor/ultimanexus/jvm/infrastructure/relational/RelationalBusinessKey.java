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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.query.Criteria;

/**
 * Translates a business key into the equality criteria that select the one row holding it.
 *
 * <p>
 * A single-property key is the value itself; a compound key is a map from each property name to its value, in the
 * shape the generated lookups pass it. Every property takes part, so a partial key never matches a row. The value of an
 * enum property is compared by its name, the way the entity stores it.
 * </p>
 *
 * {@snippet :
 *
 * Criteria bySku = RelationalBusinessKey.criteria("SKU-1", "sku");
 *
 * Criteria byPair = RelationalBusinessKey.criteria(Map.of("region", "EU", "code", "A1"), "region", "code");
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalConjunction
 * @since  0.9.0
 */
public final class RelationalBusinessKey {

    /** The number of properties of a key that is its own value. */
    private static final int SINGLE = 1;

    private RelationalBusinessKey() {

        // Not instantiable
    }

    /**
     * Builds the criteria selecting the row with the key.
     *
     * @param  businessKey              the key: the value of the only property, or a map of every property's value for
     *                                  a compound key.
     * @param  properties               the entity's key properties, in declaration order.
     * @return                          the criteria, which matches a row only when every property equals its value.
     * @throws IllegalArgumentException when a compound key lacks a property or a key has no property.
     */
    public static Criteria criteria(final Object businessKey, final String... properties) {

        Objects.requireNonNull(businessKey, "businessKey");

        if (properties.length == 0) {

            throw new IllegalArgumentException("A business key needs at least one property");
        }

        if (properties.length == SINGLE) {

            return equal(properties[0], businessKey);
        }

        if (!(businessKey instanceof final Map<?, ?> values)) {

            throw new IllegalArgumentException("A compound business key is a map of its property values");
        }
        Criteria criteria = Criteria.empty();

        for (final String property: properties) {

            if (!values.containsKey(property)) {

                throw new IllegalArgumentException("The business key lacks the property " + property);
            }
            criteria = RelationalConjunction.conjoin(criteria, equal(property, values.get(property)));
        }
        return criteria;
    }

    private static Criteria equal(final String property, final @Nullable Object value) {

        if (value == null) {

            return Criteria.where(property).isNull();
        }

        if (value instanceof final Enum<?> constant) {

            return Criteria.where(property).is(constant.name());
        }
        return Criteria.where(property).is(value);
    }
}
