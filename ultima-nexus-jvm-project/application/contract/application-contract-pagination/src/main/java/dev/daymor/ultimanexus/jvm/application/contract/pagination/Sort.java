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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.Objects;

/**
 * A single ordering directive for a query result.
 *
 * <p>
 * {@code Sort} names a property to order by, the {@link Direction}
 * of the ordering, and whether the ordering should be
 * case-insensitive. Multiple {@code Sort} directives are composed
 * into an {@link Order} by precedence.
 * </p>
 *
 * {@snippet :
 *
 * Sort<Company> byName = Sort.asc("name");
 *
 * Sort<Company> byNameCi = Sort.ascIgnoreCase("name");
 *
 * Sort<Company> byCreatedAt = Sort.desc("createdAt");
 * }
 *
 * @param  property   The name of the property to order by. Must not
 *                    be {@code null} or blank.
 * @param  direction  The sort direction. Must not be {@code null}.
 * @param  ignoreCase {@code true} to request case-insensitive
 *                    ordering; {@code false} otherwise.
 * @param  <T>        The entity type being sorted. Used only for
 *                    type-safety in repository method signatures;
 *                    the runtime value carries no type information.
 * @author            Malcolm Rozé
 * @see               Order
 * @see               Direction
 * @since             0.9.0
 */
public record Sort<T>(String property, Direction direction, boolean ignoreCase) {

    /**
     * Canonical constructor performing null and blank validation.
     */
    public Sort {

        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(direction, "direction");

        if (property.isBlank()) {

            throw new IllegalArgumentException("property must not be blank");
        }
    }

    /**
     * Creates an ascending, case-sensitive sort on the given
     * property.
     *
     * @param  property The property to order by.
     * @param  <T>      The entity type being sorted.
     * @return          A new {@code Sort} directive.
     */
    public static <T> Sort<T> asc(final String property) {

        return new Sort<>(property, Direction.ASC, false);
    }

    /**
     * Creates a descending, case-sensitive sort on the given
     * property.
     *
     * @param  property The property to order by.
     * @param  <T>      The entity type being sorted.
     * @return          A new {@code Sort} directive.
     */
    public static <T> Sort<T> desc(final String property) {

        return new Sort<>(property, Direction.DESC, false);
    }

    /**
     * Creates an ascending, case-insensitive sort on the given
     * property.
     *
     * @param  property The property to order by.
     * @param  <T>      The entity type being sorted.
     * @return          A new {@code Sort} directive.
     */
    public static <T> Sort<T> ascIgnoreCase(final String property) {

        return new Sort<>(property, Direction.ASC, true);
    }

    /**
     * Creates a descending, case-insensitive sort on the given
     * property.
     *
     * @param  property The property to order by.
     * @param  <T>      The entity type being sorted.
     * @return          A new {@code Sort} directive.
     */
    public static <T> Sort<T> descIgnoreCase(final String property) {

        return new Sort<>(property, Direction.DESC, true);
    }

    /**
     * Creates a sort with explicit direction and case sensitivity.
     *
     * @param  property   The property to order by.
     * @param  direction  The sort direction.
     * @param  ignoreCase {@code true} for case-insensitive
     *                    ordering.
     * @param  <T>        The entity type being sorted.
     * @return            A new {@code Sort} directive.
     */
    public static <T> Sort<T> of(final String property, final Direction direction, final boolean ignoreCase) {

        return new Sort<>(property, direction, ignoreCase);
    }

    /**
     * Returns {@code true} if this sort is ascending.
     *
     * @return {@code true} if the direction is {@link Direction#ASC}.
     */
    public boolean isAscending() {

        return direction.isAscending();
    }

    /**
     * Returns {@code true} if this sort is descending.
     *
     * @return {@code true} if the direction is
     *         {@link Direction#DESC}.
     */
    public boolean isDescending() {

        return direction.isDescending();
    }
}
