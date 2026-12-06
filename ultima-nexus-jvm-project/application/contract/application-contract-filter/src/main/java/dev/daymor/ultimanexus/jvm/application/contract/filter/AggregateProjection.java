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

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * One aggregate projection in an {@link AggregateRequest}: an
 * optional alias, an optional field path, and the aggregate
 * function to apply.
 *
 * <p>
 * Wire form: {@code [alias:][field.]function()}. Examples:
 * </p>
 * <ul>
 * <li>{@code count()} — row count, no alias (response key
 * {@code count}).</li>
 * <li>{@code total:revenue.sum()} — sum of revenue, aliased
 * {@code total} (response key {@code total}).</li>
 * <li>{@code revenue.avg()} — average of revenue, no alias
 * (response key {@code revenue_avg}).</li>
 * </ul>
 *
 * <p>
 * Aliases are restricted to alphanumeric characters and underscore;
 * any other character fails {@link #parse(String)} with an
 * {@link InvalidInputException} that the web layer maps to a
 * {@code 400 Bad Request}. The same restriction applies to field
 * paths, with dots permitted as path separators (e.g.
 * {@code company.revenue.sum()}). The numeric aggregates
 * ({@code sum}, {@code avg}, {@code min}, {@code max}) require a
 * non-null {@link #field()}; only {@code count} accepts the
 * field-less form.
 * </p>
 *
 * {@snippet :
 *
 * AggregateProjection projection = AggregateProjection.parse("total:revenue.sum()");
 * // projection.alias() == "total"
 * // projection.field() == "revenue"
 * // projection.function() == AggregateFunction.SUM
 * }
 *
 * @param  alias    the response field name, or {@code null} to use
 *                  the auto-derived default.
 * @param  field    the dotted property path the aggregate operates
 *                  on, or {@code null} for {@code count()}.
 * @param  function the aggregate function to apply.
 * @author          Malcolm Rozé
 * @see             AggregateRequest
 * @see             AggregateFunction
 * @since           0.9.0
 */
public record AggregateProjection(@Nullable String alias, @Nullable String field, AggregateFunction function) {

    /** Opens every message naming an aggregate function. */
    private static final String FUNCTION_PREFIX = "aggregate function '";

    /** Pattern that splits an optional alias from the rest. */
    private static final Pattern ALIAS_PATTERN = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*):(.+)");

    /** Pattern accepting either {@code function()} or {@code field.function()}. */
    private static final Pattern EXPR_PATTERN = Pattern.compile("(?:([A-Za-z_][A-Za-z0-9_.]*)\\.)?([A-Za-z]+)\\(\\)");

    /**
     * Canonical constructor performing null validation.
     */
    public AggregateProjection {

        Objects.requireNonNull(function, "function");

        if (function.requiresField() && field == null) {

            throw new IllegalArgumentException(FUNCTION_PREFIX + function + "' requires a field binding");
        }
    }

    /**
     * Parses the wire form {@code [alias:][field.]function()} into
     * a projection.
     *
     * <p>
     * The value arrives from a request, so every way it can be wrong — blank,
     * malformed, a function outside the allowlist, or a numeric aggregate with
     * no field — is invalid input rather than a programming error.
     * </p>
     *
     * @param  wire                  the wire form value; never {@code null}.
     * @return                       the parsed projection.
     * @throws InvalidInputException when the form is malformed, names a
     *                               function outside the allowlist, or omits
     *                               the field a numeric aggregate needs.
     */
    public static AggregateProjection parse(final String wire) {

        Objects.requireNonNull(wire, "wire");
        final String trimmed = wire.trim();

        if (trimmed.isEmpty()) {

            throw new InvalidInputException("aggregate projection must not be blank");
        }
        final Matcher aliasMatcher = ALIAS_PATTERN.matcher(trimmed);
        final String alias;
        final String body;

        if (aliasMatcher.matches()) {

            alias = aliasMatcher.group(1);
            body = aliasMatcher.group(2);
        } else {

            alias = null;
            body = trimmed;
        }
        final Matcher exprMatcher = EXPR_PATTERN.matcher(body);

        if (!exprMatcher.matches()) {

            throw new InvalidInputException(
                "aggregate projection '" + wire + "' must match [alias:][field.]function()");
        }
        final String field = exprMatcher.group(1);
        final AggregateFunction function = AggregateFunction.fromWireName(exprMatcher.group(2));

        if (function.requiresField() && field == null) {

            throw new InvalidInputException(
                FUNCTION_PREFIX + function.wireName() + "' requires a field; only count() accepts the field-less form");
        }
        return new AggregateProjection(alias, field, function);
    }

    /**
     * Returns the response field name: the explicit alias when set,
     * otherwise {@code count} for {@link AggregateFunction#COUNT}
     * with no field, or {@code field_function} for the rest.
     *
     * @return the response key under which the value appears.
     */
    public String responseKey() {

        if (alias != null) {

            return alias;
        }

        if (field == null) {

            return function.wireName();
        }
        return field.replace('.', '_') + '_' + function.wireName();
    }
}
