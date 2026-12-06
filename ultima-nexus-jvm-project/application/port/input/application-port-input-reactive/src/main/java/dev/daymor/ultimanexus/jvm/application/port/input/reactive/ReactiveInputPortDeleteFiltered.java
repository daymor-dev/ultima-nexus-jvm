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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive input port for the predicate-driven bulk delete ({@code DELETE_FILTERED} and {@code DELETE_ALL}).
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortDeleteFiltered}: every row the filter matches is deleted
 * and one {@link BulkResult} reports how many. An empty filter matches the whole collection. The publisher
 * emits exactly one result; a request refused as a whole (affected-row cap, ownership) signals an error
 * instead. The scope-taking overload is the one the controller calls; an entity without row ownership ignores
 * the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<UUID>> result = port.deleteAllFiltered(filter, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortDeleteFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes every row the filter matches.
     *
     * @param  filter the filter selecting the rows.
     * @param  limits the resolved per-request caps and write bounds.
     * @return        a publisher emitting the single aggregate result.
     */
    Flow.Publisher<BulkResult<I>> deleteAllFiltered(FilterRequest filter, BulkLimits limits);

    /**
     * Deletes every row the filter matches among those the caller may write.
     *
     * @param  scope  the acting scope.
     * @param  filter the filter selecting the rows.
     * @param  limits the resolved per-request caps and write bounds.
     * @return        a publisher emitting the single aggregate result.
     */
    default Flow.Publisher<BulkResult<I>> deleteAllFiltered(
        final OwnershipScope scope, final FilterRequest filter, final BulkLimits limits) {

        return deleteAllFiltered(filter, limits);
    }
}
