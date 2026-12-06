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
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Helper utilities used by generated typed
 * {@link TypedAggregateRequest} records to validate and parse the
 * wire form into a framework-neutral {@link AggregateRequest}.
 *
 * <p>
 * The helpers enforce three closed-world checks:
 * </p>
 * <ul>
 * <li>Every projection's field path must appear in the
 * {@code aggregable} allowlist (the set of fields that opted in
 * via {@code @Aggregatable}).</li>
 * <li>Every group-by path must appear in the {@code groupable}
 * allowlist (the set of fields that opted in via
 * {@code @Groupable}).</li>
 * <li>Function names must resolve to {@link AggregateFunction}
 * constants — anything else is rejected by
 * {@link AggregateProjection#parse(String)} itself.</li>
 * </ul>
 *
 * <p>
 * All failures throw {@link InvalidInputException} with a
 * caller-actionable message, which every web stack maps to an HTTP
 * {@code 400 Bad Request} problem detail. Because the record IS the
 * allowlist, an unknown field name is structurally a request-side
 * bug — not a framework error.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TypedAggregateRequest
 * @see    AggregateProjection
 * @since  0.9.0
 */
public final class AggregateValidation {

    private AggregateValidation() {

        // Not instantiable
    }

    /**
     * Validates and parses the {@code aggregate} wire values
     * against the {@code aggregable} field allowlist.
     *
     * @param  wireValues            the raw wire values, or {@code null} when
     *                               the parameter was absent.
     * @param  aggregable            the closed allowlist of fields that opted
     *                               into aggregation; field-less {@code count()}
     *                               is always accepted.
     * @return                       the parsed projections in input order;
     *                               empty when {@code wireValues} is null or
     *                               empty.
     * @throws InvalidInputException when a projection names a field outside
     *                               the allowlist or has malformed syntax.
     */
    public static
        List<AggregateProjection> validate(final @Nullable List<String> wireValues, final Set<String> aggregable) {

        if (wireValues == null || wireValues.isEmpty()) {

            return List.of();
        }
        final List<AggregateProjection> result = new ArrayList<>(wireValues.size());

        for (final String value: wireValues) {

            result.add(parseAndCheck(value, aggregable));
        }
        return List.copyOf(result);
    }

    private static AggregateProjection parseAndCheck(final String value, final Set<String> aggregable) {

        final AggregateProjection projection = AggregateProjection.parse(value);

        if (projection.field() != null && !aggregable.contains(projection.field())) {

            throw new InvalidInputException(
                "aggregate field '" + projection.field() + "' is not aggregable; allowed: " + aggregable);
        }
        return projection;
    }

    /**
     * Validates the {@code groupBy} wire values against the
     * {@code groupable} field allowlist.
     *
     * @param  wireValues            the raw wire values, or {@code null} when
     *                               the parameter was absent.
     * @param  groupable             the closed allowlist of fields that opted
     *                               into grouping.
     * @return                       the validated paths in input order; empty
     *                               when {@code wireValues} is null or empty.
     * @throws InvalidInputException when a path is outside the allowlist.
     */
    public static List<String> validateGroupBy(final @Nullable List<String> wireValues, final Set<String> groupable) {

        if (wireValues == null || wireValues.isEmpty()) {

            return List.of();
        }
        final List<String> result = new ArrayList<>(wireValues.size());

        for (final String value: wireValues) {

            final String trimmed = value.trim();

            if (trimmed.isEmpty()) {

                continue;
            }

            if (!groupable.contains(trimmed)) {

                throw new InvalidInputException(
                    "groupBy field '" + trimmed + "' is not groupable; allowed: " + groupable);
            }
            result.add(trimmed);
        }
        return List.copyOf(result);
    }

    /**
     * Folds the validated projections and group-by paths into a
     * framework-neutral {@link AggregateRequest}.
     *
     * @param  projections the validated projections.
     * @param  groupBy     the validated group-by paths.
     * @return             the framework-neutral request.
     */
    public static
        AggregateRequest toAggregateRequest(final List<AggregateProjection> projections, final List<String> groupBy) {

        return AggregateRequest.of(projections, groupBy);
    }
}
