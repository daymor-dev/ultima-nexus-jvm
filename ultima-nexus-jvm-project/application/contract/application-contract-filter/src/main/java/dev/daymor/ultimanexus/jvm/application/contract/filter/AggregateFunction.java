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

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Allowlisted aggregate functions that may appear in an
 * {@link AggregateRequest}.
 *
 * <p>
 * The allowlist is closed by design: persistence backends know
 * exactly how to translate each value to their native expression
 * language ({@code COUNT(*)}, {@code SUM(column)},
 * {@code AVG(column)}, ...) and any token outside this set is
 * rejected at parse time with a {@code 400 Bad Request}. The wire
 * representation is the lowercase enum name ({@code count},
 * {@code sum}, {@code avg}, {@code min}, {@code max}).
 * </p>
 *
 * <p>
 * {@link #COUNT} accepts both the field-less form (counts rows) and
 * the field-bound form (counts non-null values in the named column).
 * The numeric aggregates ({@link #SUM}, {@link #AVG}, {@link #MIN},
 * {@link #MAX}) require a field-bound form; backends apply each one
 * to the named column.
 * </p>
 *
 * {@snippet :
 *
 * AggregateFunction fn = AggregateFunction.fromWireName("sum");
 * // fn == AggregateFunction.SUM
 * }
 *
 * @author Malcolm Rozé
 * @see    AggregateRequest
 * @since  0.9.0
 */
public enum AggregateFunction {

    /**
     * Row count. Field-less {@code count()} counts rows; field-bound
     * {@code field.count()} counts non-null values in the named
     * column.
     */
    COUNT,

    /** Numeric sum. Requires a numeric field. */
    SUM,

    /** Numeric average. Requires a numeric field. */
    AVG,

    /** Minimum value. Requires a {@link Comparable} field. */
    MIN,

    /** Maximum value. Requires a {@link Comparable} field. */
    MAX;

    /**
     * Parses the lowercase wire form into an enum constant.
     *
     * <p>
     * The name arrives from a request, so a name outside the allowlist is
     * invalid input — answered with {@code 400 Bad Request} — rather than a
     * programming error.
     * </p>
     *
     * @param  wireName              the wire name ({@code count},
     *                               {@code sum}, ...), matched ignoring case.
     * @return                       the matching constant.
     * @throws InvalidInputException when the name is not in the allowlist.
     */
    public static AggregateFunction fromWireName(final String wireName) {

        Objects.requireNonNull(wireName, "wireName");

        for (final AggregateFunction function: values()) {

            if (function.name().equalsIgnoreCase(wireName)) {

                return function;
            }
        }
        throw new InvalidInputException("aggregate function '"
            + wireName
            + "' is not one of "
            + Arrays.stream(values()).map(AggregateFunction::wireName).toList());
    }

    /**
     * Returns the lowercase wire name (used as the JSON response
     * key when the caller does not supply an explicit alias).
     *
     * @return the lowercase enum name.
     */
    public String wireName() {

        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns whether the function requires a non-null field
     * binding. Only {@link #COUNT} accepts the field-less form.
     *
     * @return {@code true} when a column must be supplied.
     */
    public boolean requiresField() {

        return this != COUNT;
    }
}
