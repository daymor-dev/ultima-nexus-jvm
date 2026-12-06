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

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.Countable;

/**
 * Contract for counting entities matching a structured
 * {@link FilterRequest}.
 *
 * <p>
 * {@code CountableFiltered} extends {@link Countable} with an
 * inbound predicate. An empty {@link FilterRequest} is equivalent
 * to the unfiltered count behaviour, so a service implementing
 * {@code CountableFiltered} answers the inherited
 * {@link Countable#count()} verb via a default method that
 * delegates to {@link #count(FilterRequest)} with
 * {@link FilterRequest#empty()}.
 * </p>
 *
 * {@snippet :
 * public interface CompanyService extends CountableFiltered<UUID> {
 *
 *     @Override
 *     long count(FilterRequest filter);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        FilterRequest
 * @see        Countable
 * @since      0.9.0
 */
public interface CountableFiltered<I extends Comparable<? super I> & Serializable> extends Countable<I> {

    /**
     * Counts the rows matching the given filter.
     *
     * @param  filter The structured predicate; use
     *                {@link FilterRequest#empty()} to match every
     *                row.
     * @return        The matching row count; never negative.
     */
    long count(FilterRequest filter);

    /**
     * Routes the inherited unfiltered overload through the
     * filter-aware primary method using
     * {@link FilterRequest#empty()}, so a service that implements
     * {@link #count(FilterRequest)} automatically answers
     * {@link Countable#count()}.
     *
     * @return The total row count.
     */
    @Override
    default long count() {

        return count(FilterRequest.empty());
    }
}
